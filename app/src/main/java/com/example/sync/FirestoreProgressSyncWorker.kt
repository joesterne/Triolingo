package com.example.sync

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.data.local.IvritDatabase
import com.example.data.local.LocalCurriculumRepository
import com.example.data.local.PendingProgressSyncEntity
import com.example.data.local.SyncOperationType
import com.example.data.local.SyncQueueStatus
import com.example.data.remote.FirestoreSyncRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

private const val TAG = "FirestoreSyncWorker"

interface ProgressRemoteSyncGateway {
    suspend fun recordWordReview(
        userId: String,
        wordId: String,
        hebrewText: String,
        isCorrect: Boolean,
        pronunciationScore: Int?,
        xpAwarded: Int
    ): Result<Unit>

    suspend fun recordLessonCompletion(
        userId: String,
        lessonId: String,
        scorePercent: Int,
        xpEarned: Int
    ): Result<Unit>

    suspend fun updatePreferences(
        userId: String,
        themePreference: String,
        dailyGoalXp: Int
    ): Result<Unit>
}

class FirestoreGatewayAdapter(
    private val syncRepo: FirestoreSyncRepository
) : ProgressRemoteSyncGateway {
    override suspend fun recordWordReview(
        userId: String,
        wordId: String,
        hebrewText: String,
        isCorrect: Boolean,
        pronunciationScore: Int?,
        xpAwarded: Int
    ): Result<Unit> = syncRepo.recordWordReview(
        userId = userId,
        wordId = wordId,
        hebrewText = hebrewText,
        isCorrect = isCorrect,
        pronunciationScore = pronunciationScore,
        xpAwarded = xpAwarded
    )

    override suspend fun recordLessonCompletion(
        userId: String,
        lessonId: String,
        scorePercent: Int,
        xpEarned: Int
    ): Result<Unit> = syncRepo.recordLessonCompletion(
        userId = userId,
        lessonId = lessonId,
        scorePercent = scorePercent,
        xpEarned = xpEarned
    )

    override suspend fun updatePreferences(
        userId: String,
        themePreference: String,
        dailyGoalXp: Int
    ): Result<Unit> = syncRepo.updatePreferences(
        userId = userId,
        themePreference = themePreference,
        dailyGoalXp = dailyGoalXp
    )
}

data class SyncBatchSummary(
    val syncedCount: Int,
    val failedCount: Int,
    val remainingCount: Int
)

class OfflineProgressSyncEngine(
    private val localRepo: LocalCurriculumRepository,
    private val remoteGateway: ProgressRemoteSyncGateway
) {
    suspend fun syncPendingForUser(userId: String): SyncBatchSummary {
        if (userId.isBlank()) {
            return SyncBatchSummary(syncedCount = 0, failedCount = 0, remainingCount = 0)
        }
        val pendingItems = localRepo.getPendingSyncsForUser(userId)
        if (pendingItems.isEmpty()) {
            return SyncBatchSummary(syncedCount = 0, failedCount = 0, remainingCount = 0)
        }

        var syncedCount = 0
        var failedCount = 0

        for (item in pendingItems) {
            localRepo.markPendingSyncAttempt(
                id = item.id,
                status = SyncQueueStatus.IN_PROGRESS,
                retryCount = item.retryCount,
                lastError = item.lastError
            )

            val result = try {
                dispatchSyncItem(userId, item)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }

            if (result.isSuccess) {
                localRepo.markPendingSyncCompleted(item)
                syncedCount++
            } else {
                failedCount++
                val errorMsg = result.exceptionOrNull()?.message ?: "Firestore sync deferred"
                localRepo.markPendingSyncAttempt(
                    id = item.id,
                    status = SyncQueueStatus.FAILED,
                    retryCount = item.retryCount + 1,
                    lastError = errorMsg
                )
                Log.w(TAG, "Failed syncing item id=${item.id} (${item.syncType}): $errorMsg")
            }
        }

        val remaining = localRepo.getPendingSyncsForUser(userId).size
        return SyncBatchSummary(
            syncedCount = syncedCount,
            failedCount = failedCount,
            remainingCount = remaining
        )
    }

    private suspend fun dispatchSyncItem(
        userId: String,
        item: PendingProgressSyncEntity
    ): Result<Unit> {
        return when (item.syncType) {
            SyncOperationType.WORD_REVIEW -> remoteGateway.recordWordReview(
                userId = userId,
                wordId = item.targetId,
                hebrewText = item.hebrewText,
                isCorrect = item.isCorrect,
                pronunciationScore = item.pronunciationScore,
                xpAwarded = item.xpEarned
            )

            SyncOperationType.LESSON_COMPLETION -> remoteGateway.recordLessonCompletion(
                userId = userId,
                lessonId = item.targetId,
                scorePercent = item.scorePercent,
                xpEarned = item.xpEarned
            )

            SyncOperationType.PREFERENCES_UPDATE -> remoteGateway.updatePreferences(
                userId = userId,
                themePreference = item.themePreference,
                dailyGoalXp = item.dailyGoalXp
            )

            else -> Result.success(Unit)
        }
    }
}

class FirestoreProgressSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val currentUser = try {
            Firebase.auth.currentUser
        } catch (e: Exception) {
            Log.w(TAG, "FirebaseAuth unavailable in worker context: ${e.message}")
            null
        }
        val uid = currentUser?.uid
        val requestedUid = inputData.getString(KEY_USER_ID)
        if (uid.isNullOrBlank()) {
            Log.d(TAG, "No signed-in user; skipping Firestore progress sync.")
            return Result.success(
                workDataOf(KEY_SYNCED_COUNT to 0, KEY_REMAINING_COUNT to 0)
            )
        }
        if (!requestedUid.isNullOrBlank() && requestedUid != uid) {
            Log.w(TAG, "Signed-in UID changed since work was queued; skipping cross-user sync.")
            return Result.success(
                workDataOf(KEY_SYNCED_COUNT to 0, KEY_REMAINING_COUNT to 0)
            )
        }

        return try {
            val roomDb = IvritDatabase.getInstance(applicationContext)
            val localRepo = LocalCurriculumRepository(roomDb.ivritDao())
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(dbId)
            val syncRepo = FirestoreSyncRepository(firestore)
            val engine = OfflineProgressSyncEngine(
                localRepo = localRepo,
                remoteGateway = FirestoreGatewayAdapter(syncRepo)
            )

            val summary = engine.syncPendingForUser(uid)
            val output = workDataOf(
                KEY_SYNCED_COUNT to summary.syncedCount,
                KEY_REMAINING_COUNT to summary.remainingCount
            )
            if (summary.failedCount > 0 && runAttemptCount < MAX_WORKER_ATTEMPTS) {
                Result.retry()
            } else {
                Result.success(output)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "FirestoreProgressSyncWorker encountered an error", e)
            if (runAttemptCount < MAX_WORKER_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_USER_ID = "key_user_id"
        const val KEY_SYNCED_COUNT = "key_synced_count"
        const val KEY_REMAINING_COUNT = "key_remaining_count"
        private const val MAX_WORKER_ATTEMPTS = 4
    }
}

object ProgressSyncScheduler {
    const val UNIQUE_PROGRESS_SYNC_WORK = "ivrit_firestore_progress_sync_work"
    const val TAG_PROGRESS_SYNC_WORK = "firestore_progress_sync"

    fun buildConnectedConstraints(): Constraints {
        return Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
    }

    fun scheduleSyncWhenConnected(
        context: Context,
        userId: String
    ) {
        if (userId.isBlank()) return
        val request = OneTimeWorkRequestBuilder<FirestoreProgressSyncWorker>()
            .setConstraints(buildConnectedConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
            .setInputData(workDataOf(FirestoreProgressSyncWorker.KEY_USER_ID to userId))
            .addTag(TAG_PROGRESS_SYNC_WORK)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_PROGRESS_SYNC_WORK,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
    }

    fun cancelPendingSyncWork(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_PROGRESS_SYNC_WORK)
    }

    fun observeSyncWorkInfo(context: Context): Flow<WorkInfo?> {
        return WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(UNIQUE_PROGRESS_SYNC_WORK)
            .map { infos -> infos.firstOrNull() }
    }
}
