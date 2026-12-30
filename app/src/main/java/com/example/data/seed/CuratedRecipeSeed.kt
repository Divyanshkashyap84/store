package com.example.data.seed

import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeRecord
import com.example.data.model.RecipeSourceType
import com.example.data.model.RecipeVerificationStatus

object CuratedRecipeSeed {

    private fun ing(
        id: String,
        en: String,
        gu: String,
        hi: String,
        qty: Double,
        unit: String,
        matchedProdId: String = "",
        candidates: List<String> = emptyList(),
        optional: Boolean = false,
        notes: String = ""
    ) = RecipeIngredient(
        id = id,
        ingredientNameEn = en,
        ingredientNameGu = gu,
        ingredientNameHi = hi,
        baseQuantity = qty,
        unit = unit,
        matchedProductId = matchedProdId,
        candidateProductIds = candidates,
        optional = optional,
        notes = notes
    )

    fun starterRecipes(businessId: String, createdBy: String = "owner_seed"): List<RecipeRecord> = listOf(
        // 1. Pav Bhaji (Base: 4 servings)
        RecipeRecord(
            id = "recipe_pav_bhaji",
            businessId = businessId,
            slug = "pav-bhaji",
            recipeNameEn = "Mumbai Style Pav Bhaji",
            recipeNameGu = "મુંબઈ સ્ટાઈલ પાવ ભાજી",
            recipeNameHi = "मुंबई स्टाइल पाव भाजी",
            aliases = listOf("pav bhaji", "pau bhaji", "પાવ ભાજી", "પાવભાજી", "पाव भाजी"),
            cuisine = "Indian Street Food",
            category = "Family Dinner",
            baseServings = 4,
            prepMinutes = 35,
            ingredients = listOf(
                ing("pb_potato", "Potato", "બટાકા", "आलू", 400.0, "g", matchedProdId = "prod_bv_0001"),
                ing("pb_cauliflower", "Cauliflower", "ફ્લાવર", "फूलगोभी", 250.0, "g", matchedProdId = "prod_bv_0005"),
                ing("pb_peas", "Green Peas", "વટાણા", "हरी मटर", 150.0, "g", matchedProdId = "prod_bv_0017"),
                ing("pb_tomato", "Tomato", "ટમેટા", "टमाटर", 400.0, "g", matchedProdId = "prod_bv_0003"),
                ing("pb_onion", "Onion", "ડુંગળી", "प्याज", 250.0, "g", matchedProdId = "prod_bv_0002"),
                ing("pb_capsicum", "Capsicum", "કેપ્સીકમ", "शिमला मिर्च", 120.0, "g", matchedProdId = "prod_bv_0021"),
                ing("pb_ginger", "Ginger", "આદુ", "अदरक", 25.0, "g", matchedProdId = "prod_bv_0050"),
                ing("pb_garlic", "Dry Garlic", "લસણ", "लहसुन", 30.0, "g", matchedProdId = "prod_bv_0053"),
                ing("pb_chilli", "Desi Chilli", "દેશી મરચા", "हरी मिर्च", 20.0, "g", matchedProdId = "prod_bv_0020"),
                ing("pb_coriander", "Coriander Leaves", "કોથમીર", "हरा धनिया", 1.0, "bunch", matchedProdId = "prod_bv_0030"),
                ing("pb_lemon", "Lemon", "લીંબુ", "नींबू", 100.0, "g", matchedProdId = "prod_bv_0059"),
                ing("pb_beet", "Beetroot (Optional for color)", "બીટ (વૈકલ્પિક)", "चुकंदर (वैकल्पिक)", 80.0, "g", matchedProdId = "prod_bv_0041", optional = true),
                ing("pb_butter", "Butter", "માખણ", "मक्खन", 80.0, "g", notes = "Pantry / Dairy item — not sold by BAJRANG VEGETABLE"),
                ing("pb_pav", "Pav Bread", "પાવ બ્રેડ", "पाव ब्रेड", 12.0, "piece", notes = "Bakery item — not sold by BAJRANG VEGETABLE"),
                ing("pb_masala", "Pav Bhaji Masala & Salt", "પાવ ભાજી મસાલો અને મીઠું", "पाव भाजी मसाला व नमक", 3.0, "tbsp", notes = "Dry spice pantry item")
            ),
            instructionsEn = "Boil potato, cauliflower, peas and optional beetroot until soft, mash smoothly. Saute chopped onion, capsicum, ginger-garlic-chilli paste, and tomato with butter and pav bhaji masala. Mix mashed vegetables, simmer 10 minutes, garnish with coriander and lemon.",
            instructionsGu = "બટાકા, ફ્લાવર અને વટાણા બાફીને મેશ કરો. ડુંગળી, કેપ્સીકમ, આદુ-લસણ-મરચા અને ટમેટા સાંતળી મસાલા સાથે ૧૦ મિનિટ ઉકાળો. કોથમીર અને લીંબુ સાથે પીરસો.",
            instructionsHi = "आलू, गोभी और मटर उबालकर मैश करें। प्याज़, शिमला मिर्च, अदरक-लहसुन और टमाटर भूनकर भाजी पकाएँ और हरा धनिया व नींबू डालकर परोसें।",
            sourceType = RecipeSourceType.OWNER_VERIFIED.wireValue,
            verificationStatus = RecipeVerificationStatus.VERIFIED.wireValue,
            published = true,
            featured = true,
            createdBy = createdBy
        ),

        // 2. Gujarati Undhiyu (Base: 6 servings)
        RecipeRecord(
            id = "recipe_gujarati_undhiyu",
            businessId = businessId,
            slug = "gujarati-undhiyu",
            recipeNameEn = "Traditional Gujarati Undhiyu",
            recipeNameGu = "કાઠિયાવાડી / સુરતી ઊંધિયું",
            recipeNameHi = "पारंपरिक गुजराती उंधियू",
            aliases = listOf("undhiyu", "surti undhiyu", "ઊંધિયું", "सूरती उंधियू"),
            cuisine = "Gujarati Traditional",
            category = "Festive & Seasonal",
            baseServings = 6,
            prepMinutes = 55,
            ingredients = listOf(
                ing("un_papdi", "Surti Papdi", "સુરતી પાપડી", "सुरती पापड़ी", 350.0, "g", matchedProdId = "prod_bv_0037"),
                ing("un_valor", "Valor", "વાલોર", "वालोर", 200.0, "g", matchedProdId = "prod_bv_0018"),
                ing("un_tuver", "Shelled Pigeon Peas (Tuver Dana)", "તુવેર દાણા", "छिली हरी तुअर", 250.0, "g", matchedProdId = "prod_bv_0047"),
                ing("un_brinjal", "Small Brinjal (Ravaiya)", "રવૈયા રીંગણ", "छोटा बैंगन", 250.0, "g", matchedProdId = "prod_bv_0009"),
                ing("un_ratalu", "Purple Yam (Ratalu)", "રતાળુ", "रतालू", 250.0, "g", matchedProdId = "prod_bv_0040"),
                ing("un_shakariya", "Sweet Potato", "શક્કરિયા", "शकरकंद", 250.0, "g", matchedProdId = "prod_bv_0044"),
                ing("un_potato", "Baby Potato", "નાની બટાકી", "बेबी आलू", 250.0, "g", matchedProdId = "prod_bv_0043"),
                ing("un_banana", "Raw Banana", "કાચા કેળા", "कच्चा केला", 200.0, "g", matchedProdId = "prod_bv_0060"),
                ing("un_methi", "Fenugreek Leaves (Methi)", "મેથી", "मेथी", 1.0, "bunch", matchedProdId = "prod_bv_0024"),
                ing("un_garlic", "Green Garlic", "લીલું લસણ", "हरा लहसुन", 150.0, "g", matchedProdId = "prod_bv_0029"),
                ing("un_coriander", "Coriander Leaves", "કોથમીર", "हरा धनिया", 1.0, "bunch", matchedProdId = "prod_bv_0030"),
                ing("un_coconut", "Coconut", "નાળિયેર", "नारियल", 1.0, "piece", matchedProdId = "prod_bv_0074"),
                ing("un_chilli", "Desi Chilli", "દેશી મરચા", "हरी मिर्च", 40.0, "g", matchedProdId = "prod_bv_0020"),
                ing("un_ginger", "Ginger", "આદુ", "अदरक", 35.0, "g", matchedProdId = "prod_bv_0050"),
                ing("un_oil", "Groundnut Oil & Besan", "સીંગતેલ અને ચણાનો લોટ", "मूंगफली तेल व बेसन", 150.0, "ml", notes = "Pantry oil & flour")
            ),
            instructionsEn = "Prepare methi muthiyas and green masala using coconut, coriander, green garlic, ginger and chilli. Stuff small brinjals and baby potatoes, layer with papdi, ratalu, sweet potato and raw banana in a heavy pot, and slow steam until tender.",
            instructionsGu = "મેથીના મુઠિયા બનાવો અને કોથમીર-નાળિયેર-લીલા લસણનો લીલો મસાલો તૈયાર કરો. રવૈયા અને બટાકા ભરી સુરતી પાપડી, રતાળુ, શક્કરિયા અને કાચા કેળા સાથે ધીમા તાપે પકાવો.",
            instructionsHi = "मेथी मुठिया और हरा मसाला तैयार करें। छोटे बैंगन व आलू भरकर पापड़ी, रतालू और शकरकंद के साथ धीमी आंच पर भाप में पकाएँ।",
            sourceType = RecipeSourceType.OWNER_VERIFIED.wireValue,
            verificationStatus = RecipeVerificationStatus.VERIFIED.wireValue,
            published = true,
            featured = true,
            createdBy = createdBy
        ),

        // 3. Gujarati Dal & Bhat + Tadka (Base: 4 servings)
        RecipeRecord(
            id = "recipe_gujarati_dal_bhat",
            businessId = businessId,
            slug = "gujarati-dal-bhat",
            recipeNameEn = "Gujarati Khatti-Meethi Dal & Tadka",
            recipeNameGu = "ગુજરાતી ખાટી-મીઠી દાળ",
            recipeNameHi = "गुजराती खट्टी-मीठी दाल",
            aliases = listOf("gujarati dal", "dal bhat", "દાળ ભાત", "ગુજરાતી દાળ", "गुजराती दाल"),
            cuisine = "Gujarati Everyday",
            category = "Daily Meals",
            baseServings = 4,
            prepMinutes = 25,
            ingredients = listOf(
                ing("gd_tomato", "Tomato", "ટમેટા", "टमाटर", 200.0, "g", matchedProdId = "prod_bv_0003"),
                ing("gd_curry", "Curry Leaves", "મીઠો લીમડો", "कड़ी पत्ता", 1.0, "bunch", matchedProdId = "prod_bv_0057"),
                ing("gd_coriander", "Coriander Leaves", "કોથમીર", "हरा धनिया", 1.0, "bunch", matchedProdId = "prod_bv_0030"),
                ing("gd_ginger", "Ginger", "આદુ", "अदरक", 20.0, "g", matchedProdId = "prod_bv_0050"),
                ing("gd_chilli", "Desi Chilli", "દેશી મરચા", "हरी मिर्च", 20.0, "g", matchedProdId = "prod_bv_0020"),
                ing("gd_lemon", "Lemon", "લીંબુ", "नींबू", 50.0, "g", matchedProdId = "prod_bv_0059"),
                ing("gd_drumstick", "Drumstick (Optional)", "સરગવો (વૈકલ્પિક)", "सहजन (वैकल्पिक)", 150.0, "g", matchedProdId = "prod_bv_0075", optional = true),
                ing("gd_tuver", "Dry Toor Dal & Rice", "તુવેર દાળ અને ચોખા", "तुअर दाल व चावल", 300.0, "g", notes = "Dry grain pantry staple")
            ),
            instructionsEn = "Pressure cook toor dal, blend smooth, simmer with chopped tomato, ginger, chilli and optional drumsticks. Temper with ghee, mustard seeds, curry leaves, garnish with coriander and lemon.",
            instructionsGu = "તુવેર દાળ બાફી ટમેટા, આદુ, મરચા અને મીઠા લીમડાના વઘાર સાથે ઉકાળો. કોથમીર અને લીંબુથી ગાર્નિશ કરો.",
            instructionsHi = "तुअर दाल उबालकर टमाटर, अदरक, हरी मिर्च और कड़ी पत्ते के तड़के के साथ उबालें।",
            sourceType = RecipeSourceType.OWNER_VERIFIED.wireValue,
            verificationStatus = RecipeVerificationStatus.VERIFIED.wireValue,
            published = true,
            featured = true,
            createdBy = createdBy
        ),

        // 4. Aloo Matar Sabzi (Base: 4 servings)
        RecipeRecord(
            id = "recipe_aloo_matar",
            businessId = businessId,
            slug = "aloo-matar-sabzi",
            recipeNameEn = "Home-Style Aloo Matar Sabzi",
            recipeNameGu = "બટાકા વટાણાનું શાક",
            recipeNameHi = "आलू मटर की सब्ज़ी",
            aliases = listOf("aloo matar", "bataka vatana", "બટાકા વટાણા", "आलू मटर"),
            cuisine = "Gujarati & North Indian",
            category = "Daily Sabzi",
            baseServings = 4,
            prepMinutes = 25,
            ingredients = listOf(
                ing(
                    "am_potato",
                    "Potato (Select Variety)",
                    "બટાકા (જાત પસંદ કરો)",
                    "आलू (किस्म चुनें)",
                    350.0,
                    "g",
                    matchedProdId = "",
                    candidates = listOf("prod_bv_0001", "prod_bv_0043")
                ),
                ing("am_peas", "Green Peas", "વટાણા", "हरी मटर", 250.0, "g", matchedProdId = "prod_bv_0017"),
                ing("am_onion", "Onion", "ડુંગળી", "प्याज", 200.0, "g", matchedProdId = "prod_bv_0002"),
                ing("am_tomato", "Tomato", "ટમેટા", "टमाटर", 250.0, "g", matchedProdId = "prod_bv_0003"),
                ing("am_ginger", "Ginger", "આદુ", "अदरक", 20.0, "g", matchedProdId = "prod_bv_0050"),
                ing("am_garlic", "Dry Garlic", "લસણ", "लहसुन", 20.0, "g", matchedProdId = "prod_bv_0053", optional = true),
                ing("am_chilli", "Desi Chilli", "દેશી મરચા", "हरी मिर्च", 15.0, "g", matchedProdId = "prod_bv_0020"),
                ing("am_coriander", "Coriander Leaves", "કોથમીર", "हरा धनिया", 1.0, "bunch", matchedProdId = "prod_bv_0030")
            ),
            instructionsEn = "Saute chopped onion, ginger, garlic and green chilli, add pureed tomato and spices, simmer diced potatoes and fresh green peas until cooked through. Garnish with fresh coriander.",
            instructionsGu = "ડુંગળી અને ટમેટાનો વઘાર કરી બટાકા અને લીલા વટાણા મસાલા સાથે પકાવો. તાજી કોથમીર ભભરાવો.",
            instructionsHi = "प्याज़ व टमाटर भूनकर आलू और मटर को मसालों के साथ पकाएँ और हरा धनिया डालें।",
            sourceType = RecipeSourceType.OWNER_VERIFIED.wireValue,
            verificationStatus = RecipeVerificationStatus.VERIFIED.wireValue,
            published = true,
            featured = true,
            createdBy = createdBy
        ),

        // 5. Fresh Kachumber Salad (Base: 4 servings)
        RecipeRecord(
            id = "recipe_kachumber_salad",
            businessId = businessId,
            slug = "kachumber-salad",
            recipeNameEn = "Fresh Gujarati Kachumber Salad",
            recipeNameGu = "તાજું કચુંબર સલાડ",
            recipeNameHi = "ताज़ा कचूमर सलाद",
            aliases = listOf("kachumber", "salad", "કચુંબર", "સલાડ", "कचूमर"),
            cuisine = "Gujarati Side",
            category = "Salads & Sides",
            baseServings = 4,
            prepMinutes = 10,
            ingredients = listOf(
                ing("ks_cucumber", "Cucumber", "કાકડી", "खीरा", 250.0, "g", matchedProdId = "prod_bv_0010"),
                ing("ks_tomato", "Tomato", "ટમેટા", "टमाटर", 200.0, "g", matchedProdId = "prod_bv_0003"),
                ing("ks_onion", "Onion", "ડુંગળી", "प्याज", 150.0, "g", matchedProdId = "prod_bv_0002"),
                ing("ks_carrot", "Carrot", "ગાજર", "गाजर", 120.0, "g", matchedProdId = "prod_bv_0042", optional = true),
                ing("ks_coriander", "Coriander Leaves", "કોથમીર", "हरा धनिया", 1.0, "bunch", matchedProdId = "prod_bv_0030"),
                ing("ks_lemon", "Lemon", "લીંબુ", "नींबू", 50.0, "g", matchedProdId = "prod_bv_0059")
            ),
            instructionsEn = "Finely dice cucumber, tomato, red onion and optional carrot. Toss immediately before serving with fresh lemon juice, coriander and a pinch of roasted cumin & salt.",
            instructionsGu = "કાકડી, ટમેટા અને ડુંગળી ઝીણા સમારી લીંબુનો રસ, કોથમીર અને મીઠું ભેળવો.",
            instructionsHi = "खीरा, टमाटर और प्याज़ बारीक काटकर नींबू व हरा धनिया मिलाएँ।",
            sourceType = RecipeSourceType.OWNER_VERIFIED.wireValue,
            verificationStatus = RecipeVerificationStatus.VERIFIED.wireValue,
            published = true,
            featured = false,
            createdBy = createdBy
        ),

        // 6. Bhindi Masala / Bharela Bhinda (Base: 4 servings)
        RecipeRecord(
            id = "recipe_bhindi_masala",
            businessId = businessId,
            slug = "bhindi-masala",
            recipeNameEn = "Gujarati Bharela Bhinda / Okra Fry",
            recipeNameGu = "ભરેલા ભીંડા / ભીંડાનું શાક",
            recipeNameHi = "मसाला भिंडी",
            aliases = listOf("bhinda", "bhindi", "okra", "ભીંડા", "भिंडी"),
            cuisine = "Gujarati Everyday",
            category = "Daily Sabzi",
            baseServings = 4,
            prepMinutes = 20,
            ingredients = listOf(
                ing("bh_okra", "Ladyfinger / Okra", "ભીંડા", "भिंडी", 500.0, "g", matchedProdId = "prod_bv_0012"),
                ing("bh_onion", "Onion", "ડુંગળી", "प्याज", 150.0, "g", matchedProdId = "prod_bv_0002", optional = true),
                ing("bh_garlic", "Dry Garlic", "લસણ", "लहसुन", 25.0, "g", matchedProdId = "prod_bv_0053"),
                ing("bh_chilli", "Desi Chilli", "દેશી મરચા", "हरी मिर्च", 20.0, "g", matchedProdId = "prod_bv_0020"),
                ing("bh_coriander", "Coriander Leaves", "કોથમીર", "हरा धनिया", 1.0, "bunch", matchedProdId = "prod_bv_0030"),
                ing("bh_lemon", "Lemon", "લીંબુ", "नींबू", 50.0, "g", matchedProdId = "prod_bv_0059")
            ),
            instructionsEn = "Wash and pat dry okra completely, slit lengthwise, stuff with spiced crushed peanut-garlic-coriander mix or cook crispy with sliced onions and lemon juice.",
            instructionsGu = "ભીંડા ધોઈને કોરા કરી કાપા પાડો, લસણ-કોથમીર મસાલો ભરી ધીમા તાપે પકાવો.",
            instructionsHi = "भिंडी धोकर सुखाएँ और लहसुन-मसाला भरकर या प्याज़ के साथ कुरकुरी पकाएँ।",
            sourceType = RecipeSourceType.OWNER_VERIFIED.wireValue,
            verificationStatus = RecipeVerificationStatus.VERIFIED.wireValue,
            published = true,
            featured = false,
            createdBy = createdBy
        ),

        // 7. Green Coriander-Mint Chutney (Base: 4 servings)
        RecipeRecord(
            id = "recipe_green_chutney",
            businessId = businessId,
            slug = "green-chutney",
            recipeNameEn = "Fresh Kothmir-Fudina Green Chutney",
            recipeNameGu = "કોથમીર-ફુદીનાની લીલી ચટણી",
            recipeNameHi = "धनिया-पुदीना हरी चटनी",
            aliases = listOf("chutney", "green chutney", "લીલી ચટણી", "ચટણી", "हरी चटनी"),
            cuisine = "Indian Condiment",
            category = "Chutneys & Dips",
            baseServings = 4,
            prepMinutes = 10,
            ingredients = listOf(
                ing("gc_coriander", "Coriander Leaves", "કોથમીર", "हरा धनिया", 2.0, "bunch", matchedProdId = "prod_bv_0030"),
                ing("gc_mint", "Mint Leaves", "ફુદીનો", "पुदीना", 1.0, "bunch", matchedProdId = "prod_bv_0031"),
                ing("gc_chilli", "Desi Chilli", "દેશી મરચા", "हरी मिर्च", 30.0, "g", matchedProdId = "prod_bv_0020"),
                ing("gc_ginger", "Ginger", "આદુ", "अदरक", 20.0, "g", matchedProdId = "prod_bv_0050"),
                ing("gc_lemon", "Lemon", "લીંબુ", "नींबू", 60.0, "g", matchedProdId = "prod_bv_0059")
            ),
            instructionsEn = "Blend washed coriander, mint leaves, green chilli, ginger, lemon juice and chilled water until bright green and smooth.",
            instructionsGu = "કોથમીર, ફુદીનો, લીલા મરચા, આદુ અને લીંબુનો રસ ઠંડા પાણી સાથે પીસી લો.",
            instructionsHi = "धनिया, पुदीना, हरी मिर्च, अदरक और नींबू को ठंडे पानी के साथ पीस लें।",
            sourceType = RecipeSourceType.OWNER_VERIFIED.wireValue,
            verificationStatus = RecipeVerificationStatus.VERIFIED.wireValue,
            published = true,
            featured = false,
            createdBy = createdBy
        ),

        // 8. Fresh Fruit Chaat (Base: 4 servings)
        RecipeRecord(
            id = "recipe_fruit_chaat",
            businessId = businessId,
            slug = "fresh-fruit-chaat",
            recipeNameEn = "Fresh Seasonal Fruit Chaat Bowl",
            recipeNameGu = "તાજા ફળોની ચાટ",
            recipeNameHi = "ताज़ा फ्रूट चाट",
            aliases = listOf("fruit chaat", "fruit salad", "ફ્રૂટ ચાટ", "ફળ સલાડ", "फ्रूट चाट"),
            cuisine = "Healthy Bowl",
            category = "Fruits & Snacks",
            baseServings = 4,
            prepMinutes = 12,
            ingredients = listOf(
                ing(
                    "fc_apple",
                    "Apple (Select Grade)",
                    "સફરજન (ગ્રેડ પસંદ કરો)",
                    "सेब (ग्रेड चुनें)",
                    300.0,
                    "g",
                    matchedProdId = "",
                    candidates = listOf("prod_bv_0061", "prod_bv_0062", "prod_bv_0063")
                ),
                ing("fc_banana", "Banana", "કેળા", "केला", 4.0, "piece", matchedProdId = "prod_bv_0066"),
                ing("fc_pomegranate", "Pomegranate", "દાડમ", "अनार", 250.0, "g", matchedProdId = "prod_bv_0065"),
                ing("fc_papaya", "Papaya", "પપૈયું", "पपीता", 300.0, "g", matchedProdId = "prod_bv_0067"),
                ing("fc_lemon", "Lemon", "લીંબુ", "नींबू", 50.0, "g", matchedProdId = "prod_bv_0059"),
                ing("fc_mint", "Mint Garnish", "ફુદીનો (વૈકલ્પિક)", "पुदीना", 1.0, "bunch", matchedProdId = "prod_bv_0031", optional = true)
            ),
            instructionsEn = "Cube chilled apples, papaya, banana and pomegranate arils. Toss gently with fresh lemon juice and chaat masala right before serving.",
            instructionsGu = "સફરજન, પપૈયું, કેળા અને દાડમના દાણા પર લીંબુનો રસ અને ચાટ મસાલો ભભરાવી ઠંડું પીરસો.",
            instructionsHi = "कटे सेब, पपीता, केला और अनार में नींबू का रस व चाट मसाला मिलाकर परोसें।",
            sourceType = RecipeSourceType.OWNER_VERIFIED.wireValue,
            verificationStatus = RecipeVerificationStatus.VERIFIED.wireValue,
            published = true,
            featured = false,
            createdBy = createdBy
        )
    )
}
