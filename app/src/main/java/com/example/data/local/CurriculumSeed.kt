package com.example.data.local

object CurriculumSeed {
    val units = listOf(
        HebrewUnitEntity(
            unitId = "u1_greetings",
            orderIndex = 1,
            title = "Unit 1 • First Greetings",
            subtitle = "Essential hellos, polite expressions & warm introductions",
            badgeLabel = "שָׁלוֹם"
        ),
        HebrewUnitEntity(
            unitId = "u2_cafe",
            orderIndex = 2,
            title = "Unit 2 • Tel Aviv Café",
            subtitle = "Order coffee, pastries, water & ask for the check",
            badgeLabel = "קָפֶה"
        ),
        HebrewUnitEntity(
            unitId = "u3_travel",
            orderIndex = 3,
            title = "Unit 3 • Getting Around",
            subtitle = "Directions, bus & train, numbers & time",
            badgeLabel = "דֶּרֶךְ"
        ),
        HebrewUnitEntity(
            unitId = "u4_home",
            orderIndex = 4,
            title = "Unit 4 • People & Home",
            subtitle = "Family, friends, rooms & daily routines",
            badgeLabel = "בַּיִת"
        ),
        HebrewUnitEntity(
            unitId = "u5_verbs",
            orderIndex = 5,
            title = "Unit 5 • Action & Conversation",
            subtitle = "High-frequency present-tense verbs & everyday phrases",
            badgeLabel = "דִּבּוּר"
        )
    )

    val lessons = listOf(
        HebrewLessonEntity(
            lessonId = "u1_l1",
            unitId = "u1_greetings",
            orderIndex = 1,
            title = "Warm Hellos",
            subtitle = "Shalom, Boker Tov & Toda",
            xpReward = 25,
            estimatedMinutes = 3,
            cachedOffline = true,
            grammarNote = "Hebrew reads right-to-left. Adjective endings agree in gender, so 'tov' (טוֹב, good) stays masculine with masculine nouns like 'boker' (morning).",
            wordCount = 5
        ),
        HebrewLessonEntity(
            lessonId = "u1_l2",
            unitId = "u1_greetings",
            orderIndex = 2,
            title = "Polite Introductions",
            subtitle = "Names, Please & How are you?",
            xpReward = 30,
            estimatedMinutes = 4,
            cachedOffline = true,
            grammarNote = "Adding the suffix '-i' (י-) attaches 'my' directly to nouns: 'shem' (name) becomes 'shmi' (my name).",
            wordCount = 5
        ),
        HebrewLessonEntity(
            lessonId = "u2_l1",
            unitId = "u2_cafe",
            orderIndex = 3,
            title = "Morning Coffee",
            subtitle = "Espresso, tea, milk & sugar",
            xpReward = 30,
            estimatedMinutes = 4,
            cachedOffline = true,
            grammarNote = "Start polite café requests with 'Efshar...' (אֶפְשָׁר, May I have...) followed directly by the item — no separate word for 'to have' is needed.",
            wordCount = 5
        ),
        HebrewLessonEntity(
            lessonId = "u2_l2",
            unitId = "u2_cafe",
            orderIndex = 4,
            title = "At the Bakery",
            subtitle = "Bread, water, delicious & check",
            xpReward = 35,
            estimatedMinutes = 4,
            cachedOffline = true,
            grammarNote = "In Israeli cafés, 'Ha-cheshbon bevakasha' (הַחֶשְׁבּוֹן בְּבַקָּשָׁה) uses the prefix 'ha-' (הַ-) meaning 'the' attached right to the noun.",
            wordCount = 4
        ),
        HebrewLessonEntity(
            lessonId = "u3_l1",
            unitId = "u3_travel",
            orderIndex = 5,
            title = "Streets & Places",
            subtitle = "Where is the station, right & left",
            xpReward = 35,
            estimatedMinutes = 5,
            cachedOffline = true,
            grammarNote = "Ask location with 'Eifo ha-...' (אֵיפֹה הַ-, Where is the...?). Remember 'ha-' fuses to the front of any place noun.",
            wordCount = 4
        ),
        HebrewLessonEntity(
            lessonId = "u3_l2",
            unitId = "u3_travel",
            orderIndex = 6,
            title = "Today & Tomorrow",
            subtitle = "Time words & essential travel nouns",
            xpReward = 40,
            estimatedMinutes = 5,
            cachedOffline = true,
            grammarNote = "'Ha-yom' (הַיּוֹם) literally means 'the day' and translates to 'today', while 'machar' (מָחָר) means 'tomorrow'.",
            wordCount = 4
        ),
        HebrewLessonEntity(
            lessonId = "u4_l1",
            unitId = "u4_home",
            orderIndex = 7,
            title = "Family Circle",
            subtitle = "Mother, father, brother & friend",
            xpReward = 40,
            estimatedMinutes = 5,
            cachedOffline = true,
            grammarNote = "Masculine singular nouns typically shift to feminine with '-a' (ה-) or '-it': 'chaver' (חָבֵר, male friend) vs. 'chavera' (חֲבֵרָה, female friend).",
            wordCount = 4
        ),
        HebrewLessonEntity(
            lessonId = "u4_l2",
            unitId = "u4_home",
            orderIndex = 8,
            title = "Around the House",
            subtitle = "Home, room, book & table",
            xpReward = 40,
            estimatedMinutes = 5,
            cachedOffline = true,
            grammarNote = "The prefix 'ba-' (בְּ-/בַּ-) attaches to nouns for 'in / at the': 'ba-bayit' (בַּבַּיִת) means 'at home'.",
            wordCount = 4
        ),
        HebrewLessonEntity(
            lessonId = "u5_l1",
            unitId = "u5_verbs",
            orderIndex = 9,
            title = "Everyday Actions",
            subtitle = "Want, speak, understand & love",
            xpReward = 45,
            estimatedMinutes = 6,
            cachedOffline = true,
            grammarNote = "Present-tense Hebrew verbs inflect by gender and number only (not person): 'Ani rotze' (m.) / 'Ani rotza' (f.) both mean 'I want'.",
            wordCount = 5
        ),
        HebrewLessonEntity(
            lessonId = "u5_l2",
            unitId = "u5_verbs",
            orderIndex = 10,
            title = "Real Conversations",
            subtitle = "Yes, no, maybe & daily fluency",
            xpReward = 50,
            estimatedMinutes = 6,
            cachedOffline = true,
            grammarNote = "Combine 'Ani lo mevin' (אֲנִי לֹא מֵבִין, I don't understand) with 'Efshar le'at?' (Slowly, please?) to navigate real conversations effortlessly.",
            wordCount = 5
        )
    )

