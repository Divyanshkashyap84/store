package com.example.data.seed

import com.example.data.model.ProductType

data class SeedCategoryTemplate(
    val id: String,
    val nameEn: String,
    val nameGu: String,
    val nameHi: String,
    val slug: String,
    val description: String,
    val iconName: String,
    val displayOrder: Int
)

data class SeedProductTemplate(
    val catalogueNumber: Int,
    val sku: String,
    val sourceName: String,
    val nameEn: String,
    val nameGu: String,
    val nameHi: String,
    val categoryId: String,
    val productType: ProductType,
    val defaultUnitCode: String,
    val aliases: List<String> = emptyList(),
    val needsReview: Boolean = false,
    val reviewNote: String = ""
)

object CatalogSeed109 {
    val starterCategories: List<SeedCategoryTemplate> = listOf(
        SeedCategoryTemplate(
            id = "cat_daily_veg",
            nameEn = "Daily Vegetables",
            nameGu = "રોજિંદા શાકભાજી",
            nameHi = "दैनिक सब्जियाँ",
            slug = "daily-vegetables",
            description = "Everyday kitchen essentials including potato, onion, tomato, and daily sabzi staples.",
            iconName = "eco",
            displayOrder = 1
        ),
        SeedCategoryTemplate(
            id = "cat_leafy_veg",
            nameEn = "Leafy Vegetables",
            nameGu = "પાંદડાવાળા શાકભાજી",
            nameHi = "पत्तेदार सब्जियाँ",
            slug = "leafy-vegetables",
            description = "Fresh farm greens, bhaji, spinach, fenugreek, and leafy bundles.",
            iconName = "grass",
            displayOrder = 2
        ),
        SeedCategoryTemplate(
            id = "cat_root_veg",
            nameEn = "Root Vegetables",
            nameGu = "મૂળિયાં શાકભાજી",
            nameHi = "जड़ वाली सब्जियाँ",
            slug = "root-vegetables",
            description = "Root crops, tubers, bulbs, carrot, beetroot, radish, and yams.",
            iconName = "spa",
            displayOrder = 3
        ),
        SeedCategoryTemplate(
            id = "cat_green_veg",
            nameEn = "Green Vegetables",
            nameGu = "લીલા શાકભાજી",
            nameHi = "हरी सब्जियाँ",
            slug = "green-vegetables",
            description = "Fresh green market produce including okra, capsicum, cabbage, cauliflower, and brinjal.",
            iconName = "yard",
            displayOrder = 4
        ),
        SeedCategoryTemplate(
            id = "cat_gourds",
            nameEn = "Gourds",
            nameGu = "વેલાવાળા શાકભાજી",
            nameHi = "लौकी और बेल वाली सब्जियाँ",
            slug = "gourds",
            description = "Bottle gourd, ridge gourd, sponge gourd, bitter gourd, ivy gourd, and pumpkin.",
            iconName = "local_florist",
            displayOrder = 5
        ),
        SeedCategoryTemplate(
            id = "cat_beans_pulses",
            nameEn = "Beans and Pulses",
            nameGu = "શીંગો અને કઠોળ",
            nameHi = "फलियाँ और दालें",
            slug = "beans-and-pulses",
            description = "Cluster beans, valor, french beans, green peas, tuver, and fresh pods.",
            iconName = "grain",
            displayOrder = 6
        ),
        SeedCategoryTemplate(
            id = "cat_fruits",
            nameEn = "Fruits",
            nameGu = "તાજા ફળો",
            nameHi = "ताजे फल",
            slug = "fruits",
            description = "Everyday fresh fruits including apples, bananas, papaya, chikoo, and pomegranates.",
            iconName = "nutrition",
            displayOrder = 7
        ),
        SeedCategoryTemplate(
            id = "cat_seasonal_fruits",
            nameEn = "Seasonal Fruits",
            nameGu = "મોસમી ફળો",
            nameHi = "मौसमी फल",
            slug = "seasonal-fruits",
            description = "Seasonal mangoes, watermelon, muskmelon, custard apple, jamun, and ber.",
            iconName = "wb_sunny",
            displayOrder = 8
        ),
        SeedCategoryTemplate(
            id = "cat_exotic_fruits",
            nameEn = "Exotic Fruits",
            nameGu = "વિદેશી અને ખાસ ફળો",
            nameHi = "एग्जॉटिक फल",
            slug = "exotic-fruits",
            description = "Specialty fruits including kiwi, dragon fruit, avocado, strawberry, and imported varieties.",
            iconName = "auto_awesome",
            displayOrder = 9
        ),
        SeedCategoryTemplate(
            id = "cat_herbs_spices",
            nameEn = "Herbs and Spices",
            nameGu = "તાજા મસાલા અને હર્બ્સ",
            nameHi = "ताजा मसाले और जड़ी-बूटियाँ",
            slug = "herbs-and-spices",
            description = "Coriander, mint, curry leaves, ginger, garlic, turmeric, lemon, and chilli varieties.",
            iconName = "emoji_nature",
            displayOrder = 10
        ),
        SeedCategoryTemplate(
            id = "cat_packaged",
            nameEn = "Packaged Products",
            nameGu = "પેકેજ્ડ ઉત્પાદનો",
            nameHi = "पैकेज्ड उत्पाद",
            slug = "packaged-products",
            description = "Hygienically packed fresh produce, sweet corn packs, baby corn, mushrooms, and sprouts.",
            iconName = "inventory_2",
            displayOrder = 11
        ),
        SeedCategoryTemplate(
            id = "cat_other_produce",
            nameEn = "Other Fresh Produce",
            nameGu = "અન્ય તાજી ઉપજ",
            nameHi = "अन्य ताजा उपज",
            slug = "other-fresh-produce",
            description = "Specialty seasonal items, raw produce, coconut, and miscellaneous fresh items.",
            iconName = "shopping_basket",
            displayOrder = 12
        )
    )

