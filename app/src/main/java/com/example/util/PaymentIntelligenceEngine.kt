package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.example.R
import com.example.data.model.AmountMatchOutcome
import com.example.data.model.ConfirmedTransactionLock
import com.example.data.model.EvidenceIntegrityResult
import com.example.data.model.FreshnessBucket
import com.example.data.model.MatchDimensionOutcome
import com.example.data.model.MerchantPaymentSettings
import com.example.data.model.MerchantQrVersion
import com.example.data.model.PaymentExtraction
import com.example.data.model.PaymentIntent
import com.example.data.model.PaymentLifecycleState
import com.example.data.model.PaymentReferenceRegistryEntry
import com.example.data.model.PaymentSubmission
import com.example.data.model.ReferenceHistoryCategory
import com.example.data.model.RiskLevel
import com.example.data.model.StatementReconciliationRow
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object OfficialMerchantQrSeed {
    const val ASSET_FILENAME = "WhatsApp_Image_2026-12-25_at_22.30.46_385ac646.jpeg"
    const val EXPECTED_SHA256 = "385ac646ce314f51d4609e7108af4687cc1e3e4797fcc7dae1c16fe8b114883a"
    const val VERIFIED_MERCHANT_NAME = "Divyansh Kashyap"
    const val VERIFIED_MERCHANT_VPA = "divyanshkashyap852-1@oksbi"
    const val CANONICAL_UPI_PAYLOAD = "upi://pay?pa=divyanshkashyap852-1@oksbi&pn=Divyansh%20Kashyap&cu=INR"

    fun loadBundledOfficialQrBytes(context: Context): ByteArray? = try {
        context.resources.openRawResource(R.raw.official_merchant_qr).use { it.readBytes() }
    } catch (_: Exception) {
        null
    }
}

data class DecodedQrResult(
    val success: Boolean,
    val rawPayload: String = "",
    val payeeVpa: String = "",
    val payeeName: String = "",
    val currency: String = "INR",
    val embeddedAmountPaise: Long = 0L,
    val hasFixedAmount: Boolean = false,
    val isValidUpiFormat: Boolean = false,
    val readability: String = "UNREADABLE",
    val validationNotes: List<String> = emptyList()
)

data class ExifMetadataInfo(
    val timestampIso: String = "",
    val timestampMs: Long? = null,
    val software: String = "",
    val deviceModel: String = "",
    val hasExif: Boolean = false
)

data class FreshnessAnalysis(
    val bucket: FreshnessBucket,
    val timeDifferenceSeconds: Long,
    val reportedIstText: String,
    val serverIstText: String,
    val orderIstText: String,
    val clockInconsistency: Boolean,
    val recommendedAction: String,
    val summary: String
)

data class DeterministicScreeningReport(
    val amountOutcome: AmountMatchOutcome,
    val merchantMatchOutcome: MatchDimensionOutcome,
    val payerMatchOutcome: MatchDimensionOutcome,
    val referenceHistoryCategory: ReferenceHistoryCategory,
    val normalizedReference: String,
    val matchedSubmissionIds: List<String>,
    val exactImageDuplicateIds: List<String>,
    val similarImageMatches: List<Pair<String, Double>>,
    val integrityResult: EvidenceIntegrityResult,
    val freshnessAnalysis: FreshnessAnalysis,
    val riskLevel: RiskLevel,
    val reasonCodes: List<String>,
    val signals: List<String>,
    val pendingChecks: List<String>,
    val recommendedStatus: PaymentLifecycleState,
    val checksMap: Map<String, Any?>
)

object EvidenceCryptoAndHash {
    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun computePerceptualDHash(bitmap: Bitmap): String {
        val scaled = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        val gray = IntArray(9 * 8)
        var idx = 0
        for (y in 0 until 8) {
            for (x in 0 until 9) {
                val p = scaled.getPixel(x, y)
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                gray[idx++] = (r * 30 + g * 59 + b * 11) / 100
            }
        }
        var hashBits = 0L
        var bitIndex = 0
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val left = gray[y * 9 + x]
                val right = gray[y * 9 + x + 1]
                if (left > right) {
                    hashBits = hashBits or (1L shl bitIndex)
                }
                bitIndex++
            }
        }
        return "%016x".format(hashBits)
    }

    fun hammingDistance(hex1: String, hex2: String): Int {
        if (hex1.length != 16 || hex2.length != 16) return 64
        val a = hex1.toULongOrNull(16) ?: return 64
        val b = hex2.toULongOrNull(16) ?: return 64
        return (a xor b).countOneBits()
    }

    fun perceptualSimilarityScore(hex1: String, hex2: String): Double {
        val dist = hammingDistance(hex1, hex2)
        return ((64 - dist).toDouble() / 64.0).coerceIn(0.0, 1.0)
    }

    fun extractExifMetadata(bytes: ByteArray): ExifMetadataInfo {
        return try {
            val exif = ExifInterface(ByteArrayInputStream(bytes))
            val dtRaw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                ?: ""
            val software = exif.getAttribute(ExifInterface.TAG_SOFTWARE).orEmpty().trim()
            val make = exif.getAttribute(ExifInterface.TAG_MAKE).orEmpty().trim()
            val model = exif.getAttribute(ExifInterface.TAG_MODEL).orEmpty().trim()
            val device = listOf(make, model).filter { it.isNotBlank() }.joinToString(" ")
            val parsedMs = if (dtRaw.isNotBlank()) parseExifDateMs(dtRaw) else null
            ExifMetadataInfo(
                timestampIso = dtRaw,
                timestampMs = parsedMs,
                software = software,
                deviceModel = device,
                hasExif = dtRaw.isNotBlank() || software.isNotBlank() || device.isNotBlank()
            )
        } catch (_: Exception) {
            ExifMetadataInfo()
        }
    }

    private fun parseExifDateMs(raw: String): Long? {
        return try {
            val fmt = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kolkata")
            }
            fmt.parse(raw.trim())?.time
        } catch (_: Exception) {
            null
        }
    }
}