    val words = listOf(
        // Unit 1 Lesson 1
        HebrewWordEntity(
            "w01_shalom", "u1_greetings", "u1_l1",
            "שָׁלוֹם", "שלום", "Shalom", "Hello / Goodbye / Peace",
            "sha-LOM • Stress the second syllable with a clear 'o'.",
            "Greeting",
            "שָׁלוֹם, מַה נִּשְׁמָע?", "שלום, מה נשמע?", "Shalom, ma nishma?", "Hello, how's it going?"
        ),
        HebrewWordEntity(
            "w02_boker_tov", "u1_greetings", "u1_l1",
            "בֹּקֶר טוֹב", "בוקר טוב", "Boker tov", "Good morning",
            "BO-ker tov • Stress on BO; 'r' is softly rolled in the back of the throat.",
            "Greeting",
            "בֹּקֶר טוֹב לְכֻלָּם!", "בוקר טוב לכולם!", "Boker tov lekulam!", "Good morning everyone!"
        ),
        HebrewWordEntity(
            "w03_toda", "u1_greetings", "u1_l1",
            "תּוֹדָה", "תודה", "Toda", "Thank you",
            "to-DA • Stress falls on the final 'DA' syllable.",
            "Expression",
            "תּוֹדָה רַבָּה עַל הָעֶזְרָה", "תודה רבה על העזרה", "Toda raba al ha'ezra", "Thank you very much for the help"
        ),
        HebrewWordEntity(
            "w04_erev_tov", "u1_greetings", "u1_l1",
            "עֶרֶב טוֹב", "ערב טוב", "Erev tov", "Good evening",
            "E-rev tov • Start cleanly on 'E', stress the first syllable of Erev.",
            "Greeting",
            "עֶרֶב טוֹב, אֵיךְ הָיָה הַיּוֹם?", "ערב טוב, איך היה היום?", "Erev tov, eikh haya hayom?", "Good evening, how was the day?"
        ),
        HebrewWordEntity(
            "w05_lehitraot", "u1_greetings", "u1_l1",
            "לְהִתְרָאוֹת", "להתראות", "Lehitra'ot", "See you later",
            "le-hit-ra-OT • Smooth 'h', slight pause before final 'OT'.",
            "Greeting",
            "בַּי, לְהִתְרָאוֹת מָחָר!", "ביי, להתראות מחר!", "Bai, lehitra'ot machar!", "Bye, see you tomorrow!"
        ),
        // Unit 1 Lesson 2
        HebrewWordEntity(
            "w06_bevakasha", "u1_greetings", "u1_l2",
            "בְּבַקָּשָׁה", "בבקשה", "Bevakasha", "Please / You're welcome",
            "be-va-ka-SHA • Rapid light syllables leading to stressed 'SHA'.",
            "Expression",
            "מַיִם, בְּבַקָּשָׁה", "מים, בבקשה", "Mayim, bevakasha", "Water, please"
        ),
        HebrewWordEntity(
            "w07_slicha", "u1_greetings", "u1_l2",
            "סְלִיחָה", "סליחה", "Slicha", "Excuse me / Sorry",
            "sli-KHA • Guttural 'kh' (ח) like clearing a soft breath, stress on KHA.",
            "Expression",
            "סְלִיחָה, אֵיפֹה הַקָּפֶה?", "סליחה, איפה הקפה?", "Slicha, eifo hakafe?", "Excuse me, where is the coffee?"
        ),
        HebrewWordEntity(
            "w08_ma_nishma", "u1_greetings", "u1_l2",
            "מַה נִּשְׁמָע", "מה נשמע", "Ma nishma", "What's up / How are you?",
            "ma nish-MA • Natural casual Israeli greeting; stress final 'MA'.",
            "Phrase",
            "הֵיי דָּוִד, מַה נִּשְׁמָע?", "היי דוד, מה נשמע?", "Hey David, ma nishma?", "Hey David, how's it going?"
        ),
        HebrewWordEntity(
            "w09_shmi", "u1_greetings", "u1_l2",
            "שְׁמִי", "שמי", "Shmi", "My name is",
            "shmi • One crisp syllable blending 'sh' and 'm'.",
            "Pronoun Phrase",
            "שָׁלוֹם, שְׁמִי נֹעָה", "שלום, שמי נועה", "Shalom, shmi Noa", "Hello, my name is Noa"
        ),
        HebrewWordEntity(
            "w10_naim_meod", "u1_greetings", "u1_l2",
            "נָעִים מְאֹד", "נעים מאוד", "Na'im me'od", "Nice to meet you",
            "na-IM me-OD • Open vowel transition between 'a' and 'im'.",
            "Phrase",
            "נָעִים מְאֹד לְהַכִּיר", "נעים מאוד להכיר", "Na'im me'od lehakir", "Very nice to meet you"
        ),
        // Unit 2 Lesson 1
        HebrewWordEntity(
            "w11_kafe", "u2_cafe", "u2_l1",
            "קָפֶה", "קפה", "Kafe", "Coffee",
            "ka-FE • Stress on the final 'FE' syllable.",
            "Noun",
            "אֲנִי רוֹצֶה קָפֶה שָׁחוֹר", "אני רוצה קפה שחור", "Ani rotze kafe shachor", "I want black coffee"
        ),
        HebrewWordEntity(
            "w12_te", "u2_cafe", "u2_l1",
            "תֵּה", "תה", "Te", "Tea",
            "TE • Short crisp 'eh' vowel, never 'tee'.",
            "Noun",
            "תֵּה עִם נַעְנַע בְּבַקָּשָׁה", "תה עם נענע בבקשה", "Te im nana bevakasha", "Tea with mint please"
        ),
        HebrewWordEntity(
            "w13_chalav", "u2_cafe", "u2_l1",
            "חָלָב", "חלב", "Chalav", "Milk",
            "kha-LAV • Deep guttural 'kh' (ח) followed by bright 'LAV'.",
            "Noun",
            "אֶפְשָׁר קְצָת חָלָב?", "אפשר קצת חלב?", "Efshar ktzat chalav?", "May I have some milk?"
        ),
        HebrewWordEntity(
            "w14_sukar", "u2_cafe", "u2_l1",
            "סֻכָּר", "סוכר", "Sukar", "Sugar",
            "su-KAR • Rounded 'oo' then crisp stressed 'KAR'.",
            "Noun",
            "בְּלִי סֻכָּר, תּוֹדָה", "בלי סוכר, תודה", "Bli sukar, toda", "Without sugar, thanks"
        ),
        HebrewWordEntity(
            "w15_efshar", "u2_cafe", "u2_l1",
            "אֶפְשָׁר", "אפשר", "Efshar", "May I / Is it possible",
            "ef-SHAR • Essential polite café opener; stress on 'SHAR'.",
            "Modal",
            "אֶפְשָׁר קָפֶה הָפוּךְ?", "אפשר קפה הפוך?", "Efshar kafe hafuch?", "May I have a latte?"
        ),
        // Unit 2 Lesson 2
        HebrewWordEntity(
            "w16_mayim", "u2_cafe", "u2_l2",
            "מַיִם", "מים", "Mayim", "Water",
            "MA-yim • Stress on the FIRST syllable 'MA'.",
            "Noun",
            "מַיִם קָרִים בְּבַקָּשָׁה", "מים קרים בבקשה", "Mayim karim bevakasha", "Cold water please"
        ),
        HebrewWordEntity(
            "w17_lechem", "u2_cafe", "u2_l2",
            "לֶחֶם", "לחם", "Lechem", "Bread",
            "LE-khem • Stress on 'LE', soft guttural 'kh' in the middle.",
            "Noun",
            "הַלֶּחֶם טָרִי מְאֹד", "הלחם טרי מאוד", "Halechem tari me'od", "The bread is very fresh"
        ),
        HebrewWordEntity(
            "w18_taim", "u2_cafe", "u2_l2",
            "טָעִים", "טעים", "Ta'im", "Delicious / Tasty",
            "ta-IM • Brief glottal glide for Ayin (ע) before 'IM'.",
            "Adjective",
            "זֶה מַמָּשׁ טָעִים!", "זה ממש טעים!", "Ze mamash ta'im!", "This is really delicious!"
        ),
        HebrewWordEntity(
            "w19_cheshbon", "u2_cafe", "u2_l2",
            "חֶשְׁבּוֹן", "חשבון", "Cheshbon", "Check / Bill",
            "khesh-BON • Guttural 'kh', clear 'sh', stressed 'BON'.",
            "Noun",
            "אֶפְשָׁר אֶת הַחֶשְׁבּוֹן?", "אפשר את החשבון?", "Efshar et hacheshbon?", "Can we get the bill?"
        ),
        HebrewWordEntity(
            "w20_uga", "u2_cafe", "u2_l2",
            "עוּגָה", "עוגה", "Uga", "Cake",
            "u-GA • Smooth 'oo' vowel into stressed 'GA'.",
            "Noun",
            "עוּגַת שׁוֹקוֹלָד טְעִימָה", "עוגת שוקולד טעימה", "Ugat shokolad te'ima", "Tasty chocolate cake"
        ),
        // Unit 3 Lesson 1
        HebrewWordEntity(
            "w21_eifo", "u3_travel", "u3_l1",
            "אֵיפֹה", "איפה", "Eifo", "Where",
            "EY-fo • Stress on the first syllable 'EY'.",
            "Question",
            "אֵיפֹה תַּחֲנַת הָרַכֶּבֶת?", "איפה תחנת הרכבת?", "Eifo tachanat harakevet?", "Where is the train station?"
        ),
        HebrewWordEntity(
            "w22_rechov", "u3_travel", "u3_l1",
            "רְחוֹב", "רחוב", "Rechov", "Street",
            "re-KHOV • Soft guttural 'r' and 'kh', ends with 'v'.",
            "Noun",
            "זֶה בִּרְחוֹב דִּיזֶנְגּוֹף", "זה ברחוב דיזנגוף", "Ze birechov Dizengoff", "It is on Dizengoff Street"
        ),
        HebrewWordEntity(
            "w23_yamina", "u3_travel", "u3_l1",
            "יָמִינָה", "ימינה", "Yamina", "To the right",
            "ya-MI-na • Stress on middle syllable 'MI'.",
            "Direction",
            "תִּפְנֶה יָמִינָה בָּרַמְזוֹר", "תפנה ימינה ברמזור", "Tifne yamina baramzor", "Turn right at the traffic light"
        ),
        HebrewWordEntity(
            "w24_smola", "u3_travel", "u3_l1",
            "שְׂמֹאלָה", "שמאלה", "Smola", "To the left",
            "SMO-la • Stress on first syllable 'SMO'.",
            "Direction",
            "הַיָּם שְׂמֹאלָה מִכָּאן", "הים שמאלה מכאן", "Hayam smola mikan", "The sea is left from here"
        ),
        HebrewWordEntity(
            "w25_yashar", "u3_travel", "u3_l1",
            "יָשָׁר", "ישר", "Yashar", "Straight ahead",
            "ya-SHAR • Stress on 'SHAR'.",
            "Direction",
            "לֵךְ יָשָׁר עַד הַכִּכָּר", "לך ישר עד הכיכר", "Lech yashar ad hakikar", "Go straight until the roundabout"
        ),
        // Unit 3 Lesson 2
        HebrewWordEntity(
            "w26_tachana", "u3_travel", "u3_l2",
            "תַּחֲנָה", "תחנה", "Tachana", "Station / Stop",
            "ta-kha-NA • Gentle guttural 'kh' in the middle, stress at the end.",
            "Noun",
            "הַתַּחֲנָה קְרוֹבָה מְאֹד", "התחנה קרובה מאוד", "Hatachana krova me'od", "The station is very close"
        ),
        HebrewWordEntity(
            "w27_hayom", "u3_travel", "u3_l2",
            "הַיּוֹם", "היום", "Hayom", "Today",
            "ha-YOM • Breath 'h' plus stressed 'YOM'.",
            "Time",
            "הַיּוֹם מֶזֶג הָאֲוִיר נָעִים", "היום מזג האוויר נעים", "Hayom mezeg ha'avir na'im", "Today the weather is pleasant"
        ),
        HebrewWordEntity(
            "w28_machar", "u3_travel", "u3_l2",
            "מָחָר", "מחר", "Machar", "Tomorrow",
            "ma-KHAR • Stress on 'KHAR' with guttural ח.",
            "Time",
            "נִפָּגֵשׁ מָחָר בַּבֹּקֶר", "ניפגש מחר בבוקר", "Nipagesh machar baboker", "We'll meet tomorrow morning"
        ),
        HebrewWordEntity(
            "w29_achshav", "u3_travel", "u3_l2",
            "עַכְשָׁו", "עכשיו", "Achshav", "Now",
            "akh-SHAV • Crisp 'akh' into stressed 'SHAV'.",
            "Time",
            "אֲנִי יוֹצֵא עַכְשָׁו", "אני יוצא עכשיו", "Ani yotze achshav", "I am leaving now"
        ),
        // Unit 4 Lesson 1
        HebrewWordEntity(
            "w30_mishpacha", "u4_home", "u4_l1",
            "מִשְׁפָּחָה", "משפחה", "Mishpacha", "Family",
            "mish-pa-KHA • Stress on final 'KHA'.",
            "Noun",
            "הַמִּשְׁפָּחָה שֶׁלִּי גָּרָה בְּחֵיפָה", "המשפחה שלי גרה בחיפה", "Hamishpacha sheli gara beCheifa", "My family lives in Haifa"
        ),
        HebrewWordEntity(
            "w31_ima", "u4_home", "u4_l1",
            "אִמָּא", "אמא", "Ima", "Mom / Mother",
            "I-ma • Stress on the first syllable 'I'.",
            "Noun",
            "אִמָּא מְבַשֶּׁלֶת אֲרוּחַת עֶרֶב", "אמא מבשלת ארוחת ערב", "Ima mevashelet aruchat erev", "Mom is cooking dinner"
        ),
        HebrewWordEntity(
            "w32_aba", "u4_home", "u4_l1",
            "אַבָּא", "אבא", "Aba", "Dad / Father",
            "A-ba • Stress on the first syllable 'A'.",
            "Noun",
            "אַבָּא שׁוֹתֶה קָפֶה", "אבא שותה קפה", "Aba shote kafe", "Dad is drinking coffee"
        ),
        HebrewWordEntity(
            "w33_chaver", "u4_home", "u4_l1",
            "חָבֵר", "חבר", "Chaver", "Friend (m.)",
            "kha-VER • Guttural 'kh', stress on 'VER'.",
            "Noun",
            "הוּא חָבֵר טוֹב שֶׁלִּי", "הוא חבר טוב שלי", "Hu chaver tov sheli", "He is a good friend of mine"
        ),
        // Unit 4 Lesson 2
        HebrewWordEntity(
            "w34_bayit", "u4_home", "u4_l2",
            "בַּיִת", "בית", "Bayit", "House / Home",
            "BA-yit • Stress on 'BA'; gentle glide into 'yit'.",
            "Noun",
            "אֲנִי חוֹזֵר הַבַּיְתָה", "אני חוזר הביתה", "Ani chozer habayta", "I am going home"
        ),
        HebrewWordEntity(
            "w35_sefer", "u4_home", "u4_l2",
            "סֵפֶר", "ספר", "Sefer", "Book",
            "SE-fer • Stress on first syllable 'SE'.",
            "Noun",
            "זֶה סֵפֶר מְעַנְיֵן מְאֹד", "זה ספר מעניין מאוד", "Ze sefer me'anyen me'od", "This is a very interesting book"
        ),
        HebrewWordEntity(
            "w36_shulchan", "u4_home", "u4_l2",
            "שֻׁלְחָן", "שולחן", "Shulchan", "Table",
            "shul-KHAN • Stress on 'KHAN' with clear guttural ח.",
            "Noun",
            "הַסֵּפֶר עַל הַשֻּׁלְחָן", "הספר על השולחן", "Hasefer al hashulchan", "The book is on the table"
        ),
        HebrewWordEntity(
            "w37_cheder", "u4_home", "u4_l2",
            "חֶדֶר", "חדר", "Cheder", "Room",
            "KHE-der • Stress on 'KHE'.",
            "Noun",
            "הַחֶדֶר מוּאָר וְנָקִי", "החדר מואר ונקי", "Hacheder mu'ar venaki", "The room is bright and clean"
        ),
        // Unit 5 Lesson 1
        HebrewWordEntity(
            "w38_rotze", "u5_verbs", "u5_l1",
            "רוֹצֶה", "רוצה", "Rotze", "Want (m. sg.)",
            "ro-TZE • Clear 'ts' sound (צ), stress on 'TZE'.",
            "Verb",
            "אֲנִי רוֹצֶה לִלְמֹד עִבְרִית", "אני רוצה ללמוד עברית", "Ani rotze lilmod Ivrit", "I want to learn Hebrew"
        ),
        HebrewWordEntity(
            "w39_medaber", "u5_verbs", "u5_l1",
            "מְדַבֵּר", "מדבר", "Medaber", "Speak (m. sg.)",
            "me-da-BER • Stress on final 'BER'.",
            "Verb",
            "אֲנִי מְדַבֵּר קְצָת עִבְרִית", "אני מדבר קצת עברית", "Ani medaber ktzat Ivrit", "I speak a little Hebrew"
        ),
        HebrewWordEntity(
            "w40_mevin", "u5_verbs", "u5_l1",
            "מֵבִין", "מבין", "Mevin", "Understand (m. sg.)",
            "me-VIN • Clear 'v', stress on 'VIN'.",
            "Verb",
            "כֵּן, אֲנִי מֵבִין הַכֹּל", "כן, אני מבין הכל", "Ken, ani mevin hakol", "Yes, I understand everything"
        ),
        HebrewWordEntity(
            "w41_ohev", "u5_verbs", "u5_l1",
            "אוֹהֵב", "אוהב", "Ohev", "Love / Like (m. sg.)",
            "o-HEV • Soft 'h' between vowels, stress on 'HEV'.",
            "Verb",
            "אֲנִי אוֹהֵב מוּזִיקָה יִשְׂרְאֵלִית", "אני אוהב מוזיקה ישראלית", "Ani ohev muzika yisraelit", "I love Israeli music"
        ),
        // Unit 5 Lesson 2
        HebrewWordEntity(
            "w42_ken", "u5_verbs", "u5_l2",
            "כֵּן", "כן", "Ken", "Yes",
            "KEN • Single crisp syllable with 'eh' vowel.",
            "Particle",
            "כֵּן, בְּוַדַּאי!", "כן, בוודאי!", "Ken, bevadai!", "Yes, of course!"
        ),
        HebrewWordEntity(
            "w43_lo", "u5_verbs", "u5_l2",
            "לֹא", "לא", "Lo", "No / Not",
            "LO • Clean rounded 'o' vowel.",
            "Particle",
            "לֹא, תּוֹדָה", "לא, תודה", "Lo, toda", "No, thank you"
        ),
        HebrewWordEntity(
            "w44_sababa", "u5_verbs", "u5_l2",
            "סַבָּבָה", "סבבה", "Sababa", "Cool / Sounds great",
            "sa-BA-ba • Classic Israeli slang; stress the middle 'BA'.",
            "Expression",
            "סַבָּבָה, נִתְרָאֶה בְּשֵׁשׁ!", "סבבה, נתראה בשש!", "Sababa, nitra'e beshesh!", "Awesome, see you at six!"
        ),
        HebrewWordEntity(
            "w45_yofi", "u5_verbs", "u5_l2",
            "יֹפִי", "יופי", "Yofi", "Great / Wonderful",
            "YO-fi • Stress on first syllable 'YO'.",
            "Expression",
            "יֹפִי שֶׁל עֲבוֹדָה!", "יופי של עבודה!", "Yofi shel avoda!", "Great job!"
        )
    )

