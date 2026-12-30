package com.example.data.seed

import com.example.data.model.ProductType
import com.example.data.model.SaleOption
import com.example.data.model.StockUnit
import kotlin.math.roundToLong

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

data class SeedPackOption(
    val optionName: String,
    val unitCode: String,
    val baseUnitConversion: Double,
    val sellingPricePaise: Long,
    val regularPricePaise: Long,
    val quantityStep: Double = 1.0,
    val minimumSaleQty: Double = 1.0,
    val maximumSaleQty: Double = 15.0,
    val isDefault: Boolean = false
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
    val reviewNote: String = "",
    val baseSellingPricePaise: Long = 0L,
    val baseRegularPricePaise: Long = 0L,
    val startingStock: Double = 40.0,
    val lowStockThreshold: Double = 8.0,
    val featured: Boolean = false,
    val imageUrl: String = "",
    val packOptions: List<SeedPackOption> = emptyList()
) {
    fun buildSaleOptions(): List<SaleOption> {
        if (packOptions.isNotEmpty()) {
            return packOptions.mapIndexed { idx, opt ->
                SaleOption(
                    id = "opt_${catalogueNumber}_${idx + 1}",
                    optionName = opt.optionName,
                    unitCode = opt.unitCode,
                    baseUnitConversion = opt.baseUnitConversion,
                    quantityStep = opt.quantityStep,
                    minimumSaleQty = opt.minimumSaleQty,
                    maximumSaleQty = opt.maximumSaleQty,
                    regularPricePaise = opt.regularPricePaise,
                    sellingPricePaise = opt.sellingPricePaise,
                    defaultOption = opt.isDefault,
                    active = true
                )
            }
        }
        val unitEnum = StockUnit.fromWire(defaultUnitCode)
        return listOf(
            SaleOption(
                id = "opt_${catalogueNumber}_1",
                optionName = unitEnum.wireCode,
                unitCode = unitEnum.wireCode,
                baseUnitConversion = unitEnum.defaultConversionToBase,
                quantityStep = 1.0,
                minimumSaleQty = 1.0,
                maximumSaleQty = 20.0,
                regularPricePaise = baseRegularPricePaise,
                sellingPricePaise = baseSellingPricePaise,
                defaultOption = true,
                active = true
            )
        )
    }
}

object CatalogSeed109 {
    const val PRODUCE_CDN_BASE_URL = "https://bajrangvegetablestore.vercel.app/produce"

    val starterCategories: List<SeedCategoryTemplate> = listOf(
        SeedCategoryTemplate(
            id = "cat_daily_veg",
            nameEn = "Daily Vegetables",
            nameGu = "રોજિંદા શાકભાજી",
            nameHi = "दैनिक सब्जियाँ",
            slug = "daily-vegetables",
            description = "Everyday kitchen essentials including potato, onion, tomato, brinjal, cabbage, cauliflower, and okra.",
            iconName = "eco",
            displayOrder = 1
        ),
        SeedCategoryTemplate(
            id = "cat_leafy_veg",
            nameEn = "Leafy Vegetables",
            nameGu = "પાંદડાવાળા શાકભાજી",
            nameHi = "पत्तेदार सब्जियाँ",
            slug = "leafy-vegetables",
            description = "Fresh farm greens including methi, palak, tandalja, spring onion, green garlic, dill leaves, and patra.",
            iconName = "grass",
            displayOrder = 2
        ),
        SeedCategoryTemplate(
            id = "cat_root_veg",
            nameEn = "Root Vegetables",
            nameGu = "મૂળિયાં શાકભાજી",
            nameHi = "जड़ वाली सब्जियाँ",
            slug = "root-vegetables",
            description = "Root crops, tubers, and yams including radish, beetroot, carrot, suran, ratalu, sweet potato, and arbi.",
            iconName = "spa",
            displayOrder = 3
        ),
        SeedCategoryTemplate(
            id = "cat_green_veg",
            nameEn = "Green Vegetables",
            nameGu = "લીલા શાકભાજી",
            nameHi = "हरी सब्जियाँ",
            slug = "green-vegetables",
            description = "Cucumber, capsicum, drumstick, raw banana, mogri, raw tomato, broccoli, and zucchini.",
            iconName = "yard",
            displayOrder = 4
        ),
        SeedCategoryTemplate(
            id = "cat_gourds",
            nameEn = "Gourds",
            nameGu = "વેલાવાળા શાકભાજી",
            nameHi = "लौकी और बेल वाली सब्जियाँ",
            slug = "gourds",
            description = "Bottle gourd, bitter gourd, ivy gourd, sponge gourd, pointed gourd, ridge gourd, tinda, and kantola.",
            iconName = "local_florist",
            displayOrder = 5
        ),
        SeedCategoryTemplate(
            id = "cat_beans_pulses",
            nameEn = "Beans and Pulses",
            nameGu = "શીંગો અને કઠોળ",
            nameHi = "फलियाँ और दालें",
            slug = "beans-and-pulses",
            description = "Cowpea, cluster beans, tuver, green peas, valor, surti papdi, french beans, shelled dana, and peanuts.",
            iconName = "grain",
            displayOrder = 6
        ),
        SeedCategoryTemplate(
            id = "cat_fruits",
            nameEn = "Fruits",
            nameGu = "તાજા ફળો",
            nameHi = "ताजे फल",
            slug = "fruits",
            description = "Everyday fresh fruits including Grade A/B/C apples, chikoo, pomegranate, banana, papaya, guava, mosambi, and orange.",
            iconName = "nutrition",
            displayOrder = 7
        ),
        SeedCategoryTemplate(
            id = "cat_seasonal_fruits",
            nameEn = "Seasonal Fruits",
            nameGu = "મોસમી ફળો",
            nameHi = "मौसमी फल",
            slug = "seasonal-fruits",
            description = "Seasonal Kesar, Alphonso, Totapuri, Badam, Sundari, Langda mangoes, watermelon, grapes, sitafal, and ber.",
            iconName = "wb_sunny",
            displayOrder = 8
        ),
        SeedCategoryTemplate(
            id = "cat_exotic_fruits",
            nameEn = "Exotic Fruits",
            nameGu = "વિદેશી અને ખાસ ફળો",
            nameHi = "एग्जॉटिक फल",
            slug = "exotic-fruits",
            description = "Specialty fruits including strawberry, raspberry, and kiwi.",
            iconName = "auto_awesome",
            displayOrder = 9
        ),
        SeedCategoryTemplate(
            id = "cat_herbs_spices",
            nameEn = "Herbs and Spices",
            nameGu = "તાજા મસાલા અને હર્બ્સ",
            nameHi = "ताजा मसाले और जड़ी-बूटियाँ",
            slug = "herbs-and-spices",
            description = "Coriander, mint, curry leaves, ginger, dry garlic, lemon, and regional chilli varieties.",
            iconName = "emoji_nature",
            displayOrder = 10
        ),
        SeedCategoryTemplate(
            id = "cat_packaged",
            nameEn = "Packaged Products",
            nameGu = "પેકેજ્ડ ઉત્પાદનો",
            nameHi = "पैकेज्ड उत्पाद",
            slug = "packaged-products",
            description = "Hygienically cleaned and packed peeled garlic, green peas packets, and cherry tomatoes.",
            iconName = "inventory_2",
            displayOrder = 11
        ),
        SeedCategoryTemplate(
            id = "cat_other_produce",
            nameEn = "Other Fresh Produce",
            nameGu = "અન્ય તાજી ઉપજ",
            nameHi = "अन्य ताजा उपज",
            slug = "other-fresh-produce",
            description = "Fresh coconut, corn/maize, amla, and seasonal water chestnut (singhada).",
            iconName = "shopping_basket",
            displayOrder = 12
        )
    )