object QrPayloadDecoder {
    private val vpaRegex = Regex("^[a-zA-Z0-9._\\-]{2,64}@[a-zA-Z0-9]{2,32}$")

    fun decodeFromBitmap(bitmap: Bitmap): DecodedQrResult {
        val candidateBitmaps = buildList {
            add(bitmap)
            // Center-crop slightly padded around QR square for dense posters with surrounding text
            val minSide = minOf(bitmap.width, bitmap.height)
            if (bitmap.width != bitmap.height && minSide >= 200) {
                val top = ((bitmap.height - minSide) * 0.45f).toInt().coerceAtLeast(0)
                val cropH = minSide.coerceAtMost(bitmap.height - top)
                val cropW = minSide.coerceAtMost(bitmap.width)
                add(Bitmap.createBitmap(bitmap, 0, top, cropW, cropH))
            }
        }
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.CHARACTER_SET to "UTF-8"
        )
        val reader = MultiFormatReader()
        for (bmp in candidateBitmaps) {
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            val source: LuminanceSource = RGBLuminanceSource(w, h, pixels)
            val binary = BinaryBitmap(HybridBinarizer(source))
            try {
                val rawText = reader.decode(binary, hints).text.orEmpty().trim()
                if (rawText.isNotEmpty()) {
                    return parseUpiUri(rawText)
                }
            } catch (_: Exception) {
                // try next candidate crop
            } finally {
                reader.reset()
            }
        }
        return DecodedQrResult(
            success = false,
            readability = "UNREADABLE",
            validationNotes = listOf("QR code could not be decoded from the uploaded image.")
        )
    }

    fun parseUpiUri(rawPayload: String): DecodedQrResult {
        val trimmed = rawPayload.trim()
        if (!trimmed.startsWith("upi://pay", ignoreCase = true)) {
            return DecodedQrResult(
                success = true,
                rawPayload = trimmed,
                isValidUpiFormat = false,
                readability = "READABLE",
                validationNotes = listOf("Decoded QR payload is not a standard upi://pay payment URI.")
            )
        }
        val uri = Uri.parse(trimmed)
        val pa = uri.getQueryParameter("pa").orEmpty().trim()
        val pn = uri.getQueryParameter("pn").orEmpty().trim()
        val cu = uri.getQueryParameter("cu").orEmpty().ifBlank { "INR" }.uppercase(Locale.ROOT)
        val amRaw = uri.getQueryParameter("am").orEmpty().trim()
        val embeddedPaise = if (amRaw.isNotEmpty()) CurrencyMath.parseRupeesToPaise(amRaw) ?: 0L else 0L
        val notes = mutableListOf<String>()
        if (!vpaRegex.matches(pa)) {
            notes += "Merchant UPI ID (pa) missing or malformed."
        }
        if (pn.isBlank()) {
            notes += "Merchant display name (pn) is not encoded in the QR payload."
        }
        if (embeddedPaise > 0L) {
            notes += "Fixed amount embedded in static QR (${CurrencyMath.formatPaiseToInr(embeddedPaise)})."
        }
        return DecodedQrResult(
            success = true,
            rawPayload = trimmed,
            payeeVpa = pa,
            payeeName = pn,
            currency = cu,
            embeddedAmountPaise = embeddedPaise,
            hasFixedAmount = embeddedPaise > 0L,
            isValidUpiFormat = vpaRegex.matches(pa),
            readability = "READABLE",
            validationNotes = notes
        )
    }

    fun buildVerificationSummaryAgainstMerchant(
        decoded: DecodedQrResult,
        expectedVpa: String = OfficialMerchantQrSeed.VERIFIED_MERCHANT_VPA,
        expectedMerchantName: String = OfficialMerchantQrSeed.VERIFIED_MERCHANT_NAME
    ): Pair<Boolean, String> {
        if (!decoded.success || !decoded.isValidUpiFormat) {
            return false to "QR payload unreadable or invalid UPI format."
        }
        val vpaOk = decoded.payeeVpa.equals(expectedVpa.trim(), ignoreCase = true)
        val nameOk = expectedMerchantName.isBlank() ||
            decoded.payeeName.equals(expectedMerchantName.trim(), ignoreCase = true) ||
            decoded.payeeName.contains(expectedMerchantName.trim(), ignoreCase = true)
        return when {
            !vpaOk -> false to "Beneficiary UPI ID mismatch: decoded '${decoded.payeeVpa}' vs expected '$expectedVpa'."
            !nameOk -> false to "Beneficiary name mismatch: decoded '${decoded.payeeName}' vs expected '$expectedMerchantName'."
            else -> true to "Decoded UPI ID & merchant name match BAJRANG VEGETABLE configuration."
        }
    }
}

