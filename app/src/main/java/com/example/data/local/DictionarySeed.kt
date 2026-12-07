package com.example.data.local

object DictionarySeed {

    private data class LexiconDetail(
        val definition: String,
        val hebrewRoot: String,
        val usageNotes: String
    )

    private val lexiconByWordId: Map<String, LexiconDetail> = mapOf(
        "w01_shalom" to LexiconDetail(
            definition = "Complete peace, harmony, and wholeness; universally used across Israel as both a greeting ('hello') and a farewell ('goodbye').",
            hebrewRoot = "ש-ל-ם (Sh-L-M)",
            usageNotes = "Shares its three-letter root with 'shalem' (whole/complete) and 'leshalem' (to pay/make whole)."
        ),
        "w02_boker_tov" to LexiconDetail(
            definition = "Standard polite morning greeting meaning 'good morning', used from sunrise until roughly noon.",
            hebrewRoot = "ב-ק-ר / ט-ו-ב",
            usageNotes = "Masculine noun 'boker' takes the masculine singular adjective 'tov' following Hebrew noun-adjective order."
        ),
        "w03_toda" to LexiconDetail(
            definition = "Expression of gratitude ('thank you'); literally derives from acknowledgement and praise.",
            hebrewRoot = "י-ד-ה (Y-D-H)",
            usageNotes = "Pair with 'raba' ('toda raba') for 'thank you very much' or 'toda al...' for 'thanks for...'."
        ),
        "w04_erev_tov" to LexiconDetail(
            definition = "Polite evening greeting meaning 'good evening', used from late afternoon through the evening hours.",
            hebrewRoot = "ע-ר-ב / ט-ו-ב",
            usageNotes = "In late-night goodbyes, speakers switch from 'erev tov' to 'laila tov' (good night)."
        ),
        "w05_lehitraot" to LexiconDetail(
            definition = "Reflective infinitive meaning 'to see one another again', used everywhere as 'see you later' or 'goodbye'.",
            hebrewRoot = "ר-א-ה (R-'-H)",
            usageNotes = "Hitpael reflexive verb pattern conveying mutual action ('see each other')."
        ),
        "w06_bevakasha" to LexiconDetail(
            definition = "Polite request marker ('please') and standard courteous reply to 'toda' ('you're welcome').",
            hebrewRoot = "ב-ק-ש (B-Q-Sh)",
            usageNotes = "Formed from preposition 'be-' (with) + 'bakasha' (request)."
        ),
        "w07_slicha" to LexiconDetail(
            definition = "Apology and polite attention-getter meaning 'excuse me', 'pardon me', or 'sorry' (literally 'forgiveness').",
            hebrewRoot = "ס-ל-ח (S-L-Ch)",
            usageNotes = "Use 'slicha' to get someone's attention in shops, streets, or transit, as well as to apologize."
        ),
        "w08_ma_nishma" to LexiconDetail(
            definition = "Everyday conversational greeting meaning 'what's heard?' / 'how's it going?' / 'what's up?'.",
            hebrewRoot = "ש-מ-ע (Sh-M-A)",
            usageNotes = "Typically answered with 'hakol beseder' (everything is fine), 'tov' (good), or 'sababa' (cool)."
        ),
        "w09_shmi" to LexiconDetail(
            definition = "Formal or standard way to say 'my name is...', formed from 'shem' (name) plus the first-person possessive suffix '-i'.",
            hebrewRoot = "ש-ם (Sh-M)",
            usageNotes = "In casual speech, Israelis also say 'kor'im li...' (literally 'they call me...')."
        ),
        "w10_naim_meod" to LexiconDetail(
            definition = "Polite phrase when meeting someone for the first time, meaning 'very pleasant' / 'nice to meet you'.",
            hebrewRoot = "נ-ע-ם (N-A-M)",
            usageNotes = "Often extended to 'na'im me'od lehakir' (very nice to get to know you)."
        ),
        "w11_kafe" to LexiconDetail(
            definition = "Roasted coffee beverage; masculine noun central to Israeli café culture.",
            hebrewRoot = "Loanword",
            usageNotes = "Order 'kafe hafuch' (upside-down coffee) for a classic Israeli cappuccino/latte."
        ),
        "w12_te" to LexiconDetail(
            definition = "Hot or iced tea brewed from leaves or herbs; masculine singular noun.",
            hebrewRoot = "Loanword",
            usageNotes = "Commonly served in Israel with fresh mint leaves ('nana') or lemon."
        ),
        "w13_chalav" to LexiconDetail(
            definition = "Dairy or plant-based milk; masculine noun.",
            hebrewRoot = "ח-ל-ב (Ch-L-V)",
            usageNotes = "Ask for 'chalav shakedim' (almond milk) or 'chalav shibbolet shual' (oat milk) in cafés."
        ),
        "w14_sukar" to LexiconDetail(
            definition = "Granulated or brown sweetener ('sugar'); masculine noun.",
            hebrewRoot = "ס-כ-ר (S-K-R)",
            usageNotes = "Say 'im sukar' (with sugar) or 'bli sukar' (without sugar)."
        ),
        "w15_efshar" to LexiconDetail(
            definition = "Modal word meaning 'is it possible?' or 'may I have...?', used to make polite requests.",
            hebrewRoot = "א-פ-ש-ר ('-P-Sh-R)",
            usageNotes = "Follow directly with a noun ('Efshar mayim?') or an infinitive verb ('Efshar lashevet?')."
        ),
        "w16_mayim" to LexiconDetail(
            definition = "Drinking water; grammatically plural noun ending in '-ayim' requiring plural adjectives.",
            hebrewRoot = "מ-י-ם (M-Y-M)",
            usageNotes = "Always takes plural modifiers: 'mayim karim' (cold water), 'mayim mineraliyim' (mineral water)."
        ),
        "w17_lechem" to LexiconDetail(
            definition = "Baked bread loaf or slices; masculine noun.",
            hebrewRoot = "ל-ח-ם (L-Ch-M)",
            usageNotes = "Pairs with 'tari' (fresh) or 'challah' (traditional braided Sabbath bread)."
        ),
        "w18_taim" to LexiconDetail(
            definition = "Adjective meaning 'tasty' or 'delicious' (masculine singular); feminine is 'te'ima'.",
            hebrewRoot = "ט-ע-ם (T-A-M)",
            usageNotes = "From the root 'ta'am' (flavor/taste)."
        ),
        "w19_cheshbon" to LexiconDetail(
            definition = "Restaurant check/bill, bank account, or arithmetic calculation; masculine noun.",
            hebrewRoot = "ח-ש-ב (Ch-Sh-V)",
            usageNotes = "Root shared with 'lachshov' (to think) and 'machshev' (computer)."
        ),
        "w20_uga" to LexiconDetail(
            definition = "Baked pastry or sweet cake; feminine singular noun ending in '-a'.",
            hebrewRoot = "ע-ו-ג (A-V-G)",
            usageNotes = "In construct phrases, 'uga' changes to 'ugat': 'ugat shokolad' (chocolate cake)."
        ),
        "w21_eifo" to LexiconDetail(
            definition = "Interrogative adverb asking 'where?' for location.",
            hebrewRoot = "א-י-פ-ה",
            usageNotes = "Placed at the start of questions: 'Eifo ha-sherutim?' (Where is the restroom?)."
        ),
        "w22_rechov" to LexiconDetail(
            definition = "City road or street; masculine noun (plural 'rechovot').",
            hebrewRoot = "ר-ח-ב (R-Ch-V)",
            usageNotes = "Related to the adjective 'rachav' (wide/broad)."
        ),
        "w23_yamina" to LexiconDetail(
            definition = "Directional adverb meaning 'to the right' / 'rightward'.",
            hebrewRoot = "י-מ-ן (Y-M-N)",
            usageNotes = "Notice the directional '-a' suffix added onto 'yamin' (right side)."
        ),
        "w24_smola" to LexiconDetail(
            definition = "Directional adverb meaning 'to the left' / 'leftward'.",
            hebrewRoot = "ש-מ-א-ל (S-M-'-L)",
            usageNotes = "Uses the directional '-a' suffix attached to 'smol' (left side)."
        ),
        "w25_yashar" to LexiconDetail(
            definition = "Adverb/adjective meaning 'straight ahead', 'direct', or 'honest'.",
            hebrewRoot = "י-ש-ר (Y-Sh-R)",
            usageNotes = "Used in directions ('lech yashar' — go straight) and figuratively ('immediately')."
        ),
        "w26_tachana" to LexiconDetail(
            definition = "Transit stop or station for buses, trains, or light rail; feminine noun.",
            hebrewRoot = "ח-נ-ה (Ch-N-H)",
            usageNotes = "In construct form: 'tachanat otobus' (bus stop) or 'tachana merkazit' (central station)."
        ),
        "w27_hayom" to LexiconDetail(
            definition = "Temporal adverb meaning 'today', literally 'the day' ('ha-' + 'yom').",
            hebrewRoot = "י-ו-ם (Y-V-M)",
            usageNotes = "Compare 'etmol' (yesterday) and 'machar' (tomorrow)."
        ),
        "w28_machar" to LexiconDetail(
            definition = "Temporal adverb meaning 'tomorrow', the day after today.",
            hebrewRoot = "מ-ח-ר (M-Ch-R)",
            usageNotes = "Pair with 'baboker' ('machar baboker') for 'tomorrow morning'."
        ),
        "w29_achshav" to LexiconDetail(
            definition = "Adverb meaning 'now' or 'right now'.",
            hebrewRoot = "ע-כ-ש-ו",
            usageNotes = "Essential time marker in everyday speech; 'me'achshav' means 'from now on'."
        ),
        "w30_mishpacha" to LexiconDetail(
            definition = "Immediate or extended family unit; feminine singular noun.",
            hebrewRoot = "ש-פ-ח (Sh-P-Ch)",
            usageNotes = "Takes feminine adjectives and verbs: 'mishpacha gdola' (a big family)."
        ),
        "w31_ima" to LexiconDetail(
            definition = "Warm everyday noun for 'Mom' / 'Mother'.",
            hebrewRoot = "א-ם ('-M)",
            usageNotes = "Ends in '-a' (originally Aramaic emphatic ending); plural is 'imahot'."
        ),
        "w32_aba" to LexiconDetail(
            definition = "Warm everyday noun for 'Dad' / 'Father'.",
            hebrewRoot = "א-ב ('-B)",
            usageNotes = "Grammatically masculine despite ending in '-a'; plural is 'avot'."
        ),
        "w33_chaver" to LexiconDetail(
            definition = "Close friend, companion, or member of a group (masculine); feminine form is 'chavera'.",
            hebrewRoot = "ח-ב-ר (Ch-V-R)",
            usageNotes = "Root relates to connection and joining ('lechaber' — to connect)."
        ),
        "w34_bayit" to LexiconDetail(
            definition = "Physical house, residence, or emotional sense of home; masculine noun.",
            hebrewRoot = "ב-י-ת (B-Y-T)",
            usageNotes = "With directional suffix: 'habayta' means 'homeward / going home'."
        ),
        "w35_sefer" to LexiconDetail(
            definition = "Printed or digital book, volume, or scroll; masculine noun (plural 'sfarim').",
            hebrewRoot = "ס-פ-ר (S-P-R)",
            usageNotes = "Shares root with 'sifriya' (library), 'sofer' (author), and 'lesaper' (to tell a story)."
        ),
        "w36_shulchan" to LexiconDetail(
            definition = "Piece of furniture with a flat top and legs used for dining or work ('table'); masculine noun.",
            hebrewRoot = "ש-ל-ח-ן (Sh-L-Ch-N)",
            usageNotes = "Irregular plural 'shulchanot' (feminine-looking '-ot' ending, but still takes masculine adjectives)."
        ),
        "w37_cheder" to LexiconDetail(
            definition = "Enclosed space inside a building ('room'); masculine noun (plural 'chadarim').",
            hebrewRoot = "ח-ד-ר (Ch-D-R)",
            usageNotes = "Compound examples: 'cheder shena' (bedroom), 'cheder ochel' (dining room)."
        ),
        "w38_rotze" to LexiconDetail(
            definition = "Present-tense masculine singular verb meaning 'want' / 'wants' (infinitive 'lirtzot').",
            hebrewRoot = "ר-צ-ה (R-Tz-H)",
            usageNotes = "Feminine singular: 'rotza'; masculine plural: 'rotzim'; feminine plural: 'rotrot'."
        ),
        "w39_medaber" to LexiconDetail(
            definition = "Present-tense masculine singular verb meaning 'speak' / 'talking' (infinitive 'ledaber').",
            hebrewRoot = "ד-ב-ר (D-B-R)",
            usageNotes = "Feminine singular: 'medaberet'; shares root with 'davar' (word/thing)."
        ),
        "w40_mevin" to LexiconDetail(
            definition = "Present-tense masculine singular verb meaning 'understand' / 'comprehend' (infinitive 'lehavin').",
            hebrewRoot = "ב-י-ן (B-Y-N)",
            usageNotes = "Feminine singular is 'mevina'; plural is 'mevinim'."
        ),
        "w41_ohev" to LexiconDetail(
            definition = "Present-tense masculine singular verb meaning 'love' or 'like' (infinitive 'le'ehov').",
            hebrewRoot = "א-ה-ב ('-H-V)",
            usageNotes = "Used both for romantic/familial love and for liking foods, hobbies, or music ('ohevet' f.)."
        ),
        "w42_ken" to LexiconDetail(
            definition = "Affirmative response particle meaning 'yes', 'indeed', or 'so'.",
            hebrewRoot = "כ-ו-ן (K-V-N)",
            usageNotes = "Also forms 'ken, bevadai' (yes, certainly)."
        ),
        "w43_lo" to LexiconDetail(
            definition = "Primary negation particle meaning 'no' or 'not', placed directly before verbs or adjectives.",
            hebrewRoot = "ל-א",
            usageNotes = "Pronounced identically to 'lo' (to him), though spelled with Alef (לא)."
        ),
        "w44_sababa" to LexiconDetail(
            definition = "Colloquial Israeli expression meaning 'cool', 'all good', 'no problem', or 'sounds great'.",
            hebrewRoot = "Colloquial Loanword",
            usageNotes = "Widely used in friendly conversation as both a question ('Sababa?') and agreement."
        ),
        "w45_yofi" to LexiconDetail(
            definition = "Noun meaning 'beauty', also used conversationally as 'great!', 'wonderful!', or 'well done!'.",
            hebrewRoot = "י-פ-ה (Y-P-H)",
            usageNotes = "Related to the adjective 'yafe' / 'yafa' (beautiful/nice)."
        )
    )