    val achievements = listOf(
        AchievementBadgeEntity(
            badgeId = "badge_streak_1",
            orderIndex = 1,
            title = "First Flame",
            hebrewTitle = "נִיצוֹץ רִאשׁוֹן",
            description = "Complete your first consecutive day of Hebrew study",
            category = AchievementCategory.STREAK,
            targetValue = 1,
            xpBonus = 20
        ),
        AchievementBadgeEntity(
            badgeId = "badge_streak_3",
            orderIndex = 2,
            title = "3-Day Streak",
            hebrewTitle = "הַתְמָדָה שֶׁל 3 יָמִים",
            description = "Maintain a 3-day consecutive Hebrew learning streak",
            category = AchievementCategory.STREAK,
            targetValue = 3,
            xpBonus = 40
        ),
        AchievementBadgeEntity(
            badgeId = "badge_streak_7",
            orderIndex = 3,
            title = "7-Day Streak",
            hebrewTitle = "שָׁבוּעַ שֶׁל עִבְרִית",
            description = "Practice Hebrew for 7 consecutive learning days",
            category = AchievementCategory.STREAK,
            targetValue = 7,
            xpBonus = 75
        ),
        AchievementBadgeEntity(
            badgeId = "badge_streak_14",
            orderIndex = 4,
            title = "14-Day Streak",
            hebrewTitle = "לַפִּיד יְרוּשָׁלַיִם",
            description = "Achieve 14 consecutive days of Hebrew study",
            category = AchievementCategory.STREAK,
            targetValue = 14,
            xpBonus = 150
        ),
        AchievementBadgeEntity(
            badgeId = "badge_perfect_pronunciation",
            orderIndex = 5,
            title = "Perfect Pronunciation",
            hebrewTitle = "הֲגִיָּה מֻשְׁלֶמֶת",
            description = "Score 95% or higher accuracy on a Hebrew pronunciation check",
            category = AchievementCategory.PRONUNCIATION,
            targetValue = 1,
            xpBonus = 75
        ),
        AchievementBadgeEntity(
            badgeId = "badge_pronunciation_5",
            orderIndex = 6,
            title = "Native Cadence",
            hebrewTitle = "מִבְטָא שֶׁל צַבָּר",
            description = "Achieve 5 perfect Hebrew pronunciation scores (95%+ accuracy)",
            category = AchievementCategory.PRONUNCIATION,
            targetValue = 5,
            xpBonus = 150
        ),
        AchievementBadgeEntity(
            badgeId = "badge_vocab_1",
            orderIndex = 7,
            title = "First Word Mastered",
            hebrewTitle = "מִלָּה רִאשׁוֹנָה",
            description = "Reach mastery level 4+ on 1 Hebrew vocabulary word",
            category = AchievementCategory.VOCAB_MASTERY,
            targetValue = 1,
            xpBonus = 25
        ),
        AchievementBadgeEntity(
            badgeId = "badge_words_10",
            orderIndex = 8,
            title = "10 Words Learned",
            hebrewTitle = "עֶשֶׂר מִלִּים",
            description = "Practice and learn 10 unique Hebrew vocabulary words",
            category = AchievementCategory.WORDS_LEARNED,
            targetValue = 10,
            xpBonus = 45
        ),
        AchievementBadgeEntity(
            badgeId = "badge_vocab_5",
            orderIndex = 9,
            title = "Café Conversationalist",
            hebrewTitle = "שִׂיחַת בֵּית קָפֶה",
            description = "Master 5 Hebrew vocabulary words (level 4 or 5)",
            category = AchievementCategory.VOCAB_MASTERY,
            targetValue = 5,
            xpBonus = 50
        ),
        AchievementBadgeEntity(
            badgeId = "badge_vocab_15",
            orderIndex = 10,
            title = "Lexicon Builder",
            hebrewTitle = "בּוֹנֶה אוֹצַר מִלִּים",
            description = "Master 15 Hebrew vocabulary words (level 4 or 5)",
            category = AchievementCategory.VOCAB_MASTERY,
            targetValue = 15,
            xpBonus = 100
        ),
        AchievementBadgeEntity(
            badgeId = "badge_words_100",
            orderIndex = 11,
            title = "100 Words Learned",
            hebrewTitle = "מֵאָה מִלִּים",
            description = "Learn 100 Hebrew words across lessons, challenges & custom cards",
            category = AchievementCategory.WORDS_LEARNED,
            targetValue = 100,
            xpBonus = 250
        ),
        AchievementBadgeEntity(
            badgeId = "badge_stars_20",
            orderIndex = 12,
            title = "Rising Hebrew Scholar",
            hebrewTitle = "תַּלְמִיד חָכָם",
            description = "Accumulate 20 total mastery stars across your vocabulary",
            category = AchievementCategory.MASTERY_STARS,
            targetValue = 20,
            xpBonus = 60
        )
    )