object UpiReferenceNormalizer {
    private val prefixNoise = Regex("^(UTR|RRN|UPI|TXN|REF|TID|ID)[:/\\s\\-]+", RegexOption.IGNORE_CASE)

    fun normalize(raw: String?): String {
        val cleaned = raw.orEmpty().trim()
        if (cleaned.isBlank() || cleaned.equals("UNKNOWN", ignoreCase = true) || cleaned.equals("N/A", ignoreCase = true)) {
            return "UNKNOWN"
        }
        var work = cleaned.uppercase(Locale.ROOT)
        repeat(3) {
            work = prefixNoise.replaceFirst(work, "")
        }
        val alnum = work.filter { it.isLetterOrDigit() }
        return if (alnum.length < 6) "UNKNOWN" else alnum
    }

    fun sanitizeFirestoreDocId(normalizedRef: String): String {
        val safe = normalizedRef.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(96)
        return if (safe.isBlank()) "UNKNOWN" else "REF_$safe"
    }
}

object IstTimeFormatter {
    private val istTz: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    fun formatIst(epochMs: Long?): String {
        if (epochMs == null || epochMs <= 0L) return "Not available"
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a 'IST'", Locale.ENGLISH).apply {
            timeZone = istTz
        }
        return fmt.format(Date(epochMs))
    }
}

