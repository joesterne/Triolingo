package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user operation." }
        return uid
    }

    fun observeProfile(userId: String): Flow<UserStudyProfile?> = flow {
        val uid = requireUserId(userId)
        val docRef = db.collection("users").document(uid)
        docRef.snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        UserStudyProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                logAndRethrow(error, OperationType.GET, docRef.path, uid)
            }
            .collect { emit(it) }
    }

    fun observeWordProgress(userId: String): Flow<List<WordProgressDoc>> = flow {
        val uid = requireUserId(userId)
        val colRef = db.collection("users").document(uid).collection("wordProgress")
        colRef.snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    WordProgressDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logAndRethrow(error, OperationType.LIST, colRef.path, uid)
            }
            .collect { emit(it) }
    }

    fun observeLessonProgress(userId: String): Flow<List<LessonProgressDoc>> = flow {
        val uid = requireUserId(userId)
        val colRef = db.collection("users").document(uid).collection("lessonProgress")
        colRef.snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    LessonProgressDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logAndRethrow(error, OperationType.LIST, colRef.path, uid)
            }
            .collect { emit(it) }
    }

    fun observeStudyActivity(userId: String): Flow<List<StudyActivityDoc>> = flow {
        val uid = requireUserId(userId)
        val colRef = db.collection("users").document(uid).collection("studyActivity")
        colRef.snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    StudyActivityDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                logAndRethrow(error, OperationType.LIST, colRef.path, uid)
            }
            .collect { emit(it) }
    }

    private fun logAndRethrow(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        themePreference: String,
        dailyGoalXp: Int
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().take(80).ifEmpty { "Hebrew Learner" }
                val safeTheme = if (themePreference in setOf("SYSTEM", "LIGHT", "DARK")) themePreference else "SYSTEM"
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "xpTotal" to 0L,
                    "currentStreak" to 0L,
                    "longestStreak" to 0L,
                    "dailyGoalXp" to dailyGoalXp.coerceIn(10, 500).toLong(),
                    "todayXp" to 0L,
                    "lastStudyDayKey" to "",
                    "wordsMasteredCount" to 0L,
                    "totalReviewsCount" to 0L,
                    "themePreference" to safeTheme,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        userId: String,
        themePreference: String,
        dailyGoalXp: Int
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeTheme = if (themePreference in setOf("SYSTEM", "LIGHT", "DARK")) themePreference else "SYSTEM"
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                ensureUserProfile(uid, auth.currentUser?.displayName.orEmpty(), safeTheme, dailyGoalXp)
            } else {
                docRef.update(
                    mapOf(
                        "themePreference" to safeTheme,
                        "dailyGoalXp" to dailyGoalXp.coerceIn(10, 500).toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordWordReview(
        userId: String,
        wordId: String,
        hebrewText: String,
        isCorrect: Boolean,
        pronunciationScore: Int?,
        xpAwarded: Int
    ): Result<Unit> {
        val path = "users/$userId/wordProgress/$wordId"
        return try {
            val uid = requireUserId(userId)
            require(wordId.isNotBlank() && wordId.length <= 128)
            val safeHebrew = hebrewText.trim().take(120).ifEmpty { wordId }
            val todayKey = currentDayKey()
            val wordRef = db.collection("users").document(uid)
                .collection("wordProgress").document(wordId)
            val existing = wordRef.get().await()

            val prevMastery = (existing.getLong("masteryLevel") ?: 0L).toInt()
            val newMastery = if (isCorrect) (prevMastery + 1).coerceAtMost(5) else (prevMastery - 1).coerceAtLeast(0)
            val newMastered = newMastery >= 4
            val prevReviews = existing.getLong("reviewCount") ?: 0L
            val prevCorrect = existing.getLong("correctCount") ?: 0L
            val prevBestPron = (existing.getLong("pronunciationBestScore") ?: 0L).toInt()
            val safePron = pronunciationScore?.coerceIn(0, 100) ?: prevBestPron
            val bestPron = maxOf(prevBestPron, safePron)
            val spacingHours = when (newMastery) {
                0 -> 4L
                1 -> 12L
                2 -> 24L
                3 -> 72L
                4 -> 168L
                else -> 336L
            }
            val nextReviewMs = System.currentTimeMillis() + spacingHours * 3_600_000L

            if (!existing.exists()) {
                wordRef.set(
                    mapOf(
                        "userId" to uid,
                        "wordId" to wordId,
                        "hebrewText" to safeHebrew,
                        "masteryLevel" to newMastery.toLong(),
                        "mastered" to newMastered,
                        "reviewCount" to 1L,
                        "correctCount" to if (isCorrect) 1L else 0L,
                        "pronunciationBestScore" to bestPron.toLong(),
                        "lastReviewedDayKey" to todayKey,
                        "nextReviewEpochMs" to nextReviewMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                wordRef.update(
                    mapOf(
                        "hebrewText" to safeHebrew,
                        "masteryLevel" to newMastery.toLong(),
                        "mastered" to newMastered,
                        "reviewCount" to (prevReviews + 1L),
                        "correctCount" to (prevCorrect + if (isCorrect) 1L else 0L),
                        "pronunciationBestScore" to bestPron.toLong(),
                        "lastReviewedDayKey" to todayKey,
                        "nextReviewEpochMs" to nextReviewMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            incrementActivityAndProfile(
                uid = uid,
                todayKey = todayKey,
                xpDelta = xpAwarded.coerceAtLeast(0).toLong(),
                reviewsDelta = 1L,
                lessonsDelta = 0L
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordLessonCompletion(
        userId: String,
        lessonId: String,
        scorePercent: Int,
        xpEarned: Int
    ): Result<Unit> {
        val path = "users/$userId/lessonProgress/$lessonId"
        return try {
            val uid = requireUserId(userId)
            require(lessonId.isNotBlank() && lessonId.length <= 128)
            val safeScore = scorePercent.coerceIn(0, 100).toLong()
            val safeXp = xpEarned.coerceIn(0, 1000).toLong()
            val lessonRef = db.collection("users").document(uid)
                .collection("lessonProgress").document(lessonId)
            val existing = lessonRef.get().await()

            if (!existing.exists()) {
                lessonRef.set(
                    mapOf(
                        "userId" to uid,
                        "lessonId" to lessonId,
                        "completed" to true,
                        "bestScorePercent" to safeScore,
                        "xpEarned" to safeXp,
                        "completionsCount" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val prevBest = existing.getLong("bestScorePercent") ?: 0L
                val prevXp = existing.getLong("xpEarned") ?: 0L
                val prevCount = existing.getLong("completionsCount") ?: 0L
                lessonRef.update(
                    mapOf(
                        "completed" to true,
                        "bestScorePercent" to maxOf(prevBest, safeScore),
                        "xpEarned" to (prevXp + safeXp),
                        "completionsCount" to (prevCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            incrementActivityAndProfile(
                uid = uid,
                todayKey = currentDayKey(),
                xpDelta = safeXp,
                reviewsDelta = 0L,
                lessonsDelta = 1L
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun incrementActivityAndProfile(
        uid: String,
        todayKey: String,
        xpDelta: Long,
        reviewsDelta: Long,
        lessonsDelta: Long
    ) {
        val actRef = db.collection("users").document(uid)
            .collection("studyActivity").document(todayKey)
        val actSnap = actRef.get().await()
        if (!actSnap.exists()) {
            actRef.set(
                mapOf(
                    "userId" to uid,
                    "dayKey" to todayKey,
                    "xpEarned" to xpDelta,
                    "reviewsCompleted" to reviewsDelta,
                    "lessonsCompleted" to lessonsDelta,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val prevXp = actSnap.getLong("xpEarned") ?: 0L
            val prevRev = actSnap.getLong("reviewsCompleted") ?: 0L
            val prevLes = actSnap.getLong("lessonsCompleted") ?: 0L
            actRef.update(
                mapOf(
                    "xpEarned" to (prevXp + xpDelta),
                    "reviewsCompleted" to (prevRev + reviewsDelta),
                    "lessonsCompleted" to (prevLes + lessonsDelta),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Count mastered words
        val masteredSnap = db.collection("users").document(uid)
            .collection("wordProgress")
            .whereEqualTo("mastered", true)
            .get()
            .await()
        val masteredCount = masteredSnap.size().toLong()

        val profileRef = db.collection("users").document(uid)
        val profSnap = profileRef.get().await()
        val yesterdayKey = previousDayKey()

        if (!profSnap.exists()) {
            val displayName = auth.currentUser?.displayName?.trim()?.take(80).orEmpty().ifEmpty { "Hebrew Learner" }
            profileRef.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "xpTotal" to xpDelta,
                    "currentStreak" to 1L,
                    "longestStreak" to 1L,
                    "dailyGoalXp" to 50L,
                    "todayXp" to xpDelta,
                    "lastStudyDayKey" to todayKey,
                    "wordsMasteredCount" to masteredCount,
                    "totalReviewsCount" to reviewsDelta,
                    "themePreference" to "SYSTEM",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val prevXp = profSnap.getLong("xpTotal") ?: 0L
            val prevStreak = profSnap.getLong("currentStreak") ?: 0L
            val prevLongest = profSnap.getLong("longestStreak") ?: 0L
            val prevDay = profSnap.getString("lastStudyDayKey") ?: ""
            val prevTodayXp = profSnap.getLong("todayXp") ?: 0L
            val prevTotalReviews = profSnap.getLong("totalReviewsCount") ?: 0L

            val newStreak = when (prevDay) {
                todayKey -> maxOf(1L, prevStreak)
                yesterdayKey -> prevStreak + 1L
                else -> 1L
            }
            val newLongest = maxOf(prevLongest, newStreak)
            val newTodayXp = if (prevDay == todayKey) prevTodayXp + xpDelta else xpDelta

            profileRef.update(
                mapOf(
                    "xpTotal" to (prevXp + xpDelta),
                    "currentStreak" to newStreak,
                    "longestStreak" to newLongest,
                    "todayXp" to newTodayXp,
                    "lastStudyDayKey" to todayKey,
                    "wordsMasteredCount" to masteredCount,
                    "totalReviewsCount" to (prevTotalReviews + reviewsDelta),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    companion object {
        fun currentDayKey(): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return fmt.format(Calendar.getInstance().time)
        }

        fun previousDayKey(): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return fmt.format(cal.time)
        }
    }
}