    private fun buildPacksForUnit(
        unit: String,
        priceRupees: Int,
        mrpRupees: Int
    ): List<SeedPackOption> {
        val cleanSell = (priceRupees * 100L).coerceAtLeast(500L)
        val cleanMrp = (mrpRupees * 100L).coerceAtLeast(cleanSell)
        return when (unit.lowercase()) {
            "kg" -> listOf(
                SeedPackOption(
                    optionName = "250 g",
                    unitCode = "250 g",
                    baseUnitConversion = 0.25,
                    sellingPricePaise = roundRupeePaise(cleanSell * 0.28),
                    regularPricePaise = roundRupeePaise(cleanMrp * 0.28),
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 12.0,
                    isDefault = false
                ),
                SeedPackOption(
                    optionName = "500 g",
                    unitCode = "500 g",
                    baseUnitConversion = 0.5,
                    sellingPricePaise = roundRupeePaise(cleanSell * 0.52),
                    regularPricePaise = roundRupeePaise(cleanMrp * 0.52),
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 15.0,
                    isDefault = true
                ),
                SeedPackOption(
                    optionName = "1 kg",
                    unitCode = "kg",
                    baseUnitConversion = 1.0,
                    sellingPricePaise = cleanSell,
                    regularPricePaise = cleanMrp,
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 20.0,
                    isDefault = false
                ),
                SeedPackOption(
                    optionName = "2 kg",
                    unitCode = "kg",
                    baseUnitConversion = 2.0,
                    sellingPricePaise = roundRupeePaise(cleanSell * 1.92),
                    regularPricePaise = roundRupeePaise(cleanMrp * 2.0),
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 10.0,
                    isDefault = false
                )
            )
            "500 g" -> listOf(
                SeedPackOption(
                    optionName = "250 g",
                    unitCode = "250 g",
                    baseUnitConversion = 0.5,
                    sellingPricePaise = roundRupeePaise(cleanSell * 0.55),
                    regularPricePaise = roundRupeePaise(cleanMrp * 0.55),
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 12.0,
                    isDefault = false
                ),
                SeedPackOption(
                    optionName = "500 g",
                    unitCode = "500 g",
                    baseUnitConversion = 1.0,
                    sellingPricePaise = cleanSell,
                    regularPricePaise = cleanMrp,
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 16.0,
                    isDefault = true
                ),
                SeedPackOption(
                    optionName = "1 kg",
                    unitCode = "kg",
                    baseUnitConversion = 2.0,
                    sellingPricePaise = roundRupeePaise(cleanSell * 1.92),
                    regularPricePaise = roundRupeePaise(cleanMrp * 2.0),
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 10.0,
                    isDefault = false
                )
            )
            "250 g" -> listOf(
                SeedPackOption(
                    optionName = "250 g",
                    unitCode = "250 g",
                    baseUnitConversion = 1.0,
                    sellingPricePaise = cleanSell,
                    regularPricePaise = cleanMrp,
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 16.0,
                    isDefault = true
                ),
                SeedPackOption(
                    optionName = "500 g",
                    unitCode = "500 g",
                    baseUnitConversion = 2.0,
                    sellingPricePaise = roundRupeePaise(cleanSell * 1.92),
                    regularPricePaise = roundRupeePaise(cleanMrp * 2.0),
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 10.0,
                    isDefault = false
                )
            )
            "bunch" -> listOf(
                SeedPackOption(
                    optionName = "1 Bunch",
                    unitCode = "bunch",
                    baseUnitConversion = 1.0,
                    sellingPricePaise = cleanSell,
                    regularPricePaise = cleanMrp,
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 15.0,
                    isDefault = true
                ),
                SeedPackOption(
                    optionName = "2 Bunches",
                    unitCode = "bunch",
                    baseUnitConversion = 2.0,
                    sellingPricePaise = roundRupeePaise(cleanSell * 1.9),
                    regularPricePaise = roundRupeePaise(cleanMrp * 2.0),
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 8.0,
                    isDefault = false
                )
            )
            "dozen" -> listOf(
                SeedPackOption(
                    optionName = "6 Pcs (Half Dozen)",
                    unitCode = "piece",
                    baseUnitConversion = 0.5,
                    sellingPricePaise = roundRupeePaise(cleanSell * 0.55),
                    regularPricePaise = roundRupeePaise(cleanMrp * 0.55),
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 10.0,
                    isDefault = false
                ),
                SeedPackOption(
                    optionName = "1 Dozen (12 Pcs)",
                    unitCode = "dozen",
                    baseUnitConversion = 1.0,
                    sellingPricePaise = cleanSell,
                    regularPricePaise = cleanMrp,
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 10.0,
                    isDefault = true
                )
            )
            "packet" -> listOf(
                SeedPackOption(
                    optionName = "1 Packet",
                    unitCode = "packet",
                    baseUnitConversion = 1.0,
                    sellingPricePaise = cleanSell,
                    regularPricePaise = cleanMrp,
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 12.0,
                    isDefault = true
                ),
                SeedPackOption(
                    optionName = "2 Packets",
                    unitCode = "packet",
                    baseUnitConversion = 2.0,
                    sellingPricePaise = roundRupeePaise(cleanSell * 1.94),
                    regularPricePaise = roundRupeePaise(cleanMrp * 2.0),
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 6.0,
                    isDefault = false
                )
            )
            else -> listOf(
                SeedPackOption(
                    optionName = "1 Piece",
                    unitCode = "piece",
                    baseUnitConversion = 1.0,
                    sellingPricePaise = cleanSell,
                    regularPricePaise = cleanMrp,
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 15.0,
                    isDefault = true
                ),
                SeedPackOption(
                    optionName = "2 Pieces",
                    unitCode = "piece",
                    baseUnitConversion = 2.0,
                    sellingPricePaise = roundRupeePaise(cleanSell * 1.92),
                    regularPricePaise = roundRupeePaise(cleanMrp * 2.0),
                    quantityStep = 1.0,
                    minimumSaleQty = 1.0,
                    maximumSaleQty = 8.0,
                    isDefault = false
                )
            )
        }
    }