object FreshnessScreeningEngine {
    fun evaluate(
        orderCreatedAtMs: Long?,
        attemptCreatedAtMs: Long?,
        reportedPaymentAtMs: Long?,
        screenshotDisplayedAtMs: Long?,
        serverReceivedAtMs: Long,
        settings: MerchantPaymentSettings
    ): FreshnessAnalysis {
        val effectiveReportedMs = screenshotDisplayedAtMs ?: reportedPaymentAtMs
        val orderIst = IstTimeFormatter.formatIst(orderCreatedAtMs)
        val serverIst = IstTimeFormatter.formatIst(serverReceivedAtMs)
        val reportedIst = IstTimeFormatter.formatIst(effectiveReportedMs)

        if (effectiveReportedMs == null || effectiveReportedMs <= 0L) {
            return FreshnessAnalysis(
                bucket = FreshnessBucket.MISSING_TIMESTAMP,
                timeDifferenceSeconds = -1L,
                reportedIstText = "Missing",
                serverIstText = serverIst,
                orderIstText = orderIst,
                clockInconsistency = false,
                recommendedAction = "Verify exact payment time in merchant UPI app or bank statement.",
                summary = "No readable payment timestamp found in submission or screenshot."
            )
        }

        val toleranceMs = settings.timestampToleranceSeconds * 1000L
        if (reportedPaymentAtMs != null && screenshotDisplayedAtMs != null &&
            abs(reportedPaymentAtMs - screenshotDisplayedAtMs) > toleranceMs
        ) {
            return FreshnessAnalysis(
                bucket = FreshnessBucket.CONFLICTING_TIMESTAMP,
                timeDifferenceSeconds = (serverReceivedAtMs - effectiveReportedMs) / 1000L,
                reportedIstText = reportedIst,
                serverIstText = serverIst,
                orderIstText = orderIst,
                clockInconsistency = true,
                recommendedAction = "Investigate mismatch between customer-entered time and screenshot time.",
                summary = "Customer-reported time differs from OCR screenshot time beyond ${settings.timestampToleranceSeconds}s tolerance."
            )
        }

        if (effectiveReportedMs - serverReceivedAtMs > toleranceMs) {
            return FreshnessAnalysis(
                bucket = FreshnessBucket.FUTURE_DATED,
                timeDifferenceSeconds = (effectiveReportedMs - serverReceivedAtMs) / 1000L,
                reportedIstText = reportedIst,
                serverIstText = serverIst,
                orderIstText = orderIst,
                clockInconsistency = true,
                recommendedAction = "Flag future-dated timestamp; confirm device clock or tampering.",
                summary = "Reported time is ahead of trusted server UTC time."
            )
        }

        if (orderCreatedAtMs != null && orderCreatedAtMs > 0L && effectiveReportedMs < (orderCreatedAtMs - 60_000L)) {
            return FreshnessAnalysis(
                bucket = FreshnessBucket.BEFORE_ORDER,
                timeDifferenceSeconds = (orderCreatedAtMs - effectiveReportedMs) / 1000L,
                reportedIstText = reportedIst,
                serverIstText = serverIst,
                orderIstText = orderIst,
                clockInconsistency = true,
                recommendedAction = "Verify if customer reused an older payment from before order creation.",
                summary = "Reported payment timestamp precedes order creation time."
            )
        }

        val ageSeconds = ((serverReceivedAtMs - effectiveReportedMs) / 1000L).coerceAtLeast(0L)
        val bucket = when {
            ageSeconds > settings.maximumSubmissionAgeSeconds -> FreshnessBucket.POSSIBLY_DELAYED
            ageSeconds > settings.freshnessThresholdSeconds -> FreshnessBucket.OLDER
            else -> FreshnessBucket.RECENT_LOOKING
        }

        val summary = when (bucket) {
            FreshnessBucket.RECENT_LOOKING ->
                "Reported transaction time is ${ageSeconds / 60}m ${ageSeconds % 60}s before upload (within ${settings.freshnessThresholdSeconds / 60}m threshold). Freshness alone does not prove authenticity."
            FreshnessBucket.OLDER ->
                "Reported transaction time is ${ageSeconds / 60}m old (exceeds ${settings.freshnessThresholdSeconds / 60}m threshold). Reconcile carefully."
            FreshnessBucket.POSSIBLY_DELAYED ->
                "Evidence was uploaded ${ageSeconds / 60}m after reported payment time. Confirm merchant credit."
            else -> ""
        }

        val action = if (bucket == FreshnessBucket.RECENT_LOOKING) {
            "Proceed to merchant UPI/bank transaction confirmation."
        } else {
            "Require merchant statement / UPI app timestamp reconciliation before confirmation."
        }

        return FreshnessAnalysis(
            bucket = bucket,
            timeDifferenceSeconds = ageSeconds,
            reportedIstText = reportedIst,
            serverIstText = serverIst,
            orderIstText = orderIst,
            clockInconsistency = false,
            recommendedAction = action,
            summary = summary
        )
    }
}