    private fun p(
        num: Int,
        source: String,
        en: String,
        gu: String,
        hi: String,
        cat: String,
        type: ProductType,
        unit: String = "kg",
        aliases: List<String> = emptyList(),
        review: Boolean = false,
        note: String = ""
    ) = SeedProductTemplate(
        catalogueNumber = num,
        sku = "BV-${num.toString().padStart(4, '0')}",
        sourceName = source,
        nameEn = en,
        nameGu = gu,
        nameHi = hi,
        categoryId = cat,
        productType = type,
        defaultUnitCode = unit,
        aliases = aliases,
        needsReview = review,
        reviewNote = note
    )

    // Strictly 1..109 items matching supplied catalogue rules (110..120 NOT invented)
    val produce109: List<SeedProductTemplate> = listOf(
        // 1..15 Daily & Root Vegetables
        p(1, "Bataka (Regular)", "Potato (Regular)", "બટાકા", "आलू", "cat_daily_veg", ProductType.ROOT, "kg", listOf("Bataka", "Batata", "Aloo", "Potatoes")),
        p(2, "Nava Bataka (New Potato)", "New Potato", "નવા બટાકા", "नया आलू", "cat_daily_veg", ProductType.ROOT, "kg", listOf("Nava Bataka", "New Aloo")),
        p(3, "Lal Bataka (Red Potato)", "Red Potato", "લાલ બટાકા", "लाल आलू", "cat_root_veg", ProductType.ROOT, "kg", listOf("Lal Bataka", "Lal Aloo")),
        p(4, "Baby Potato (Nana Bataka)", "Baby Potato", "નાના બટાકા", "बेबी आलू", "cat_root_veg", ProductType.ROOT, "500 g", listOf("Nana Bataka", "Dum Aloo")),
        p(5, "Dungri (Red Onion)", "Onion (Red)", "ડુંગળી", "प्याज", "cat_daily_veg", ProductType.ROOT, "kg", listOf("Dungri", "Kanda", "Pyaz", "Onion")),
        p(6, "Safed Dungri (White Onion)", "White Onion", "સફેદ ડુંગળી", "सफेद प्याज", "cat_root_veg", ProductType.ROOT, "kg", listOf("Safed Dungri", "Safed Kanda")),
        p(7, "Tameta (Desi Tomato)", "Tomato (Desi)", "ટમેટા", "टमाटर", "cat_daily_veg", ProductType.VEGETABLE, "kg", listOf("Tameta", "Tamatar", "Desi Tomato")),
        p(8, "Item #8 (Ambiguous Local Entry)", "Local Produce Item #8 (Review)", "સ્થાનિક ઉપજ #૮ (ચકાસો)", "स्थानीय उपज #8", "cat_other_produce", ProductType.OTHER, "kg", listOf("Item 8", "Ambiguous"), review = true, note = "Item #8 has an ambiguous common-name mapping. Verify exact local name before publishing."),
        p(9, "Bhinda (Okra / Lady Finger)", "Okra (Lady Finger)", "ભીંડા", "भिंडी", "cat_daily_veg", ProductType.VEGETABLE, "500 g", listOf("Bhinda", "Bhindi", "Okra")),
        p(10, "Ringan (Small Brinjal)", "Brinjal (Small / Ravaiya)", "રવૈયા રીંગણ", "छोटा बैंगन", "cat_daily_veg", ProductType.VEGETABLE, "500 g", listOf("Ravaiya", "Ringan", "Baingan")),
        p(11, "Bharta Ringan (Large Brinjal)", "Large Brinjal (Bharta)", "ભરથાના રીંગણ", "भर्ता बैंगन", "cat_daily_veg", ProductType.VEGETABLE, "kg", listOf("Bharta Ringan", "Bhatta Baingan")),
        p(12, "Kobi (Cabbage)", "Cabbage", "કોબીજ", "पत्ता गोभी", "cat_daily_veg", ProductType.VEGETABLE, "kg", listOf("Kobi", "Patta Gobi")),
        p(13, "Lal Kobi (Red Cabbage)", "Red Cabbage", "લાલ કોબીજ", "लाल पत्ता गोभी", "cat_green_veg", ProductType.EXOTIC, "500 g", listOf("Lal Kobi", "Red Cabbage")),
        p(14, "Flower (Cauliflower)", "Cauliflower", "ફ્લાવર", "फूल गोभी", "cat_daily_veg", ProductType.VEGETABLE, "kg", listOf("Flower", "Phool Gobi", "Gobhi")),
        p(15, "Broccoli", "Broccoli", "બ્રોકોલી", "ब्रोकली", "cat_green_veg", ProductType.EXOTIC, "piece", listOf("Broccoli", "Green Cauliflower")),

        // 16..27 Gourds & Green Vegetables
        p(16, "Dudhi (Bottle Gourd)", "Bottle Gourd (Dudhi)", "દૂધી", "लौकी", "cat_gourds", ProductType.VEGETABLE, "kg", listOf("Dudhi", "Lauki", "Ghiya")),
        p(17, "Turiya (Ridge Gourd)", "Ridge Gourd (Turiya)", "તુરિયા", "तोरई", "cat_gourds", ProductType.VEGETABLE, "500 g", listOf("Turiya", "Turai", "Dodka")),
        p(18, "Galka (Sponge Gourd)", "Sponge Gourd (Galka)", "ગલકા", "गिलकी", "cat_gourds", ProductType.VEGETABLE, "500 g", listOf("Galka", "Gilki", "Nenua")),
        p(19, "Karela (Bitter Gourd)", "Bitter Gourd (Karela)", "કારેલા", "करेला", "cat_gourds", ProductType.VEGETABLE, "500 g", listOf("Karela", "Bitter Melon")),
        p(20, "Tindora (Ivy Gourd)", "Ivy Gourd (Tindora)", "ટીંડોળા", "कुंदरू", "cat_gourds", ProductType.VEGETABLE, "500 g", listOf("Tindora", "Giloda", "Kundru")),
        p(21, "Parval (Pointed Gourd)", "Pointed Gourd (Parval)", "પરવળ", "परवल", "cat_gourds", ProductType.VEGETABLE, "500 g", listOf("Parval", "Parwal")),
        p(22, "Kankoda (Spiny Gourd)", "Spiny Gourd (Kankoda)", "કંકોડા", "कंटोला", "cat_gourds", ProductType.SEASONAL, "250 g", listOf("Kankoda", "Kantola")),
        p(23, "Kolu / Bhopala (Red Pumpkin)", "Red Pumpkin", "કોળું", "कद्दू", "cat_gourds", ProductType.VEGETABLE, "500 g", listOf("Kolu", "Kaddu", "Bhopala")),
        p(24, "Kakdi (Cucumber)", "Cucumber (Desi)", "કાકડી", "खीरा", "cat_green_veg", ProductType.VEGETABLE, "500 g", listOf("Kakdi", "Kheera")),
        p(25, "English Cucumber", "English Cucumber", "ઈંગ્લીશ કાકડી", "इंग्लिश खीरा", "cat_green_veg", ProductType.EXOTIC, "500 g", listOf("Seedless Cucumber")),
        p(26, "Simla Marcha (Green Capsicum)", "Green Capsicum", "કેપ્સીકમ (લીલા)", "शिमला मिर्च (हरी)", "cat_green_veg", ProductType.VEGETABLE, "500 g", listOf("Simla Mirch", "Capsicum")),
        p(27, "Lal-Pila Capsicum (Bell Peppers)", "Red & Yellow Bell Pepper", "લાલ-પીળા કેપ્સીકમ", "लाल-पीली शिमला मिर्च", "cat_green_veg", ProductType.EXOTIC, "250 g", listOf("Bell Pepper", "Colored Capsicum")),

        // 28..37 Beans & Pulses
        p(28, "Guvar (Cluster Beans)", "Cluster Beans (Guvar)", "ગુવાર", "ग्वार फली", "cat_beans_pulses", ProductType.VEGETABLE, "500 g", listOf("Guvar", "Gawar Phali")),
        p(29, "Valor Papdi (Broad Beans)", "Valor Beans (Papdi)", "વાલોર પાપડી", "सेम फली", "cat_beans_pulses", ProductType.VEGETABLE, "500 g", listOf("Valor", "Papdi", "Sem")),
        p(30, "Surti Papdi", "Surti Papdi", "સુરતી પાપડી", "सुरती पापड़ी", "cat_beans_pulses", ProductType.SEASONAL, "500 g", listOf("Surti Papdi", "Val Papdi")),
        p(31, "Choli (Cowpea Beans)", "Cowpea Beans (Choli)", "ચોળી", "लोबिया फली", "cat_beans_pulses", ProductType.VEGETABLE, "500 g", listOf("Choli", "Lobia")),
        p(32, "Fansi (French Beans)", "French Beans", "ફણસી", "फ्रेंच बीन्स", "cat_beans_pulses", ProductType.VEGETABLE, "500 g", listOf("Fansi", "Beans")),
        p(33, "Lilva Tuver (Green Pigeon Peas)", "Green Tuver (Lilva)", "લીલવા તુવેર", "हरी तुअर", "cat_beans_pulses", ProductType.SEASONAL, "500 g", listOf("Lilva", "Tuver", "Toor")),
        p(34, "Vatana (Green Peas)", "Green Peas (Pods)", "લીલા વટાણા", "हरी मटर", "cat_beans_pulses", ProductType.SEASONAL, "kg", listOf("Vatana", "Matar")),
        p(35, "Desi Chana (Green Chickpeas)", "Green Chana (Zinjra)", "લીલા ચણા", "हरा चना", "cat_beans_pulses", ProductType.SEASONAL, "250 g", listOf("Lilva Chana", "Zinjra")),
        p(36, "Sargavo (Drumstick)", "Drumstick (Saragvo)", "સરગવો", "सहजन", "cat_green_veg", ProductType.VEGETABLE, "250 g", listOf("Sargavo", "Sahjan", "Moringa")),
        p(37, "Kacha Kela (Raw Banana)", "Raw Banana", "કાચા કેળા", "कच्चा केला", "cat_green_veg", ProductType.VEGETABLE, "500 g", listOf("Kacha Kela")),

        // 38..48 Leafy Vegetables
        p(38, "Palak (Spinach)", "Spinach (Palak)", "પાલક", "पालक", "cat_leafy_veg", ProductType.LEAFY, "bunch", listOf("Palak", "Spinach")),
        p(39, "Methi (Fenugreek Leaves)", "Fenugreek Leaves (Methi)", "મેથી", "मेथी", "cat_leafy_veg", ProductType.LEAFY, "bunch", listOf("Methi", "Kasuri")),
        p(40, "Tandaljo (Amaranth Leaves)", "Red/Green Amaranth (Tandaljo)", "તાંદળજો", "चौलाई", "cat_leafy_veg", ProductType.LEAFY, "bunch", listOf("Tandaljo", "Chaulai")),
        p(41, "Suva Bhaji (Dill Leaves)", "Dill Leaves (Suva)", "સુવા ભાજી", "सोया साग", "cat_leafy_veg", ProductType.LEAFY, "bunch", listOf("Suva", "Soya")),
        p(42, "Mogri (Radish Pods)", "Radish Pods (Mogri)", "મોગરી", "मोगरी", "cat_green_veg", ProductType.SEASONAL, "250 g", listOf("Mogri", "Sengri")),
        p(43, "Lili Dungri (Spring Onion)", "Spring Onion", "લીલી ડુંગળી", "हरा प्याज", "cat_leafy_veg", ProductType.LEAFY, "bunch", listOf("Lili Dungri", "Hara Pyaz")),
        p(44, "Lilu Lasan (Green Garlic)", "Green Garlic", "લીલું લસણ", "हरा लहसुन", "cat_leafy_veg", ProductType.SEASONAL, "250 g", listOf("Lilu Lasan", "Hara Lahsun")),
        p(45, "Sarso / Rai Bhaji (Mustard Greens)", "Mustard Greens", "સરસવ ભાજી", "सरसों का साग", "cat_leafy_veg", ProductType.SEASONAL, "bunch", listOf("Sarson")),
        p(46, "Khatti Bhaji (Chuka)", "Sorrel Leaves (Khatti Bhaji)", "ખાટી ભાજી", "खट्टी भाजी", "cat_leafy_veg", ProductType.LEAFY, "bunch", listOf("Chuka")),
        p(47, "Luni Bhaji (Purslane)", "Purslane Greens (Luni)", "લૂણી ભાજી", "कुलफा", "cat_leafy_veg", ProductType.LEAFY, "bunch", listOf("Luni")),
        p(48, "Iceberg Lettuce", "Iceberg Lettuce", "લેટ્યુસ", "आइसबर्ग लेट्यूस", "cat_leafy_veg", ProductType.EXOTIC, "piece", listOf("Lettuce", "Salad Leaf")),

        // 49..58 Root Vegetables
        p(49, "Lal Gajar (Red Carrot)", "Red Carrot (Desi)", "લાલ ગાજર", "लाल गाजर", "cat_root_veg", ProductType.ROOT, "500 g", listOf("Gajar", "Carrot")),
        p(50, "Orange Carrot", "Orange Carrot", "ઓરેન્જ ગાજર", "नारंगी गाजर", "cat_root_veg", ProductType.ROOT, "500 g", listOf("English Carrot")),
        p(51, "Mula (White Radish)", "White Radish (Mula)", "મૂળા", "मूली", "cat_root_veg", ProductType.ROOT, "500 g", listOf("Mula", "Mooli")),
        p(52, "Beetroot", "Beetroot", "બીટ", "चुकंदर", "cat_root_veg", ProductType.ROOT, "500 g", listOf("Beet", "Chukandar")),
        p(53, "Shakariya (Sweet Potato)", "Sweet Potato", "શક્કરિયા", "शकरकंद", "cat_root_veg", ProductType.ROOT, "500 g", listOf("Shakariya", "Shakarkand")),
        p(54, "Suran (Elephant Foot Yam)", "Elephant Foot Yam (Suran)", "સૂરણ", "जिमीकंद", "cat_root_veg", ProductType.ROOT, "500 g", listOf("Suran", "Jimikand")),
        p(55, "Ratalu (Purple Yam)", "Purple Yam (Ratalu)", "રતાળુ", "रतालू", "cat_root_veg", ProductType.SEASONAL, "500 g", listOf("Ratalu", "Undhiyu Yam")),
        p(56, "Arvi / Patra Root (Colocasia)", "Colocasia Root (Arvi)", "અળવી", "अरबी", "cat_root_veg", ProductType.ROOT, "500 g", listOf("Arvi", "Alvi")),
        p(57, "Shalgam (Turnip)", "Turnip", "શલગમ", "शलगम", "cat_root_veg", ProductType.ROOT, "500 g", listOf("Shalgam")),
        p(58, "Lili Haldar (Fresh Turmeric)", "Fresh Raw Turmeric", "લીલી હળદર", "कच्ची हल्दी", "cat_root_veg", ProductType.SEASONAL, "250 g", listOf("Lili Haldar", "Amba Haldar")),

        // 59..68 Herbs, Spices & Chilli Varieties (kept separate!)
        p(59, "Kothmir (Coriander Leaves)", "Fresh Coriander", "કોથમીર", "हरा धनिया", "cat_herbs_spices", ProductType.LEAFY, "bunch", listOf("Kothmir", "Dhaniya", "Cilantro")),
        p(60, "Fudino (Mint Leaves)", "Fresh Mint (Pudina)", "ફુદીનો", "पुदीना", "cat_herbs_spices", ProductType.LEAFY, "bunch", listOf("Fudino", "Pudina")),
        p(61, "Mitho Limdo (Curry Leaves)", "Curry Leaves", "મીઠો લીમડો", "कड़ी पत्ता", "cat_herbs_spices", ProductType.LEAFY, "bunch", listOf("Kadi Patta", "Limdo")),
        p(62, "Adu (Fresh Ginger)", "Ginger (Adu)", "આદુ", "अदरक", "cat_herbs_spices", ProductType.ROOT, "250 g", listOf("Adu", "Adrak")),
        p(63, "Lasan (Dry Garlic)", "Garlic (Dry)", "લસણ", "लहसुन", "cat_herbs_spices", ProductType.ROOT, "250 g", listOf("Lasan", "Lahsun")),
        p(64, "Limbu (Lemon)", "Lemon (Kagzi)", "લીંબુ", "नींबू", "cat_herbs_spices", ProductType.FRUIT, "250 g", listOf("Limbu", "Nimbu")),
        p(65, "Tikha Marcha (Spicy Green Chilli)", "Green Chilli (Spicy / Tikhi)", "તીખા લીલા મરચા", "तीखी हरी मिर्च", "cat_herbs_spices", ProductType.VEGETABLE, "250 g", listOf("Tikha Marcha", "Hari Mirch")),
        p(66, "Bhavnagri Marcha", "Bhavnagri Green Chilli", "ભાવનગરી મરચા", "भावनगरी मिर्च", "cat_herbs_spices", ProductType.VEGETABLE, "250 g", listOf("Bhavnagri", "Stuffed Chilli")),
        p(67, "Gholar Marcha (Big Green Chilli)", "Gholar / Big Chilli", "ઘોલર મરચા", "मोटी हरी मिर्च", "cat_herbs_spices", ProductType.VEGETABLE, "250 g", listOf("Gholar", "Badi Mirch")),
        p(68, "Lal Taza Marcha (Fresh Red Chilli)", "Fresh Red Chilli", "તાજા લાલ મરચા", "ताजी लाल मिर्च", "cat_herbs_spices", ProductType.SEASONAL, "250 g", listOf("Lal Marcha", "Achar Mirch")),

        // 69..70 Overlapping Guava preserved separately!
        p(69, "Jamfal (Safed / White Guava)", "Guava (White Flesh)", "સફેદ જામફળ", "सफेद अमरूद", "cat_fruits", ProductType.FRUIT, "kg", listOf("Jamfal", "Amrood", "Peru"), review = true, note = "Items #69 and #70 have overlapping guava entries — confirm distinct white vs pink guava varieties."),
        p(70, "Jamfal (Gulabi / Pink Guava)", "Guava (Pink Flesh)", "ગુલાબી જામફળ", "गुलाबी अमरूद", "cat_fruits", ProductType.FRUIT, "kg", listOf("Lal Jamfal", "Pink Guava"), review = true, note = "Items #69 and #70 have overlapping guava entries — confirm distinct white vs pink guava varieties."),

        // 71..79 Apple A/B/C & Daily Fruits (A/B/C preserved separately!)
        p(71, "A Apple (Grade A)", "Apple — A Grade", "સફરજન (A ગ્રેડ)", "सेब (A ग्रेड)", "cat_fruits", ProductType.FRUIT, "kg", listOf("A Apple", "Safarjan", "Seb")),
        p(72, "B Apple (Grade B)", "Apple — B Grade", "સફરજન (B ગ્રેડ)", "सेब (B ग्रेड)", "cat_fruits", ProductType.FRUIT, "kg", listOf("B Apple", "Safarjan")),
        p(73, "C Apple (Grade C)", "Apple — C Grade", "સફરજન (C ગ્રેડ)", "सेब (C ग्रेड)", "cat_fruits", ProductType.FRUIT, "kg", listOf("C Apple", "Safarjan")),
        p(74, "Kela (Robusta Banana)", "Banana (Robusta)", "કેળા", "केला", "cat_fruits", ProductType.FRUIT, "dozen", listOf("Kela", "Kele")),
        p(75, "Elaichi Kela (Small Banana)", "Elaichi Banana", "એલચી કેળા", "इलायची केला", "cat_fruits", ProductType.FRUIT, "dozen", listOf("Elaichi Kela")),
        p(76, "Papaiyu (Papaya)", "Papaya", "પપૈયું", "पपीता", "cat_fruits", ProductType.FRUIT, "kg", listOf("Papaiyu", "Papita")),
        p(77, "Chikoo (Sapota)", "Chikoo (Sapodilla)", "ચીકુ", "चीकू", "cat_fruits", ProductType.FRUIT, "kg", listOf("Chikoo")),
        p(78, "Dadam (Pomegranate)", "Pomegranate", "દાડમ", "अनार", "cat_fruits", ProductType.FRUIT, "kg", listOf("Dadam", "Anar")),
        p(79, "Mosambi (Sweet Lime)", "Sweet Lime (Mosambi)", "મોસંબી", "मौसंबी", "cat_fruits", ProductType.FRUIT, "kg", listOf("Mosambi")),

        // 80..93 Seasonal Fruits & Mango Varieties (all mango varieties kept separate!)
        p(80, "Kesar Keri (Gir Kesar Mango)", "Kesar Mango", "કેસર કેરી", "केसर आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", listOf("Kesar", "Keri", "Aam")),
        p(81, "Hapus Keri (Alphonso Mango)", "Alphonso Mango (Hapus)", "હાફૂસ કેરી", "हाफूस आम", "cat_seasonal_fruits", ProductType.SEASONAL, "dozen", listOf("Hapus", "Alphonso")),
        p(82, "Totapuri Keri (Totapuri Mango)", "Totapuri Mango", "તોતાપુરી કેરી", "तोतापुरी आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", listOf("Totapuri")),
        p(83, "Dasheri Keri (Dasheri Mango)", "Dasheri Mango", "દશેરી કેરી", "दशहरी आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", listOf("Dasheri")),
        p(84, "Langdo Keri (Langda Mango)", "Langdo Mango", "લંગડો કેરી", "लंगड़ा आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", listOf("Langdo", "Langda")),
        p(85, "Rajapuri Keri (Raw Pickling Mango)", "Rajapuri Raw Mango", "રાજાપુરી કાચી કેરી", "राजापुरी कच्चा आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", listOf("Rajapuri", "Kachi Keri")),
        p(86, "Tarbuch (Watermelon)", "Watermelon", "તરબૂચ", "तरबूज", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", listOf("Tarbuch", "Kalingar")),
        p(87, "Kharbuja / Sakkar Teti (Muskmelon)", "Muskmelon", "શક્કરટેટી", "खरबूजा", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", listOf("Sakkar Teti", "Kharbuja")),
        p(88, "Lili Draksh (Green Grapes)", "Green Grapes", "લીલી દ્રાક્ષ", "हरे अंगूर", "cat_seasonal_fruits", ProductType.SEASONAL, "500 g", listOf("Draksh", "Angoor")),
        p(89, "Kali Draksh (Black Grapes)", "Black Grapes", "કાળી દ્રાક્ષ", "काले अंगूर", "cat_seasonal_fruits", ProductType.SEASONAL, "500 g", listOf("Kali Draksh")),
        p(90, "Sitafal (Custard Apple)", "Custard Apple (Sitafal)", "સીતાફળ", "शरीफा", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", listOf("Sitafal", "Sharifa")),
        p(91, "Jambu (Java Plum)", "Jamun (Jambu)", "જાંબુ", "जामुन", "cat_seasonal_fruits", ProductType.SEASONAL, "250 g", listOf("Jambu", "Jamun")),
        p(92, "Bor (Indian Jujube)", "Indian Jujube (Bor)", "બોર", "बेर", "cat_seasonal_fruits", ProductType.SEASONAL, "500 g", listOf("Bor", "Ber")),
        p(93, "Santra / Narangi (Orange)", "Orange (Nagpur)", "સંતરા", "संतरा", "cat_fruits", ProductType.FRUIT, "kg", listOf("Santra", "Orange")),

        // 94..100 Exotic & Specialty Fruits
        p(94, "Pineapple (Ananas)", "Pineapple", "અનાનસ", "अनानास", "cat_fruits", ProductType.FRUIT, "piece", listOf("Ananas")),
        p(95, "Kiwi", "Kiwi (Imported)", "કીવી", "कीवी", "cat_exotic_fruits", ProductType.EXOTIC, "packet", listOf("Kiwi")),
        p(96, "Dragon Fruit (Kamalam)", "Dragon Fruit", "ડ્રેગન ફ્રુટ", "ड्रैगन फ्रूट", "cat_exotic_fruits", ProductType.EXOTIC, "piece", listOf("Kamalam", "Pitaya")),
        p(97, "Avocado", "Avocado", "એવોકાડો", "एवोकाडो", "cat_exotic_fruits", ProductType.EXOTIC, "piece", listOf("Butter Fruit")),
        p(98, "Strawberry", "Strawberry", "સ્ટ્રોબેરી", "स्ट्रॉबेरी", "cat_exotic_fruits", ProductType.EXOTIC, "packet", listOf("Strawberry")),
        p(99, "Pear (Naspati)", "Pear (Nashpati)", "નાશપાતી", "नाशपाती", "cat_fruits", ProductType.FRUIT, "kg", listOf("Nashpati", "Babugosha")),
        p(100, "Kaju Fal / Anjeer (Fresh Fig)", "Fresh Fig (Anjeer)", "તાજા અંજીર", "ताजा अंजीर", "cat_exotic_fruits", ProductType.EXOTIC, "250 g", listOf("Anjeer", "Fig")),

        // 101..109 Packaged & Other Fresh Produce
        p(101, "Sweet Corn (Makai)", "Sweet Corn (Cob / Pack)", "મીઠી મકાઈ", "स्वीट कॉर्न", "cat_packaged", ProductType.PACKAGED, "packet", listOf("Makai", "Bhutta")),
        p(102, "Baby Corn Pack", "Baby Corn (Pack)", "બેબી કોર્ન પેક", "बेबी कॉर्न पैक", "cat_packaged", ProductType.PACKAGED, "packet", listOf("Baby Corn")),
        p(103, "Button Mushroom Pack", "Button Mushroom (Pack)", "મશરૂમ પેક", "बटन मशरूम पैक", "cat_packaged", ProductType.PACKAGED, "packet", listOf("Mushroom")),
        p(104, "Frozen / Packed Green Peas", "Green Peas (Packed)", "વટાણા પેકેટ", "मटर पैकेट", "cat_packaged", ProductType.PACKAGED, "packet", listOf("Peas Pack")),
        p(105, "Mix Sprouts Pack (Kathol)", "Mixed Sprouts Pack", "ફણગાવેલા કઠોળ", "मिक्स स्प्राउट्स पैक", "cat_packaged", ProductType.PACKAGED, "packet", listOf("Sprouts", "Mung")),
        p(106, "Nariyel (Fresh Coconut)", "Fresh Coconut", "નાળિયેર", "नारियल", "cat_other_produce", ProductType.OTHER, "piece", listOf("Nariyel", "Shriphal")),
        p(107, "Traphan / Singoda (Water Chestnut)", "Water Chestnut (Singoda)", "શિંગોડા", "सिंघाड़ा", "cat_other_produce", ProductType.SEASONAL, "500 g", listOf("Singoda")),
        p(108, "Kacha Amla (Indian Gooseberry)", "Amla (Gooseberry)", "આમળા", "आंवला", "cat_other_produce", ProductType.SEASONAL, "500 g", listOf("Amla", "Amla")),
        p(109, "Cherry Tomato Pack", "Cherry Tomato (Pack)", "ચેરી ટમેટા પેક", "चेरी टमाटर पैक", "cat_packaged", ProductType.PACKAGED, "packet", listOf("Cherry Tomato"))
    )
}