    val defaultVocabularyLists = listOf(
        VocabularyListEntity(
            listId = "list_essentials",
            title = "Core Essentials",
            hebrewTitle = "מִלּוֹת יְסוֹד",
            description = "Everyday greetings, thank-yous & polite Hebrew starters",
            category = "Essentials",
            isSystemDefault = true,
            isPinned = true
        ),
        VocabularyListEntity(
            listId = "list_cafe",
            title = "Tel Aviv Café & Dining",
            hebrewTitle = "בֵּית קָפֶה",
            description = "Coffee, pastries, ordering & asking for the bill offline",
            category = "Dining",
            isSystemDefault = true,
            isPinned = false
        ),
        VocabularyListEntity(
            listId = "list_travel",
            title = "Getting Around Israel",
            hebrewTitle = "נְסִיעוֹת וְדֶרֶךְ",
            description = "Directions, stations, time words & quick travel phrases",
            category = "Travel",
            isSystemDefault = true,
            isPinned = false
        ),
        VocabularyListEntity(
            listId = "list_custom",
            title = "My Saved Study List",
            hebrewTitle = "הָרְשִׁימָה שֶׁלִּי",
            description = "Personal words & custom cards saved for offline review",
            category = "Custom",
            isSystemDefault = true,
            isPinned = false
        )
    )

    val defaultVocabularyListWordRefs: List<VocabularyListWordCrossRef> by lazy {
        val refs = mutableListOf<VocabularyListWordCrossRef>()
        words.filter { it.unitId == "u1_greetings" }.forEachIndexed { idx, w ->
            refs.add(VocabularyListWordCrossRef(listId = "list_essentials", wordId = w.wordId, sortOrder = idx))
        }
        words.filter { it.unitId == "u2_cafe" }.forEachIndexed { idx, w ->
            refs.add(VocabularyListWordCrossRef(listId = "list_cafe", wordId = w.wordId, sortOrder = idx))
        }
        words.filter { it.unitId == "u3_travel" }.forEachIndexed { idx, w ->
            refs.add(VocabularyListWordCrossRef(listId = "list_travel", wordId = w.wordId, sortOrder = idx))
        }
        refs
    }
}