object DeterministicVerificationRules {
    fun evaluateSubmission(
        submission: PaymentSubmission,
        intent: PaymentIntent?,
        extraction: PaymentExtraction?,
        settings: MerchantPaymentSettings,
        historicalRegistry: List<PaymentReferenceRegistryEntry>,
        confirmedLocks: List<ConfirmedTransactionLock>,
        existingSubmissions: List<PaymentSubmission>,
        serverNowMs: Long = System.currentTimeMillis()
    ): DeterministicScreeningReport {
        val reasonCodes = mutableListOf<String>()
        val signals = mutableListOf<String>()
        val pendingChecks = mutableListOf<String>()

        val expectedPaise = intent?.expectedAmountPaise ?: submission.expectedAmountPaise
        val observedPaise = when {
            extraction != null && extraction.extractedAmountPaise > 0L -> extraction.extractedAmountPaise
            submission.claimedAmountPaise > 0L -> submission.claimedAmountPaise
            else -> 0L
        }

        val amountOutcome = when {
            observedPaise <= 0L -> AmountMatchOutcome.MISSING_AMOUNT
            observedPaise == expectedPaise -> AmountMatchOutcome.EXACT_MATCH
            observedPaise < expectedPaise -> AmountMatchOutcome.UNDERPAYMENT
            else -> AmountMatchOutcome.OVERPAYMENT
        }
        when (amountOutcome) {
            AmountMatchOutcome.EXACT_MATCH -> signals += "Exact INR amount match (${CurrencyMath.formatPaiseToInr(expectedPaise)})."
            AmountMatchOutcome.UNDERPAYMENT -> {
                reasonCodes += "AMOUNT_UNDERPAYMENT"
                signals += "Underpayment: submitted ${CurrencyMath.formatPaiseToInr(observedPaise)} vs expected ${CurrencyMath.formatPaiseToInr(expectedPaise)}."
            }
            AmountMatchOutcome.OVERPAYMENT -> {
                reasonCodes += "AMOUNT_OVERPAYMENT"
                signals += "Overpayment: submitted ${CurrencyMath.formatPaiseToInr(observedPaise)} vs expected ${CurrencyMath.formatPaiseToInr(expectedPaise)}."
            }
            else -> {
                reasonCodes += "MISSING_EXTRACTED_AMOUNT"
                pendingChecks += "Verify exact INR credit amount manually."
            }
        }

        if (extraction != null && submission.claimedAmountPaise > 0L && extraction.extractedAmountPaise > 0L &&
            submission.claimedAmountPaise != extraction.extractedAmountPaise
        ) {
            reasonCodes += "CLAIMED_VS_OCR_AMOUNT_CONFLICT"
            signals += "Customer claimed ${CurrencyMath.formatPaiseToInr(submission.claimedAmountPaise)} while screenshot shows ${CurrencyMath.formatPaiseToInr(extraction.extractedAmountPaise)}."
        }

        val expectedVpa = intent?.expectedMerchantVpa?.ifBlank { settings.merchantVpa } ?: settings.merchantVpa
        val expectedName = intent?.expectedMerchantName?.ifBlank { settings.merchantDisplayName } ?: settings.merchantDisplayName
        val extVpa = extraction?.extractedMerchantVpa.orEmpty().trim()
        val extName = extraction?.extractedMerchantName.orEmpty().trim()
        val merchantMatchOutcome = when {
            extVpa.isBlank() && extName.isBlank() -> MatchDimensionOutcome.MISSING_INFO
            extVpa.isNotBlank() && !extVpa.equals(expectedVpa, ignoreCase = true) -> MatchDimensionOutcome.MISMATCH
            extVpa.equals(expectedVpa, ignoreCase = true) -> MatchDimensionOutcome.EXACT_MATCH
            extName.contains(expectedName, ignoreCase = true) || expectedName.contains(extName, ignoreCase = true) -> MatchDimensionOutcome.STRONG_MATCH
            else -> MatchDimensionOutcome.MISMATCH
        }
        if (merchantMatchOutcome == MatchDimensionOutcome.MISMATCH) {
            reasonCodes += "MERCHANT_MISMATCH"
            signals += "Extracted recipient ('$extName' / '$extVpa') does not match '$expectedName' / '$expectedVpa'."
        } else if (merchantMatchOutcome == MatchDimensionOutcome.MISSING_INFO) {
            reasonCodes += "MERCHANT_NOT_EXTRACTED"
            pendingChecks += "Confirm funds arrived in official $expectedVpa merchant account."
        }

        val extPayer = extraction?.extractedPayerName.orEmpty().trim()
        val payerMatchOutcome = when {
            submission.claimedPayerName.isBlank() && extPayer.isBlank() -> MatchDimensionOutcome.MISSING_INFO
            submission.claimedPayerName.isNotBlank() && extPayer.isNotBlank() -> {
                if (submission.claimedPayerName.trim().equals(extPayer, ignoreCase = true)) {
                    MatchDimensionOutcome.EXACT_MATCH
                } else {
                    reasonCodes += "PAYER_NAME_DIFFERENCE"
                    MatchDimensionOutcome.PARTIAL_MATCH
                }
            }
            else -> MatchDimensionOutcome.PARTIAL_MATCH
        }

        val normalizedRef = UpiReferenceNormalizer.normalize(
            extraction?.extractedTransactionReference?.takeIf { !it.equals("UNKNOWN", true) }
                ?: extraction?.extractedUtrOrRrn?.takeIf { !it.equals("UNKNOWN", true) }
                ?: submission.claimedTransactionReference
        )
        if (extraction != null &&
            !submission.claimedTransactionReference.isBlank() &&
            !extraction.extractedTransactionReference.equals("UNKNOWN", true) &&
            UpiReferenceNormalizer.normalize(submission.claimedTransactionReference) !=
            UpiReferenceNormalizer.normalize(extraction.extractedTransactionReference)
        ) {
            reasonCodes += "CLAIMED_VS_OCR_REF_CONFLICT"
            signals += "Customer-entered ref differs from OCR-extracted ref."
        }

        val matchingConfirmedLock = if (normalizedRef != "UNKNOWN") {
            confirmedLocks.firstOrNull {
                it.normalizedReference == normalizedRef && it.paymentIntentId != submission.paymentIntentId
            }
        } else null

        val matchingHistory = if (normalizedRef != "UNKNOWN") {
            historicalRegistry.filter {
                it.normalizedReference == normalizedRef && it.paymentSubmissionId != submission.id
            }
        } else emptyList()

        val referenceHistoryCategory = when {
            normalizedRef == "UNKNOWN" -> ReferenceHistoryCategory.REFERENCE_NOT_EXTRACTED
            matchingConfirmedLock != null -> ReferenceHistoryCategory.ASSOCIATED_WITH_ANOTHER_ORDER
            matchingHistory.any { it.referenceStatusEnum == ReferenceHistoryCategory.PREVIOUSLY_VERIFIED } -> ReferenceHistoryCategory.PREVIOUSLY_VERIFIED
            matchingHistory.any { it.referenceStatusEnum == ReferenceHistoryCategory.PREVIOUSLY_REJECTED } -> ReferenceHistoryCategory.PREVIOUSLY_REJECTED
            matchingHistory.isNotEmpty() -> ReferenceHistoryCategory.PREVIOUSLY_SUBMITTED
            else -> ReferenceHistoryCategory.NEVER_SEEN_BEFORE
        }
        when (referenceHistoryCategory) {
            ReferenceHistoryCategory.ASSOCIATED_WITH_ANOTHER_ORDER -> {
                reasonCodes += "REF_ASSOCIATED_WITH_OTHER_ORDER"
                signals += "CRITICAL: Reference $normalizedRef is already confirmed on order ${matchingConfirmedLock?.orderReference}."
            }
            ReferenceHistoryCategory.PREVIOUSLY_VERIFIED -> {
                reasonCodes += "DUPLICATE_VERIFIED_REFERENCE"
                signals += "High-priority duplicate: reference $normalizedRef was already verified previously."
            }
            ReferenceHistoryCategory.PREVIOUSLY_SUBMITTED -> {
                reasonCodes += "DUPLICATE_SUBMITTED_REFERENCE"
                signals += "Reference $normalizedRef appeared in ${matchingHistory.size} earlier submission(s)."
            }
            ReferenceHistoryCategory.PREVIOUSLY_REJECTED -> {
                reasonCodes += "PREVIOUSLY_REJECTED_REFERENCE"
                signals += "Reference $normalizedRef belongs to a previously rejected submission."
            }
            ReferenceHistoryCategory.REFERENCE_NOT_EXTRACTED -> {
                reasonCodes += "MISSING_TRANSACTION_REFERENCE"
                pendingChecks += "Manual transaction reference lookup required."
            }
            ReferenceHistoryCategory.NEVER_SEEN_BEFORE -> signals += "Reference $normalizedRef has never been seen before."
        }

        val otherSubs = existingSubmissions.filter { it.id != submission.id }
        val exactImageDupIds = if (settings.duplicateCheckEnabled && settings.exactImageMatchingEnabled) {
            otherSubs.filter { it.screenshotSha256 == submission.screenshotSha256 }.map { it.id }
        } else emptyList()

        val similarImages = if (settings.duplicateCheckEnabled && settings.perceptualImageMatchingEnabled) {
            otherSubs.mapNotNull { other ->
                if (other.id in exactImageDupIds) return@mapNotNull null
                val score = EvidenceCryptoAndHash.perceptualSimilarityScore(
                    submission.screenshotPerceptualHash,
                    other.screenshotPerceptualHash
                )
                if (score >= 0.88) other.id to score else null
            }
        } else emptyList()

        if (exactImageDupIds.isNotEmpty()) {
            reasonCodes += "EXACT_DUPLICATE_IMAGE"
            signals += "Exact screenshot SHA-256 hash matches ${exactImageDupIds.size} prior submission(s)."
        } else if (similarImages.isNotEmpty()) {
            reasonCodes += "SIMILAR_SCREENSHOT_IMAGE"
            signals += "Perceptual similarity (${(similarImages.first().second * 100).toInt()}%) matches prior submission."
        }

        val freshness = FreshnessScreeningEngine.evaluate(
            orderCreatedAtMs = submission.orderCreatedAt?.toDate()?.time ?: intent?.orderCreatedAt?.toDate()?.time,
            attemptCreatedAtMs = intent?.createdAt?.toDate()?.time,
            reportedPaymentAtMs = submission.reportedPaymentAt?.toDate()?.time,
            screenshotDisplayedAtMs = extraction?.extractedPaymentAt?.toDate()?.time,
            serverReceivedAtMs = submission.serverReceivedAt?.toDate()?.time ?: serverNowMs,
            settings = settings
        )
        when (freshness.bucket) {
            FreshnessBucket.BEFORE_ORDER -> reasonCodes += "PAYMENT_BEFORE_ORDER"
            FreshnessBucket.FUTURE_DATED -> reasonCodes += "FUTURE_TIMESTAMP"
            FreshnessBucket.CONFLICTING_TIMESTAMP -> reasonCodes += "TIMESTAMP_CONFLICT"
            FreshnessBucket.OLDER -> reasonCodes += "OLDER_EVIDENCE"
            FreshnessBucket.POSSIBLY_DELAYED -> reasonCodes += "POSSIBLY_DELAYED_UPLOAD"
            FreshnessBucket.MISSING_TIMESTAMP -> reasonCodes += "MISSING_TIMESTAMP"
            FreshnessBucket.RECENT_LOOKING -> {}
        }
        signals += freshness.summary

        if (settings.metadataScreeningEnabled && submission.exifSoftware.contains("photoshop", true)) {
            reasonCodes += "IMAGE_EDITOR_SOFTWARE_METADATA"
            signals += "Image metadata references editing software (${submission.exifSoftware}); inspect carefully."
        }

        val integrityResult = when {
            exactImageDupIds.isNotEmpty() -> EvidenceIntegrityResult.EXACT_DUPLICATE_IMAGE
            similarImages.isNotEmpty() -> EvidenceIntegrityResult.SIMILAR_PREVIOUSLY_SUBMITTED_IMAGE
            "CLAIMED_VS_OCR_AMOUNT_CONFLICT" in reasonCodes || "CLAIMED_VS_OCR_REF_CONFLICT" in reasonCodes -> EvidenceIntegrityResult.CONFLICTING_TRANSACTION_INFO
            "IMAGE_EDITOR_SOFTWARE_METADATA" in reasonCodes -> EvidenceIntegrityResult.SUSPECTED_IMAGE_MANIPULATION
            extraction != null && extraction.overallConfidence < 0.5 -> EvidenceIntegrityResult.LOW_CONFIDENCE_EVIDENCE
            extraction == null -> EvidenceIntegrityResult.CANNOT_DETERMINE
            else -> EvidenceIntegrityResult.NO_NOTABLE_INCONSISTENCIES
        }

        val riskLevel = when {
            referenceHistoryCategory == ReferenceHistoryCategory.ASSOCIATED_WITH_ANOTHER_ORDER ||
                merchantMatchOutcome == MatchDimensionOutcome.MISMATCH ||
                exactImageDupIds.isNotEmpty() -> RiskLevel.CRITICAL
            amountOutcome == AmountMatchOutcome.UNDERPAYMENT ||
                referenceHistoryCategory == ReferenceHistoryCategory.PREVIOUSLY_VERIFIED ||
                referenceHistoryCategory == ReferenceHistoryCategory.PREVIOUSLY_SUBMITTED ||
                referenceHistoryCategory == ReferenceHistoryCategory.PREVIOUSLY_REJECTED ||
                freshness.bucket == FreshnessBucket.BEFORE_ORDER ||
                freshness.bucket == FreshnessBucket.FUTURE_DATED ||
                similarImages.isNotEmpty() ||
                "CLAIMED_VS_OCR_AMOUNT_CONFLICT" in reasonCodes -> RiskLevel.HIGH
            amountOutcome == AmountMatchOutcome.OVERPAYMENT ||
                amountOutcome == AmountMatchOutcome.MISSING_AMOUNT ||
                referenceHistoryCategory == ReferenceHistoryCategory.REFERENCE_NOT_EXTRACTED ||
                freshness.bucket == FreshnessBucket.OLDER ||
                freshness.bucket == FreshnessBucket.CONFLICTING_TIMESTAMP ||
                freshness.bucket == FreshnessBucket.MISSING_TIMESTAMP ||
                freshness.bucket == FreshnessBucket.POSSIBLY_DELAYED ||
                merchantMatchOutcome == MatchDimensionOutcome.MISSING_INFO -> RiskLevel.MEDIUM
            else -> RiskLevel.LOW
        }

        pendingChecks += "Mandatory: Confirm actual incoming INR credit in official merchant UPI app or bank statement."
        if (settings.dualApprovalEnabled && expectedPaise >= settings.dualApprovalThresholdPaise) {
            pendingChecks += "High-value order (>= ${CurrencyMath.formatPaiseToInr(settings.dualApprovalThresholdPaise)}): two-person approval applies."
        }

        val recommendedStatus = when {
            exactImageDupIds.isNotEmpty() ||
                referenceHistoryCategory in listOf(
                    ReferenceHistoryCategory.ASSOCIATED_WITH_ANOTHER_ORDER,
                    ReferenceHistoryCategory.PREVIOUSLY_VERIFIED,
                    ReferenceHistoryCategory.PREVIOUSLY_SUBMITTED
                ) -> PaymentLifecycleState.POSSIBLE_DUPLICATE
            riskLevel == RiskLevel.CRITICAL || riskLevel == RiskLevel.HIGH ||
                amountOutcome != AmountMatchOutcome.EXACT_MATCH ||
                freshness.bucket in listOf(FreshnessBucket.BEFORE_ORDER, FreshnessBucket.FUTURE_DATED, FreshnessBucket.CONFLICTING_TIMESTAMP) ->
                PaymentLifecycleState.NEEDS_REVIEW
            else -> PaymentLifecycleState.MERCHANT_CHECK_REQUIRED
        }

        val checksMap = mapOf(
            "expectedAmountPaise" to expectedPaise,
            "observedAmountPaise" to observedPaise,
            "amountOutcome" to amountOutcome.wireValue,
            "merchantMatchOutcome" to merchantMatchOutcome.wireValue,
            "payerMatchOutcome" to payerMatchOutcome.wireValue,
            "normalizedReference" to normalizedRef,
            "referenceHistoryCategory" to referenceHistoryCategory.wireValue,
            "exactImageDuplicateCount" to exactImageDupIds.size,
            "similarImageCount" to similarImages.size,
            "freshnessBucket" to freshness.bucket.wireValue,
            "freshnessDiffSeconds" to freshness.timeDifferenceSeconds,
            "integrityResult" to integrityResult.wireValue
        )

        return DeterministicScreeningReport(
            amountOutcome = amountOutcome,
            merchantMatchOutcome = merchantMatchOutcome,
            payerMatchOutcome = payerMatchOutcome,
            referenceHistoryCategory = referenceHistoryCategory,
            normalizedReference = normalizedRef,
            matchedSubmissionIds = matchingHistory.map { it.paymentSubmissionId }.distinct(),
            exactImageDuplicateIds = exactImageDupIds,
            similarImageMatches = similarImages,
            integrityResult = integrityResult,
            freshnessAnalysis = freshness,
            riskLevel = riskLevel,
            reasonCodes = reasonCodes.distinct(),
            signals = signals.distinct(),
            pendingChecks = pendingChecks.distinct(),
            recommendedStatus = recommendedStatus,
            checksMap = checksMap
        )
    }
}