    private fun roundRupeePaise(rawPaise: Double): Long {
        val rupees = (rawPaise / 100.0).roundToLong().coerceAtLeast(5L)
        return rupees * 100L
    }

    private fun p(
        num: Int,
        source: String,
        en: String,
        gu: String,
        hi: String,
        cat: String,
        type: ProductType,
        unit: String = "kg",
        priceRs: Int,
        mrpRs: Int = ((priceRs * 115) / 100).coerceAtLeast(priceRs + 4),
        stock: Double = 45.0,
        featured: Boolean = false,
        aliases: List<String> = emptyList(),
        review: Boolean = false,
        note: String = ""
    ): SeedProductTemplate {
        val skuCode = "BV-${num.toString().padStart(4, '0')}"
        val packs = buildPacksForUnit(unit, priceRs, mrpRs)
        val minSell = packs.minOf { it.sellingPricePaise }
        val minReg = packs.minOf { it.regularPricePaise }
        return SeedProductTemplate(
            catalogueNumber = num,
            sku = skuCode,
            sourceName = source,
            nameEn = en,
            nameGu = gu,
            nameHi = hi,
            categoryId = cat,
            productType = type,
            defaultUnitCode = unit,
            aliases = aliases,
            needsReview = review,
            reviewNote = note,
            baseSellingPricePaise = minSell,
            baseRegularPricePaise = minReg,
            startingStock = stock,
            lowStockThreshold = if (stock >= 40.0) 8.0 else 5.0,
            featured = featured,
            imageUrl = "$PRODUCE_CDN_BASE_URL/${skuCode.lowercase()}.jpg",
            packOptions = packs
        )
    }