    private val extraDictionaryEntries: List<DictionaryEntryEntity> = listOf(
        DictionaryEntryEntity(
            entryId = "dict_savlanut",
            hebrewWithNiqqud = "סַבְלָנוּת",
            hebrewPlain = "סבלנות",
            transliteration = "Savlanut",
            englishTranslation = "Patience",
            definition = "Calm endurance and willingness to wait without frustration; feminine abstract noun.",
            partOfSpeech = "Noun",
            hebrewRoot = "ס-ב-ל (S-B-L)",
            exampleHebrewNiqqud = "סַבְלָנוּת הִיא מַפְתֵּחַ לְהַצְלָחָה",
            exampleHebrewPlain = "סבלנות היא מפתח להצלחה",
            exampleTransliteration = "Savlanut hi mafteach lehatzlacha",
            exampleEnglish = "Patience is a key to success",
            usageNotes = "Abstract nouns ending in '-ut' (וּת-) are always grammatically feminine."
        ),
        DictionaryEntryEntity(
            entryId = "dict_ahava",
            hebrewWithNiqqud = "אַהֲבָה",
            hebrewPlain = "אהבה",
            transliteration = "Ahava",
            englishTranslation = "Love / Affection",
            definition = "Deep affection, care, and devotion toward people, places, or ideas; feminine noun.",
            partOfSpeech = "Noun",
            hebrewRoot = "א-ה-ב ('-H-V)",
            exampleHebrewNiqqud = "יֵשׁ לָהֶם אַהֲבָה גְּדוֹלָה לְמוּזִיקָה",
            exampleHebrewPlain = "יש להם אהבה גדולה למוזיקה",
            exampleTransliteration = "Yesh lahem ahava gdola lemuzika",
            exampleEnglish = "They have a great love for music",
            usageNotes = "Directly corresponds to the verb 'ohev' (to love)."
        ),
        DictionaryEntryEntity(
            entryId = "dict_chashuv",
            hebrewWithNiqqud = "חָשׁוּב",
            hebrewPlain = "חשוב",
            transliteration = "Chashuv",
            englishTranslation = "Important",
            definition = "Having high significance, value, or priority; masculine singular adjective (feminine 'chashuva').",
            partOfSpeech = "Adjective",
            hebrewRoot = "ח-ש-ב (Ch-Sh-V)",
            exampleHebrewNiqqud = "זֶה שִׁעוּר חָשׁוּב מְאֹד",
            exampleHebrewPlain = "זה שיעור חשוב מאוד",
            exampleTransliteration = "Ze shi'ur chashuv me'od",
            exampleEnglish = "This is a very important lesson",
            usageNotes = "Shares the root 'Ch-Sh-V' with 'cheshbon' (bill) and 'lachshov' (to think)."
        ),
        DictionaryEntryEntity(
            entryId = "dict_avoda",
            hebrewWithNiqqud = "עֲבוֹדָה",
            hebrewPlain = "עבודה",
            transliteration = "Avoda",
            englishTranslation = "Work / Job",
            definition = "Employment, occupation, task, or physical/mental effort; feminine singular noun.",
            partOfSpeech = "Noun",
            hebrewRoot = "ע-ב-ד (A-V-D)",
            exampleHebrewNiqqud = "אֲנִי הוֹלֵךְ לָעֲבוֹדָה בַּבֹּקֶר",
            exampleHebrewPlain = "אני הולך לעבודה בבוקר",
            exampleTransliteration = "Ani holech la'avoda baboker",
            exampleEnglish = "I go to work in the morning",
            usageNotes = "Related to the verb 'la'avod' (to work) and 'oved' (worker)."
        ),
        DictionaryEntryEntity(
            entryId = "dict_zman",
            hebrewWithNiqqud = "זְמַן",
            hebrewPlain = "זמן",
            transliteration = "Zman",
            englishTranslation = "Time",
            definition = "Duration, period, or available free time; masculine noun (plural 'zmanim').",
            partOfSpeech = "Noun",
            hebrewRoot = "ז-מ-ן (Z-M-N)",
            exampleHebrewNiqqud = "יֵשׁ לִי זְמַן לְקָפֶה קָצָר",
            exampleHebrewPlain = "יש לי זמן לקפה קצר",
            exampleTransliteration = "Yesh li zman lekafe katzar",
            exampleEnglish = "I have time for a quick coffee",
            usageNotes = "Also forms 'bazman' (on time) and 'kol hazman' (all the time)."
        ),
        DictionaryEntryEntity(
            entryId = "dict_shaa",
            hebrewWithNiqqud = "שָׁעָה",
            hebrewPlain = "שעה",
            transliteration = "Sha'a",
            englishTranslation = "Hour / Time of day",
            definition = "Sixty-minute unit of time or the clock time when asking 'Ma hasha'a?'; feminine noun.",
            partOfSpeech = "Noun",
            hebrewRoot = "ש-ע-ה",
            exampleHebrewNiqqud = "סְלִיחָה, מָה הַשָּׁעָה עַכְשָׁו?",
            exampleHebrewPlain = "סליחה, מה השעה עכשיו?",
            exampleTransliteration = "Slicha, ma hasha'a achshav?",
            exampleEnglish = "Excuse me, what time is it now?",
            usageNotes = "Ask 'Ma hasha'a?' for clock time; plural is 'sha'ot' (hours)."
        ),
        DictionaryEntryEntity(
            entryId = "dict_ir",
            hebrewWithNiqqud = "עִיר",
            hebrewPlain = "עיר",
            transliteration = "Ir",
            englishTranslation = "City / Town",
            definition = "Large urban settlement or municipality; feminine noun (irregular plural 'arim').",
            partOfSpeech = "Noun",
            hebrewRoot = "ע-י-ר",
            exampleHebrewNiqqud = "תֵּל אָבִיב הִיא עִיר תּוֹסֶסֶת",
            exampleHebrewPlain = "תל אביב היא עיר תוססת",
            exampleTransliteration = "Tel Aviv hi ir toseset",
            exampleEnglish = "Tel Aviv is a vibrant city",
            usageNotes = "'Ir' is feminine despite having no '-a' ending: say 'ir gdola' (big city)."
        ),
        DictionaryEntryEntity(
            entryId = "dict_lilmod",
            hebrewWithNiqqud = "לִלְמֹד",
            hebrewPlain = "ללמוד",
            transliteration = "Lilmod",
            englishTranslation = "To learn / To study",
            definition = "Verb infinitive meaning to acquire knowledge, study a subject, or practice a skill.",
            partOfSpeech = "Verb",
            hebrewRoot = "ל-מ-ד (L-M-D)",
            exampleHebrewNiqqud = "כֵּיף לִלְמֹד עִבְרִית כָּל יוֹם",
            exampleHebrewPlain = "כיף ללמוד עברית כל יום",
            exampleTransliteration = "Keif lilmod Ivrit kol yom",
            exampleEnglish = "It is fun to learn Hebrew every day",
            usageNotes = "Present tense: 'lomed' (m.) / 'lomedet' (f.); shares root with 'talmid' (student)."
        ),
        DictionaryEntryEntity(
            entryId = "dict_laazor",
            hebrewWithNiqqud = "לַעֲזֹר",
            hebrewPlain = "לעזור",
            transliteration = "La'azor",
            englishTranslation = "To help / To assist",
            definition = "Verb infinitive meaning to give aid, support, or assistance to someone.",
            partOfSpeech = "Verb",
            hebrewRoot = "ע-ז-ר (A-Z-R)",
            exampleHebrewNiqqud = "אֶפְשָׁר לַעֲזֹר לְךָ?",
            exampleHebrewPlain = "אפשר לעזור לך?",
            exampleTransliteration = "Efshar la'azor lecha?",
            exampleEnglish = "May I help you?",
            usageNotes = "Takes the preposition 'le-' before the person helped; related to 'ezra' (help)."
        ),
        DictionaryEntryEntity(
            entryId = "dict_meule",
            hebrewWithNiqqud = "מְעֻלֶּה",
            hebrewPlain = "מעולה",
            transliteration = "Me'ule",
            englishTranslation = "Excellent / Outstanding",
            definition = "High praise adjective meaning top quality, superb, or great (feminine 'me'ula').",
            partOfSpeech = "Adjective",
            hebrewRoot = "ע-ל-ה (A-L-H)",
            exampleHebrewNiqqud = "הַהֲגִיָּה שֶׁלְּךָ מְעֻלָּה!",
            exampleHebrewPlain = "ההגייה שלך מעולה!",
            exampleTransliteration = "Hahagiya shelcha me'ula!",
            exampleEnglish = "Your pronunciation is excellent!",
            usageNotes = "Frequently used as a one-word positive reaction: 'Me'ule!'."
        ),
        DictionaryEntryEntity(
            entryId = "dict_ulay",
            hebrewWithNiqqud = "אוּלַי",
            hebrewPlain = "אולי",
            transliteration = "Ulai",
            englishTranslation = "Maybe / Perhaps",
            definition = "Adverb expressing possibility, uncertainty, or a gentle suggestion.",
            partOfSpeech = "Particle",
            hebrewRoot = "א-ו-ל-י",
            exampleHebrewNiqqud = "אוּלַי נֵלֵךְ לְקָפֶה מָחָר",
            exampleHebrewPlain = "אולי נלך לקפה מחר",
            exampleTransliteration = "Ulai nelech lekafe machar",
            exampleEnglish = "Maybe we'll go for coffee tomorrow",
            usageNotes = "Softens invitations when placed at the start of a sentence."
        ),
        DictionaryEntryEntity(
            entryId = "dict_cham",
            hebrewWithNiqqud = "חַם",
            hebrewPlain = "חם",
            transliteration = "Cham",
            englishTranslation = "Hot / Warm",
            definition = "Having high temperature (weather, food, or drinks) or emotional warmth (feminine 'chama').",
            partOfSpeech = "Adjective",
            hebrewRoot = "ח-מ-ם (Ch-M-M)",
            exampleHebrewNiqqud = "הַיּוֹם חַם מְאֹד בַּחוּץ",
            exampleHebrewPlain = "היום חם מאוד בחוץ",
            exampleTransliteration = "Hayom cham me'od bachutz",
            exampleEnglish = "Today it is very hot outside",
            usageNotes = "To say 'I am hot', Hebrew uses the impersonal dative: 'Cham li' (literally 'it is hot to me')."
        ),
        DictionaryEntryEntity(
            entryId = "dict_kar",
            hebrewWithNiqqud = "קַר",
            hebrewPlain = "קר",
            transliteration = "Kar",
            englishTranslation = "Cold / Cool",
            definition = "Low temperature in weather, beverages, or touch (feminine 'kara', plural 'karim').",
            partOfSpeech = "Adjective",
            hebrewRoot = "ק-ר-ר (Q-R-R)",
            exampleHebrewNiqqud = "אֶפְשָׁר קָפֶה קַר עִם קֶרַח?",
            exampleHebrewPlain = "אפשר קפה קר עם קרח?",
            exampleTransliteration = "Efshar kafe kar im kerach?",
            exampleEnglish = "May I have iced cold coffee?",
            usageNotes = "Like 'cham', express personal sensation with 'Kar li' (I am cold)."
        ),
        DictionaryEntryEntity(
            entryId = "dict_machshev",
            hebrewWithNiqqud = "מַחְשֵׁב",
            hebrewPlain = "מחשב",
            transliteration = "Machshev",
            englishTranslation = "Computer",
            definition = "Electronic device for computation and software; masculine noun (plural 'machshevim').",
            partOfSpeech = "Noun",
            hebrewRoot = "ח-ש-ב (Ch-Sh-V)",
            exampleHebrewNiqqud = "אֲנִי עוֹבֵד עַל הַמַּחְשֵׁב הַיּוֹם",
            exampleHebrewPlain = "אני עובד על המחשב היום",
            exampleTransliteration = "Ani oved al hamachshev hayom",
            exampleEnglish = "I am working on the computer today",
            usageNotes = "Modern Hebrew coinage derived from the root 'Ch-Sh-V' (to think/calculate)."
        ),
        DictionaryEntryEntity(
            entryId = "dict_kesef",
            hebrewWithNiqqud = "כֶּסֶף",
            hebrewPlain = "כסף",
            transliteration = "Kesef",
            englishTranslation = "Money / Silver",
            definition = "Currency used for payment, as well as the precious metal silver; masculine noun.",
            partOfSpeech = "Noun",
            hebrewRoot = "כ-ס-ף (K-S-P)",
            exampleHebrewNiqqud = "כַּמָּה כֶּסֶף זֶה עוֹלֶה?",
            exampleHebrewPlain = "כמה כסף זה עולה?",
            exampleTransliteration = "Kama kesef ze ole?",
            exampleEnglish = "How much money does this cost?",
            usageNotes = "Pair with 'kama' (how much) when shopping or ordering."
        )
    )

    fun buildSeedEntries(): List<DictionaryEntryEntity> {
        val fromCurriculum = CurriculumSeed.words.map { word ->
            val detail = lexiconByWordId[word.wordId]
            DictionaryEntryEntity(
                entryId = "dict_${word.wordId}",
                wordId = word.wordId,
                hebrewWithNiqqud = word.hebrewWithNiqqud,
                hebrewPlain = word.hebrewPlain,
                transliteration = word.transliteration,
                englishTranslation = word.english,
                definition = detail?.definition
                    ?: "${word.partOfSpeech} meaning \"${word.english}\". ${word.pronunciationTip}",
                partOfSpeech = word.partOfSpeech,
                hebrewRoot = detail?.hebrewRoot ?: "",
                exampleHebrewNiqqud = word.exampleHebrewNiqqud,
                exampleHebrewPlain = word.exampleHebrewPlain,
                exampleTransliteration = word.exampleTransliteration,
                exampleEnglish = word.exampleEnglish,
                usageNotes = detail?.usageNotes ?: word.pronunciationTip
            )
        }
        return fromCurriculum + extraDictionaryEntries
    }
}