object MerchantStatementCsvParser {
    fun parseAndReconcile(
        csvText: String,
        submissions: List<PaymentSubmission>,
        confirmedLocks: List<ConfirmedTransactionLock>
    ): List<StatementReconciliationRow> {
        val lines = csvText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        val startIndex = if (lines.first().contains("ref", true) || lines.first().contains("utr", true) || lines.first().contains("amount", true)) 1 else 0
        val refToSub = submissions
            .groupBy { UpiReferenceNormalizer.normalize(it.claimedTransactionReference) }
            .filterKeys { it != "UNKNOWN" }
        val refToLock = confirmedLocks.associateBy { it.normalizedReference }
        val seenRefs = mutableMapOf<String, Int>()

        return lines.drop(startIndex).mapIndexedNotNull { idx, line ->
            val cols = line.split(',').map { it.trim().trim('"') }
            if (cols.size < 2) return@mapIndexedNotNull null
            // Supports flexible column layouts: ref,amount,date,remarks OR date,ref,remarks,amount
            val refCandidate = cols.firstOrNull { UpiReferenceNormalizer.normalize(it) != "UNKNOWN" } ?: cols[0]
            val normRef = UpiReferenceNormalizer.normalize(refCandidate)
            val amountPaise = cols.firstNotNullOfOrNull { c ->
                val clean = c.replace("₹", "").replace(",", "").trim()
                if (clean.matches(Regex("^\\d+(\\.\\d{1,2})?$")) && clean.length <= 10) {
                    CurrencyMath.parseRupeesToPaise(clean)
                } else null
            } ?: 0L
            val dateCol = cols.firstOrNull { it.contains("-") || it.contains("/") } ?: ""
            val remarks = cols.lastOrNull().orEmpty()

            val count = (seenRefs[normRef] ?: 0) + 1
            seenRefs[normRef] = count

            val matchedSub = refToSub[normRef]?.firstOrNull()
            val lock = refToLock[normRef]

            val (status, detail) = when {
                normRef == "UNKNOWN" -> "UNMATCHED" to "Missing valid UTR/reference in statement row."
                count > 1 -> "REPEATED_IN_STATEMENT" to "Reference appears $count times in imported CSV."
                lock != null && lock.confirmedAmountPaise != amountPaise ->
                    "AMOUNT_MISMATCH" to "Confirmed order lock amount (${CurrencyMath.formatPaiseToInr(lock.confirmedAmountPaise)}) differs from statement (${CurrencyMath.formatPaiseToInr(amountPaise)})."
                lock != null ->
                    "VERIFIED_MATCH" to "Matches confirmed order ${lock.orderReference}."
                matchedSub != null && matchedSub.expectedAmountPaise != amountPaise ->
                    "AMOUNT_MISMATCH" to "Submission ${matchedSub.orderReference} expects ${CurrencyMath.formatPaiseToInr(matchedSub.expectedAmountPaise)} vs statement ${CurrencyMath.formatPaiseToInr(amountPaise)}."
                matchedSub != null ->
                    "READY_TO_RECONCILE" to "Matches pending submission for order ${matchedSub.orderReference} (${CurrencyMath.formatPaiseToInr(amountPaise)})."
                else -> "UNMATCHED_CREDIT" to "Merchant credit not linked to any customer submission yet."
            }

            StatementReconciliationRow(
                lineNumber = startIndex + idx + 1,
                rawReference = refCandidate,
                normalizedReference = normRef,
                amountPaise = amountPaise,
                transactionDate = dateCol,
                remarks = remarks,
                matchStatus = status,
                matchedSubmissionId = matchedSub?.id,
                matchedOrderReference = matchedSub?.orderReference ?: lock?.orderReference,
                detail = detail
            )
        }
    }
}