    // Strictly 1..109 items matching exact BAJRANG VEGETABLE store register (110..120 NOT invented)
    val produce109: List<SeedProductTemplate> = listOf(
        p(1, "बटाका", "Potato", "બટાકા", "आलू", "cat_daily_veg", ProductType.ROOT, "kg", priceRs = 34, mrpRs = 40, stock = 120.0, featured = true, aliases = listOf("Bataka", "Batata", "Aloo", "Potato")),
        p(2, "डुंगरी", "Onion", "ડુંગળી", "प्याज", "cat_daily_veg", ProductType.ROOT, "kg", priceRs = 42, mrpRs = 50, stock = 110.0, featured = true, aliases = listOf("Dungri", "Kanda", "Pyaz", "Onion")),
        p(3, "टामेटा", "Tomato", "ટમેટા", "टमाटर", "cat_daily_veg", ProductType.VEGETABLE, "kg", priceRs = 40, mrpRs = 48, stock = 95.0, featured = true, aliases = listOf("Tameta", "Tamatar", "Tomato")),
        p(4, "कोबीज", "Cabbage", "કોબીજ", "पत्ता गोभी", "cat_daily_veg", ProductType.VEGETABLE, "kg", priceRs = 36, mrpRs = 42, stock = 65.0, aliases = listOf("Kobi", "Patta Gobi", "Cabbage")),
        p(5, "फुलावर", "Cauliflower", "ફ્લાવર", "फूलगोभी", "cat_daily_veg", ProductType.VEGETABLE, "kg", priceRs = 48, mrpRs = 56, stock = 55.0, featured = true, aliases = listOf("Flower", "Fulavar", "Phool Gobi")),
        p(6, "दुधी", "Bottle Gourd", "દૂધી", "लौकी", "cat_gourds", ProductType.VEGETABLE, "kg", priceRs = 40, mrpRs = 48, stock = 60.0, aliases = listOf("Dudhi", "Lauki", "Ghiya")),
        p(7, "रींगण", "Brinjal / Eggplant", "રીંગણ", "बैंगन", "cat_daily_veg", ProductType.VEGETABLE, "500 g", priceRs = 28, mrpRs = 34, stock = 50.0, aliases = listOf("Ringan", "Baingan", "Brinjal")),
        p(8, "भुट्टा", "Bharta Brinjal / Corn", "ભુટ્ટા (ભરથાના રીંગણ)", "भुट्टा / भर्ता बैंगन", "cat_daily_veg", ProductType.VEGETABLE, "kg", priceRs = 52, mrpRs = 60, stock = 42.0, aliases = listOf("Bhutta", "Bharta", "Bhatta"), review = true, note = "Item #8 ('भुट्टा'): confirm Vastral customer display label as Bharta Brinjal vs Corn (#55)."),
        p(9, "रवैया", "Small Brinjal (Ravaiya)", "રવૈયા રીંગણ", "छोटा बैंगन (रवैया)", "cat_daily_veg", ProductType.VEGETABLE, "500 g", priceRs = 34, mrpRs = 40, stock = 48.0, aliases = listOf("Ravaiya", "Small Brinjal")),
        p(10, "काकडी", "Cucumber", "કાકડી", "खीरा ककड़ी", "cat_green_veg", ProductType.VEGETABLE, "500 g", priceRs = 25, mrpRs = 30, stock = 70.0, featured = true, aliases = listOf("Kakdi", "Kheera", "Cucumber")),
        p(11, "कारेला", "Bitter Gourd", "કારેલા", "करेला", "cat_gourds", ProductType.VEGETABLE, "500 g", priceRs = 38, mrpRs = 45, stock = 40.0, aliases = listOf("Karela", "Bitter Gourd")),
        p(12, "भीन्डा", "Ladyfinger / Okra", "ભીંડા", "भिंडी", "cat_daily_veg", ProductType.VEGETABLE, "500 g", priceRs = 36, mrpRs = 44, stock = 65.0, featured = true, aliases = listOf("Bhinda", "Bhindi", "Okra")),
        p(13, "टींडोला", "Ivy Gourd (Tindora)", "ટીંડોળા", "कुंदरू / टिंडोरा", "cat_gourds", ProductType.VEGETABLE, "500 g", priceRs = 38, mrpRs = 45, stock = 50.0, aliases = listOf("Tindora", "Giloda", "Kundru")),
        p(14, "चोली", "Cowpea (Choli)", "ચોળી", "लोबिया फली", "cat_beans_pulses", ProductType.VEGETABLE, "500 g", priceRs = 44, mrpRs = 52, stock = 36.0, aliases = listOf("Choli", "Chawli", "Lobia")),
        p(15, "गवार", "Cluster Beans", "ગુવાર", "ग्वार फली", "cat_beans_pulses", ProductType.VEGETABLE, "500 g", priceRs = 46, mrpRs = 55, stock = 44.0, aliases = listOf("Guvar", "Gawar", "Cluster Beans")),
        p(16, "तुवेर", "Pigeon Peas (Tuver)", "તુવેર", "हरी तुअर", "cat_beans_pulses", ProductType.SEASONAL, "500 g", priceRs = 62, mrpRs = 72, stock = 38.0, aliases = listOf("Tuver", "Toor", "Lilva")),
        p(17, "वटाणा", "Green Peas", "વટાણા", "हरी मटर", "cat_beans_pulses", ProductType.SEASONAL, "500 g", priceRs = 56, mrpRs = 65, stock = 52.0, featured = true, aliases = listOf("Vatana", "Matar", "Green Peas")),
        p(18, "वालोर", "Flat Beans (Valor)", "વાલોર", "वालोर / सेम", "cat_beans_pulses", ProductType.VEGETABLE, "500 g", priceRs = 48, mrpRs = 56, stock = 40.0, aliases = listOf("Valor", "Sem", "Flat Beans")),
        p(19, "गलका", "Sponge Gourd (Gilki)", "ગલકા", "गिलकी", "cat_gourds", ProductType.VEGETABLE, "500 g", priceRs = 32, mrpRs = 38, stock = 45.0, aliases = listOf("Galka", "Gilki", "Sponge Gourd")),
        p(20, "देशी मरचा", "Desi Chilli", "દેશી મરચા", "देसी हरी मिर्च", "cat_herbs_spices", ProductType.VEGETABLE, "250 g", priceRs = 24, mrpRs = 28, stock = 42.0, aliases = listOf("Desi Marcha", "Hari Mirch")),
        p(21, "सीमला मरचा", "Capsicum / Bell Pepper", "કેપ્સીકમ (સીમલા મરચા)", "शिमला मिर्च", "cat_green_veg", ProductType.VEGETABLE, "500 g", priceRs = 42, mrpRs = 50, stock = 54.0, featured = true, aliases = listOf("Simla Marcha", "Capsicum", "Bell Pepper")),
        p(22, "जाडा मरचा", "Thick Chilli", "જાડા મરચા", "मोटी हरी मिर्च", "cat_herbs_spices", ProductType.VEGETABLE, "250 g", priceRs = 26, mrpRs = 30, stock = 36.0, aliases = listOf("Jada Marcha", "Bhavnagri", "Thick Chilli")),
        p(23, "वढवाणी मरचा", "Wadhvani Chilli", "વઢવાણી મરચા", "वढवाणी मिर्च", "cat_herbs_spices", ProductType.SEASONAL, "250 g", priceRs = 32, mrpRs = 38, stock = 30.0, aliases = listOf("Wadhvani", "Achar Marcha")),
        p(24, "मेथी", "Fenugreek Leaves", "મેથી", "मेथी भाजी", "cat_leafy_veg", ProductType.LEAFY, "bunch", priceRs = 20, mrpRs = 25, stock = 75.0, featured = true, aliases = listOf("Methi", "Fenugreek")),
        p(25, "पालक", "Spinach", "પાલક", "पालक", "cat_leafy_veg", ProductType.LEAFY, "bunch", priceRs = 20, mrpRs = 25, stock = 80.0, featured = true, aliases = listOf("Palak", "Spinach")),
        p(26, "तांदलीया भाजी", "Amaranth Leaves (Tandalja)", "તાંદળજા ભાજી", "चौलाई साग", "cat_leafy_veg", ProductType.LEAFY, "bunch", priceRs = 20, mrpRs = 24, stock = 45.0, aliases = listOf("Tandalja", "Chaulai", "Amaranth")),
        p(27, "लीली डुंगरी", "Spring Onion / Green Onion", "લીલી ડુંગળી", "हरा प्याज", "cat_leafy_veg", ProductType.LEAFY, "bunch", priceRs = 24, mrpRs = 30, stock = 50.0, aliases = listOf("Lili Dungri", "Spring Onion")),
        p(28, "मूला", "Radish", "મૂળા", "मूली", "cat_root_veg", ProductType.ROOT, "500 g", priceRs = 24, mrpRs = 28, stock = 55.0, aliases = listOf("Mula", "Mooli", "Radish")),
        p(29, "लीलु लसण", "Green Garlic", "લીલું લસણ", "हरा लहसुन", "cat_leafy_veg", ProductType.SEASONAL, "250 g", priceRs = 45, mrpRs = 54, stock = 40.0, aliases = listOf("Lilu Lasan", "Green Garlic")),
        p(30, "कोथमीर", "Coriander Leaves", "કોથમીર", "हरा धनिया", "cat_herbs_spices", ProductType.LEAFY, "bunch", priceRs = 15, mrpRs = 20, stock = 100.0, featured = true, aliases = listOf("Kothmir", "Dhaniya", "Coriander")),

        p(31, "पोदीनो", "Mint Leaves", "ફુદીનો", "पुदीना", "cat_herbs_spices", ProductType.LEAFY, "bunch", priceRs = 15, mrpRs = 20, stock = 70.0, aliases = listOf("Podino", "Fudino", "Pudina", "Mint")),
        p(32, "मोगरी", "Radish Pods (Mogri)", "મોગરી", "मोगरी", "cat_green_veg", ProductType.SEASONAL, "250 g", priceRs = 34, mrpRs = 40, stock = 28.0, aliases = listOf("Mogri", "Radish Pods")),
        p(33, "परवर", "Pointed Gourd (Parwal)", "પરવળ", "परवल", "cat_gourds", ProductType.VEGETABLE, "500 g", priceRs = 54, mrpRs = 64, stock = 38.0, aliases = listOf("Parvar", "Parwal", "Pointed Gourd")),
        p(34, "तुरीया", "Ridge Gourd (Turai)", "તુરિયા", "तोरई", "cat_gourds", ProductType.VEGETABLE, "500 g", priceRs = 36, mrpRs = 44, stock = 46.0, aliases = listOf("Turiya", "Turai", "Ridge Gourd")),
        p(35, "काला भुट्टा", "Black Bharta Brinjal", "કાળા ભુટ્ટા", "काला भर्ता बैंगन", "cat_daily_veg", ProductType.VEGETABLE, "kg", priceRs = 54, mrpRs = 64, stock = 35.0, aliases = listOf("Kala Bhutta", "Black Brinjal")),
        p(36, "गुलाबी रवैया", "Pink Small Brinjal (Gulabi Ravaiya)", "ગુલાબી રવૈયા", "गुलाबी छोटा बैंगन", "cat_daily_veg", ProductType.VEGETABLE, "500 g", priceRs = 38, mrpRs = 45, stock = 36.0, aliases = listOf("Gulabi Ravaiya", "Pink Brinjal")),
        p(37, "सुरती पापडी", "Surti Papdi", "સુરતી પાપડી", "सुरती पापड़ी", "cat_beans_pulses", ProductType.SEASONAL, "500 g", priceRs = 64, mrpRs = 76, stock = 42.0, aliases = listOf("Surti Papdi", "Papdi")),
        p(38, "दाणावाली पापडी", "Seeded Papdi (Danawali Papdi)", "દાણાવાળી પાપડી", "दानेवाली पापड़ी", "cat_beans_pulses", ProductType.SEASONAL, "500 g", priceRs = 68, mrpRs = 80, stock = 34.0, aliases = listOf("Danawali Papdi", "Seeded Papdi")),
        p(39, "सुरण", "Elephant Foot Yam (Suran)", "સૂરણ", "जिमीकंद / सूरन", "cat_root_veg", ProductType.ROOT, "500 g", priceRs = 44, mrpRs = 52, stock = 45.0, aliases = listOf("Suran", "Yam", "Jimikand")),
        p(40, "रतालुं", "Purple Yam (Ratalu)", "રતાળુ", "रतालू", "cat_root_veg", ProductType.SEASONAL, "500 g", priceRs = 68, mrpRs = 78, stock = 32.0, aliases = listOf("Ratalu", "Purple Yam")),
        p(41, "बीट", "Beetroot", "બીટ", "चुकंदर", "cat_root_veg", ProductType.ROOT, "500 g", priceRs = 28, mrpRs = 34, stock = 56.0, aliases = listOf("Beet", "Beetroot", "Chukandar")),
        p(42, "गाजर", "Carrot", "ગાજર", "गाजर", "cat_root_veg", ProductType.ROOT, "500 g", priceRs = 32, mrpRs = 38, stock = 68.0, featured = true, aliases = listOf("Gajar", "Carrot")),
        p(43, "नानी बटाकी", "Baby Potato", "નાની બટાકી", "छोटा आलू (बेबी आलू)", "cat_root_veg", ProductType.ROOT, "500 g", priceRs = 26, mrpRs = 32, stock = 50.0, aliases = listOf("Nani Bataki", "Baby Potato")),
        p(44, "शक्करीया", "Sweet Potato", "શક્કરિયા", "शकरकंद", "cat_root_veg", ProductType.ROOT, "500 g", priceRs = 34, mrpRs = 40, stock = 44.0, aliases = listOf("Shakariya", "Shakarkand", "Sweet Potato")),
        p(45, "फणसी", "French Beans", "ફણસી", "फ्रेंच बीन्स", "cat_beans_pulses", ProductType.VEGETABLE, "500 g", priceRs = 52, mrpRs = 60, stock = 42.0, aliases = listOf("Fansi", "French Beans")),
        p(46, "वटाणा दाणा", "Shelled Green Peas", "વટાણા દાણા", "छिली हरी मटर", "cat_beans_pulses", ProductType.SEASONAL, "250 g", priceRs = 45, mrpRs = 52, stock = 32.0, aliases = listOf("Vatana Dana", "Shelled Peas")),
        p(47, "तुवेर दाणा", "Shelled Pigeon Peas", "તુવેર દાણા", "छिली हरी तुअर", "cat_beans_pulses", ProductType.SEASONAL, "250 g", priceRs = 52, mrpRs = 60, stock = 30.0, aliases = listOf("Tuver Dana", "Lilva Dana")),
        p(48, "वाल दाणा", "Shelled Field Beans (Val Dana)", "વાલ દાણા", "वाल दाना", "cat_beans_pulses", ProductType.SEASONAL, "250 g", priceRs = 55, mrpRs = 65, stock = 28.0, aliases = listOf("Val Dana", "Papdi Dana")),
        p(49, "चणा", "Green Chickpeas (Chana)", "લીલા ચણા", "हरा चना", "cat_beans_pulses", ProductType.SEASONAL, "250 g", priceRs = 38, mrpRs = 45, stock = 30.0, aliases = listOf("Chana", "Zinjra")),
        p(50, "आदु", "Ginger", "આદુ", "अदरक", "cat_herbs_spices", ProductType.ROOT, "250 g", priceRs = 34, mrpRs = 40, stock = 65.0, featured = true, aliases = listOf("Adu", "Adrak", "Ginger")),
        p(51, "लीली हलदर", "Fresh / Green Turmeric", "લીલી હળદર", "कच्ची हल्दी", "cat_root_veg", ProductType.SEASONAL, "250 g", priceRs = 32, mrpRs = 38, stock = 34.0, aliases = listOf("Lili Haldar", "Fresh Turmeric")),
        p(52, "मगफली", "Peanuts / Groundnuts", "મગફળી", "मूंगफली", "cat_beans_pulses", ProductType.SEASONAL, "500 g", priceRs = 68, mrpRs = 78, stock = 45.0, aliases = listOf("Magfali", "Singdana", "Peanuts")),
        p(53, "सुकु लसण", "Dry Garlic", "સૂકું લસણ", "सूखा लहसुन", "cat_herbs_spices", ProductType.ROOT, "250 g", priceRs = 58, mrpRs = 68, stock = 60.0, featured = true, aliases = listOf("Suku Lasan", "Garlic", "Lahsun")),
        p(54, "फोलेलुं लसण", "Peeled Garlic", "ફોલેલું લસણ", "छिला हुआ लहसुन", "cat_packaged", ProductType.PACKAGED, "250 g", priceRs = 78, mrpRs = 90, stock = 28.0, aliases = listOf("Folelu Lasan", "Peeled Garlic")),
        p(55, "मकाई", "Corn / Maize", "મકાઈ", "भुट्टा / मक्का", "cat_other_produce", ProductType.SEASONAL, "piece", priceRs = 20, mrpRs = 25, stock = 60.0, aliases = listOf("Makai", "Corn", "Sweet Corn")),
        p(56, "टीनसा", "Indian Round Gourd (Tinda)", "ટીંડા", "टिंडा", "cat_gourds", ProductType.VEGETABLE, "500 g", priceRs = 46, mrpRs = 54, stock = 34.0, aliases = listOf("Tinsa", "Tinda", "Round Gourd")),
        p(57, "लीमडो", "Curry Leaves", "મીઠો લીમડો", "कड़ी पत्ता", "cat_herbs_spices", ProductType.LEAFY, "bunch", priceRs = 10, mrpRs = 15, stock = 85.0, aliases = listOf("Limdo", "Kadi Patta", "Curry Leaves")),
        p(58, "पांदडा", "Colocasia / Patra Leaves", "પાતરાના પાંદડા", "अरबी के पत्ते (पात्रा)", "cat_leafy_veg", ProductType.LEAFY, "bunch", priceRs = 25, mrpRs = 30, stock = 42.0, aliases = listOf("Pandada", "Patra Leaves", "Alvi Patta")),
        p(59, "लीबुं", "Lemon", "લીંબુ", "नींबू", "cat_herbs_spices", ProductType.FRUIT, "250 g", priceRs = 30, mrpRs = 36, stock = 75.0, featured = true, aliases = listOf("Limbu", "Nimbu", "Lemon")),
        p(60, "काचा केला", "Raw Banana", "કાચા કેળા", "कच्चा केला", "cat_green_veg", ProductType.VEGETABLE, "500 g", priceRs = 32, mrpRs = 38, stock = 48.0, aliases = listOf("Kacha Kela", "Raw Banana")),

        p(61, "A ऐपल", "Grade A Apple", "A ગ્રેડ સફરજન", "A ग्रेड सेब", "cat_fruits", ProductType.FRUIT, "kg", priceRs = 210, mrpRs = 240, stock = 45.0, featured = true, aliases = listOf("A Apple", "Safarjan", "Apple")),
        p(62, "B ऐपल", "Grade B Apple", "B ગ્રેડ સફરજન", "B ग्रेड सेब", "cat_fruits", ProductType.FRUIT, "kg", priceRs = 165, mrpRs = 190, stock = 40.0, aliases = listOf("B Apple", "Safarjan")),
        p(63, "C ऐपल", "Grade C Apple", "C ગ્રેડ સફરજન", "C ग्रेड सेब", "cat_fruits", ProductType.FRUIT, "kg", priceRs = 120, mrpRs = 140, stock = 42.0, aliases = listOf("C Apple", "Safarjan")),
        p(64, "चीकुं", "Sapota (Chikoo)", "ચીકુ", "चीकू", "cat_fruits", ProductType.FRUIT, "kg", priceRs = 76, mrpRs = 90, stock = 50.0, aliases = listOf("Chikoo", "Sapota")),
        p(65, "दाडम", "Pomegranate", "દાડમ", "अनार", "cat_fruits", ProductType.FRUIT, "kg", priceRs = 168, mrpRs = 195, stock = 46.0, featured = true, aliases = listOf("Dadam", "Anar", "Pomegranate")),
        p(66, "केला", "Banana", "કેળા", "केला", "cat_fruits", ProductType.FRUIT, "dozen", priceRs = 60, mrpRs = 70, stock = 85.0, featured = true, aliases = listOf("Kela", "Banana")),
        p(67, "पपैयुं", "Papaya", "પપૈયું", "पपीता", "cat_fruits", ProductType.FRUIT, "kg", priceRs = 54, mrpRs = 64, stock = 55.0, aliases = listOf("Papaiyu", "Papita", "Papaya")),
        p(68, "सीताफल", "Custard Apple", "સીતાફળ", "शरीफा / सीताफल", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", priceRs = 115, mrpRs = 135, stock = 30.0, aliases = listOf("Sitafal", "Custard Apple")),
        p(69, "जामफल", "Guava (White Flesh)", "જામફળ (સફેદ)", "अमरूद (जामफल)", "cat_fruits", ProductType.FRUIT, "kg", priceRs = 78, mrpRs = 92, stock = 42.0, aliases = listOf("Jamfal", "Guava", "Amrood"), review = true, note = "Items #69 (Jamfal) and #70 (Peru) represent distinct guava grades — keep separate."),
        p(70, "पेरुं", "Guava (Pink / Peru)", "પેરું (ગુલાબી જામફળ)", "पेरू (गुलाबी अमरूद)", "cat_fruits", ProductType.FRUIT, "kg", priceRs = 86, mrpRs = 100, stock = 38.0, aliases = listOf("Peru", "Pink Guava"), review = true, note = "Items #69 (Jamfal) and #70 (Peru) represent distinct guava grades — keep separate."),
        p(71, "नाशपती", "Pear", "નાશપાતી", "नाशपाती", "cat_fruits", ProductType.FRUIT, "kg", priceRs = 145, mrpRs = 170, stock = 32.0, aliases = listOf("Nashpati", "Pear")),
        p(72, "मोसंबी", "Sweet Lime (Mosambi)", "મોસંબી", "मौसंबी", "cat_fruits", ProductType.FRUIT, "kg", priceRs = 84, mrpRs = 96, stock = 52.0, aliases = listOf("Mosambi", "Sweet Lime")),
        p(73, "नारंगी", "Orange / Tangerine", "નારંગી", "नारंगी", "cat_fruits", ProductType.FRUIT, "kg", priceRs = 98, mrpRs = 115, stock = 45.0, aliases = listOf("Narangi", "Orange")),
        p(74, "नारीयल", "Coconut", "નાળિયેર", "नारियल", "cat_other_produce", ProductType.OTHER, "piece", priceRs = 45, mrpRs = 52, stock = 70.0, aliases = listOf("Nariyel", "Coconut", "Shriphal")),
        p(75, "सारगवो", "Drumstick (Moringa)", "સરગવો", "सहजन", "cat_green_veg", ProductType.VEGETABLE, "250 g", priceRs = 36, mrpRs = 44, stock = 40.0, aliases = listOf("Sargavo", "Drumstick", "Moringa")),
        p(76, "आंबला", "Indian Gooseberry (Amla)", "આમળા", "आंवला", "cat_other_produce", ProductType.SEASONAL, "500 g", priceRs = 48, mrpRs = 56, stock = 35.0, aliases = listOf("Amla", "Amla", "Gooseberry")),
        p(77, "सींगोडा", "Water Chestnut (Singhada)", "શિંગોડા", "सिंघाड़ा", "cat_other_produce", ProductType.SEASONAL, "500 g", priceRs = 54, mrpRs = 64, stock = 28.0, aliases = listOf("Singoda", "Singhada")),
        p(78, "बोर", "Indian Jujube (Ber)", "બોર", "बेर", "cat_seasonal_fruits", ProductType.SEASONAL, "500 g", priceRs = 45, mrpRs = 55, stock = 35.0, aliases = listOf("Bor", "Ber")),
        p(79, "तरबुच", "Watermelon", "તરબૂચ", "तरबूज", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", priceRs = 32, mrpRs = 40, stock = 90.0, featured = true, aliases = listOf("Tarbuch", "Watermelon")),
        p(80, "पाईनेपल", "Pineapple", "અનાનસ", "अनानास", "cat_fruits", ProductType.FRUIT, "piece", priceRs = 75, mrpRs = 90, stock = 36.0, aliases = listOf("Pineapple", "Ananas")),
        p(81, "वटाणा पेकेट", "Green Peas Packet", "વટાણા પેકેટ", "हरी मटर पैकेट", "cat_packaged", ProductType.PACKAGED, "packet", priceRs = 72, mrpRs = 85, stock = 45.0, aliases = listOf("Vatana Packet", "Frozen Peas")),
        p(82, "लीली द्राक्ष", "Green Grapes", "લીલી દ्राक्ष", "हरे अंगूर", "cat_seasonal_fruits", ProductType.SEASONAL, "500 g", priceRs = 62, mrpRs = 74, stock = 46.0, aliases = listOf("Lili Draksh", "Green Grapes")),
        p(83, "काली द्राक्ष", "Black Grapes", "કાળી દ્રાક્ષ", "काले अंगूर", "cat_seasonal_fruits", ProductType.SEASONAL, "500 g", priceRs = 78, mrpRs = 92, stock = 40.0, aliases = listOf("Kali Draksh", "Black Grapes")),
        p(84, "काचा टामेटा", "Raw / Green Tomato", "કાચા ટમેટા", "कच्चा हरा टमाटर", "cat_green_veg", ProductType.VEGETABLE, "500 g", priceRs = 28, mrpRs = 34, stock = 36.0, aliases = listOf("Kacha Tameta", "Green Tomato")),
        p(85, "कंकोडा", "Spiny Gourd (Kantola)", "કંકોડા", "कंटोला", "cat_gourds", ProductType.SEASONAL, "250 g", priceRs = 65, mrpRs = 78, stock = 25.0, aliases = listOf("Kankoda", "Kantola", "Spiny Gourd")),
        p(86, "स्ट्रोबरी", "Strawberry", "સ્ટ્રોબેરી", "स्ट्रॉबेरी", "cat_exotic_fruits", ProductType.EXOTIC, "packet", priceRs = 95, mrpRs = 115, stock = 30.0, featured = true, aliases = listOf("Strawberry")),
        p(87, "टेटी", "Muskmelon / Cantaloupe", "શક્કરટેટી", "खरबूजा", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", priceRs = 54, mrpRs = 65, stock = 55.0, aliases = listOf("Teti", "Sakkar Teti", "Muskmelon")),
        p(88, "काची केरी", "Raw Mango", "કાચી કેરી", "कच्चा आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", priceRs = 88, mrpRs = 105, stock = 45.0, aliases = listOf("Kachi Keri", "Raw Mango")),
        p(89, "काची तोता केरी", "Raw Totapuri Mango", "કાચી તોતાપુરી કેરી", "कच्चा तोतापुरी आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", priceRs = 92, mrpRs = 110, stock = 40.0, aliases = listOf("Kachi Tota Keri", "Raw Totapuri")),
        p(90, "पाकी तोता केरी", "Ripe Totapuri Mango", "પાકી તોતાપુરી કેરી", "पका तोतापुरी आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", priceRs = 105, mrpRs = 125, stock = 40.0, aliases = listOf("Paki Tota Keri", "Ripe Totapuri")),

        p(91, "बदाम केरी", "Badam Mango", "બદામ કેરી", "बादाम आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", priceRs = 140, mrpRs = 165, stock = 38.0, aliases = listOf("Badam Keri", "Badami Mango")),
        p(92, "केसर केरी", "Kesar Mango", "કેસર કેરી", "केसर आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", priceRs = 175, mrpRs = 205, stock = 50.0, featured = true, aliases = listOf("Kesar Keri", "Gir Kesar")),
        p(93, "हाफुस केरी", "Alphonso Mango (Hapus)", "હાફૂસ કેરી", "हाफूस आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", priceRs = 240, mrpRs = 280, stock = 32.0, featured = true, aliases = listOf("Hapus", "Alphonso")),
        p(94, "सुंदरी केरी", "Sundari Mango", "સુંદરી કેરી", "सुंदरी आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", priceRs = 145, mrpRs = 170, stock = 30.0, aliases = listOf("Sundari Keri")),
        p(95, "रासबरी", "Raspberry", "રાસબરી", "रसभरी / रास्पबेरी", "cat_exotic_fruits", ProductType.EXOTIC, "packet", priceRs = 140, mrpRs = 165, stock = 22.0, aliases = listOf("Raspberry", "Rasbhari")),
        p(96, "लगडा केरी", "Langda Mango", "લંગડા કેરી", "लंगड़ा आम", "cat_seasonal_fruits", ProductType.SEASONAL, "kg", priceRs = 135, mrpRs = 160, stock = 36.0, aliases = listOf("Langda Keri", "Langdo")),
        p(97, "खीरा काकडी", "Kheera Cucumber", "ખીરા કાકડી", "खीरा ककड़ी", "cat_green_veg", ProductType.VEGETABLE, "500 g", priceRs = 30, mrpRs = 36, stock = 55.0, aliases = listOf("Kheera Kakdi", "Kheera")),
        p(98, "काचु पपैयु", "Raw Papaya", "કાચું પપૈયું", "कच्चा पपीता", "cat_green_veg", ProductType.VEGETABLE, "kg", priceRs = 46, mrpRs = 55, stock = 34.0, aliases = listOf("Kachu Papaiyu", "Raw Papaya")),
        p(99, "सुआ भाजी", "Dill Leaves (Suva Bhaji)", "સુવા ભાજી", "सोया साग", "cat_leafy_veg", ProductType.LEAFY, "bunch", priceRs = 20, mrpRs = 24, stock = 42.0, aliases = listOf("Suva Bhaji", "Dill Leaves")),
        p(100, "कीवी", "Kiwi", "કીવી", "कीवी", "cat_exotic_fruits", ProductType.EXOTIC, "packet", priceRs = 110, mrpRs = 130, stock = 34.0, featured = true, aliases = listOf("Kiwi")),
        p(101, "अडवी", "Colocasia Root (Arbi)", "અળવી", "अरबी", "cat_root_veg", ProductType.ROOT, "500 g", priceRs = 38, mrpRs = 45, stock = 40.0, aliases = listOf("Advi", "Arbi", "Colocasia")),
        p(102, "लाला जाडा मरचा", "Red Thick Chilli", "લાલ જાડા મરચા", "लाल मोटी मिर्च", "cat_herbs_spices", ProductType.VEGETABLE, "250 g", priceRs = 36, mrpRs = 42, stock = 30.0, aliases = listOf("Lal Jada Marcha", "Red Chilli")),
        p(103, "सुरती मरचा", "Surti Chilli", "સુરતી મરચા", "सुरती मिर्च", "cat_herbs_spices", ProductType.VEGETABLE, "250 g", priceRs = 28, mrpRs = 34, stock = 36.0, aliases = listOf("Surti Marcha", "Surti Chilli")),
        p(104, "काळी मोगरी", "Black Mogri", "કાળી મોગરી", "काली मोगरी", "cat_green_veg", ProductType.SEASONAL, "250 g", priceRs = 36, mrpRs = 44, stock = 24.0, aliases = listOf("Kali Mogri", "Black Mogri")),
        p(105, "संतरा", "Orange (Nagpur Santra)", "સંતરા", "संतरा", "cat_fruits", ProductType.FRUIT, "kg", priceRs = 96, mrpRs = 112, stock = 50.0, aliases = listOf("Santra", "Nagpur Orange")),
        p(106, "चेरी टामेटा", "Cherry Tomato", "ચેરી ટમેટા", "चेरी टमाटर", "cat_packaged", ProductType.PACKAGED, "packet", priceRs = 65, mrpRs = 78, stock = 28.0, aliases = listOf("Cherry Tomato")),
        p(107, "ब्रोकली", "Broccoli", "બ્રોકોલી", "ब्रोकली", "cat_green_veg", ProductType.EXOTIC, "piece", priceRs = 68, mrpRs = 80, stock = 30.0, featured = true, aliases = listOf("Broccoli")),
        p(108, "लेटुस", "Lettuce", "લેટ્યુસ", "लेट्यूस", "cat_leafy_veg", ProductType.EXOTIC, "piece", priceRs = 55, mrpRs = 65, stock = 26.0, aliases = listOf("Lettuce", "Iceberg Lettuce")),
        p(109, "जुगनी", "Zucchini", "ઝુચીની / જુગની", "जुकीनी", "cat_green_veg", ProductType.EXOTIC, "500 g", priceRs = 64, mrpRs = 76, stock = 26.0, aliases = listOf("Zucchini", "Jugani"))
    )
}
