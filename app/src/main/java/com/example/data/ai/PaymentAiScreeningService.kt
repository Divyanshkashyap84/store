package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiScreeningResult
import com.example.data.model.MerchantPaymentSettings
import com.example.data.model.PaymentSubmission
import com.example.util.CurrencyMath
import com.example.util.DeterministicScreeningReport
import com.example.util.IstTimeFormatter
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class PaymentAiScreeningService {

    companion object {
        private const val TAG = "PaymentAiScreening"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    private val screeningSchema = Schema.obj(
        properties = mapOf(
            "evidence_quality" to Schema.enumeration(
                values = listOf("readable", "blurry", "cropped", "unreadable", "missing_indicators"),
                description = "Visual readability of payment screenshot"
            ),
            "ocr_confidence" to Schema.double(description = "0.0 to 1.0 overall OCR confidence"),
            "transaction_success_status" to Schema.enumeration(
                values = listOf("SUCCESS", "PENDING", "FAILED", "UNKNOWN"),
                description = "Displayed payment outcome status"
            ),
            "extracted_amount_rupees" to Schema.string(description = "Exact numeric INR amount visible in screenshot, or 0 if unreadable"),
            "extracted_currency" to Schema.string(description = "Currency code e.g. INR"),
            "extracted_transaction_reference" to Schema.string(description = "Visible UPI transaction ID / UTR / RRN, or UNKNOWN if not clearly readable"),
            "extracted_utr_or_rrn" to Schema.string(description = "Bank UTR / 12-digit RRN if shown separately, else UNKNOWN"),
            "extracted_merchant_name" to Schema.string(description = "Recipient / beneficiary name shown on receipt"),
            "extracted_merchant_vpa" to Schema.string(description = "Recipient UPI ID if visible, else empty"),
            "extracted_payer_name" to Schema.string(description = "Sender / payer name if visible"),
            "extracted_upi_app_name" to Schema.string(description = "Google Pay, PhonePe, Paytm, BHIM, SBI, etc."),
            "extracted_timestamp_iso" to Schema.string(description = "Displayed date/time normalized to ISO or exact readable string, else empty"),
            "timestamp_consistency" to Schema.enumeration(
                values = listOf("consistent", "older_than_window", "conflicting", "missing", "anomalous"),
                description = "Consistency between screenshot timestamp and expected order timing"
            ),
            "payer_name_consistency" to Schema.enumeration(
                values = listOf("match", "needs_review", "mismatch", "missing"),
                description = "Consistency between claimed payer and visible receipt"
            ),
            "risk_level" to Schema.enumeration(
                values = listOf("low", "medium", "high", "critical"),
                description = "Advisory risk level"
            ),
            "recommended_action" to Schema.enumeration(
                values = listOf(
                    "manual_merchant_verification",
                    "request_clearer_screenshot",
                    "investigate_duplicate_or_conflict",
                    "escalate_to_owner"
                ),
                description = "Advisory next step for merchant admin; AI cannot approve payment"
            ),
            "reason_codes" to Schema.array(
                items = Schema.string(),
                description = "Machine-readable reason codes explaining anomalies"
            ),
            "explanation" to Schema.string(description = "Concise factual explanation referencing visible receipt evidence"),
            "raw_ocr_text" to Schema.string(description = "Verbatim key lines read from the payment screenshot")
        ),
        optionalProperties = listOf("extracted_merchant_vpa", "extracted_payer_name", "extracted_timestamp_iso")
    )

    private val systemPrompt = content {
        text(
            """
            You are a forensic grocery payment evidence analyzer for BAJRANG VEGETABLE (બજરંગ વેજીટેબલ).
            STRICT HONESTY & FINANCIAL RULES:
            1. Extract ONLY text and values clearly visible in the customer payment screenshot.
            2. If any UPI transaction ID, UTR, RRN, amount, or timestamp is blurry or unreadable, return "UNKNOWN" or "0" — NEVER guess or invent digits.
            3. You NEVER have access to the merchant bank or UPI app history. You MUST ALWAYS treat merchant verification as unconfirmed.
            4. Never accuse a customer of fraud definitively solely from missing EXIF or image quality; explain observed signals factually.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = screeningSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun screenPaymentEvidence(
        submission: PaymentSubmission,
        bitmap: Bitmap?,
        settings: MerchantPaymentSettings,
        deterministicReport: DeterministicScreeningReport
    ): Result<AiScreeningResult> {
        if (!settings.aiScreeningEnabled && !settings.ocrEnabled) {
            return Result.success(
                AiScreeningResult(
                    paymentAttemptId = submission.paymentIntentId,
                    evidenceQuality = "readable",
                    ocrConfidence = 0.0,
                    expectedAmountMatch = deterministicReport.amountOutcome.name == "EXACT_MATCH",
                    displayedMerchantMatch = deterministicReport.merchantMatchOutcome.name in listOf("EXACT_MATCH", "STRONG_MATCH"),
                    transactionReferencePresent = deterministicReport.normalizedReference != "UNKNOWN",
                    duplicateReference = deterministicReport.matchedSubmissionIds.isNotEmpty(),
                    exactImageDuplicate = deterministicReport.exactImageDuplicateIds.isNotEmpty(),
                    similarImageWarning = deterministicReport.similarImageMatches.isNotEmpty(),
                    freshnessBucket = deterministicReport.freshnessAnalysis.bucket.wireValue,
                    metadataStatus = if (submission.exifTimestamp.isNotBlank() || submission.exifDevice.isNotBlank()) "available" else "unavailable",
                    merchantTransactionConfirmed = false,
                    riskLevel = deterministicReport.riskLevel.wireValue.lowercase(),
                    recommendedAction = "manual_merchant_verification",
                    reasonCodes = deterministicReport.reasonCodes + "AI_OCR_DISABLED_BY_OWNER",
                    explanation = "Automated OCR/AI screening disabled in Verification Settings; manual inspection active.",
                    aiServiceAvailable = true
                )
            )
        }
        if (bitmap == null) {
            return Result.failure(IllegalArgumentException("Evidence image could not be decoded for AI screening."))
        }

        val prompt = content {
            image(bitmap)
            text(
                """
                Analyze this customer UPI payment screenshot for BAJRANG VEGETABLE:
                - Expected Order Reference: ${submission.orderReference}
                - Expected Amount: ${CurrencyMath.formatPaiseToInr(submission.expectedAmountPaise)} (${submission.expectedAmountPaise} paise)
                - Expected Merchant Name: ${submission.expectedMerchantName}
                - Expected Merchant VPA: ${submission.expectedMerchantVpa}
                - Customer Claimed Payer: ${submission.claimedPayerName.ifBlank { "Not provided" }}
                - Customer Claimed UTR/Ref: ${submission.claimedTransactionReference.ifBlank { "Not provided" }}
                - Customer Reported Time (IST): ${IstTimeFormatter.formatIst(submission.reportedPaymentAt?.toDate()?.time)}
                - Server Evidence Received (IST): ${IstTimeFormatter.formatIst(submission.serverReceivedAt?.toDate()?.time)}
                - Deterministic Rule Flags: ${deterministicReport.reasonCodes.joinToString(", ").ifBlank { "None" }}

                Extract all visible receipt fields strictly from the image and summarize factual verification risks.
                """.trimIndent()
            )
        }

        return try {
            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI screening returned an empty response."))
            }

            val obj = JSONObject(jsonString)
            val amountStr = obj.optString("extracted_amount_rupees", "0")
            val extractedPaise = CurrencyMath.parseRupeesToPaise(amountStr) ?: 0L
            val extractedRef = obj.optString("extracted_transaction_reference", "UNKNOWN").ifBlank { "UNKNOWN" }
            val extractedUtr = obj.optString("extracted_utr_or_rrn", "UNKNOWN").ifBlank { "UNKNOWN" }
            val extractedVpa = obj.optString("extracted_merchant_vpa", "").trim()
            val extractedName = obj.optString("extracted_merchant_name", "").trim()
            val codesArray = obj.optJSONArray("reason_codes")
            val aiReasonCodes = buildList {
                if (codesArray != null) {
                    for (i in 0 until codesArray.length()) {
                        val c = codesArray.optString(i).trim()
                        if (c.isNotEmpty()) add(c)
                    }
                }
                add("NO_MERCHANT_SIDE_CONFIRMATION")
            }.distinct()

            Result.success(
                AiScreeningResult(
                    paymentAttemptId = submission.paymentIntentId,
                    evidenceQuality = obj.optString("evidence_quality", "readable"),
                    ocrConfidence = obj.optDouble("ocr_confidence", 0.0).coerceIn(0.0, 1.0),
                    expectedAmountMatch = extractedPaise > 0L && extractedPaise == submission.expectedAmountPaise,
                    displayedMerchantMatch = (extractedVpa.isNotBlank() && extractedVpa.equals(submission.expectedMerchantVpa, true)) ||
                        (extractedName.isNotBlank() && extractedName.contains(submission.expectedMerchantName, true)),
                    transactionReferencePresent = !extractedRef.equals("UNKNOWN", true) || !extractedUtr.equals("UNKNOWN", true),
                    duplicateReference = deterministicReport.matchedSubmissionIds.isNotEmpty(),
                    exactImageDuplicate = deterministicReport.exactImageDuplicateIds.isNotEmpty(),
                    similarImageWarning = deterministicReport.similarImageMatches.isNotEmpty(),
                    timestampConsistency = obj.optString("timestamp_consistency", "missing"),
                    freshnessBucket = deterministicReport.freshnessAnalysis.bucket.wireValue,
                    payerNameConsistency = obj.optString("payer_name_consistency", "needs_review"),
                    metadataStatus = if (submission.exifTimestamp.isNotBlank() || submission.exifDevice.isNotBlank()) "partially_available" else "unavailable",
                    merchantTransactionConfirmed = false,
                    riskLevel = obj.optString("risk_level", deterministicReport.riskLevel.wireValue.lowercase()),
                    recommendedAction = obj.optString("recommended_action", "manual_merchant_verification"),
                    reasonCodes = aiReasonCodes,
                    explanation = obj.optString("explanation", ""),
                    transactionSuccessStatus = obj.optString("transaction_success_status", "UNKNOWN"),
                    extractedAmountPaise = extractedPaise,
                    extractedCurrency = obj.optString("extracted_currency", "INR"),
                    extractedTransactionReference = extractedRef,
                    extractedUtrOrRrn = extractedUtr,
                    extractedMerchantName = extractedName,
                    extractedMerchantVpa = extractedVpa,
                    extractedPayerName = obj.optString("extracted_payer_name", "").trim(),
                    extractedUpiAppName = obj.optString("extracted_upi_app_name", "").trim(),
                    extractedTimestampIso = obj.optString("extracted_timestamp_iso", "").trim(),
                    rawOcrText = obj.optString("raw_ocr_text", ""),
                    aiServiceAvailable = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI screening timed out; keeping submission pending for manual review", e)
            Result.success(unavailableFallback(submission, deterministicReport, "AI screening timed out. Submission remains pending for manual merchant verification."))
        } catch (e: Exception) {
            Log.e(TAG, "AI screening failed; keeping submission pending for manual review", e)
            Result.success(unavailableFallback(submission, deterministicReport, e.localizedMessage ?: "AI service temporarily unavailable. Submission remains pending for manual review."))
        }
    }

    private fun unavailableFallback(
        submission: PaymentSubmission,
        deterministicReport: DeterministicScreeningReport,
        reason: String
    ): AiScreeningResult = AiScreeningResult(
        paymentAttemptId = submission.paymentIntentId,
        evidenceQuality = "cannot_determine",
        ocrConfidence = 0.0,
        expectedAmountMatch = deterministicReport.amountOutcome.name == "EXACT_MATCH",
        displayedMerchantMatch = deterministicReport.merchantMatchOutcome.name in listOf("EXACT_MATCH", "STRONG_MATCH"),
        transactionReferencePresent = deterministicReport.normalizedReference != "UNKNOWN",
        duplicateReference = deterministicReport.matchedSubmissionIds.isNotEmpty(),
        exactImageDuplicate = deterministicReport.exactImageDuplicateIds.isNotEmpty(),
        similarImageWarning = deterministicReport.similarImageMatches.isNotEmpty(),
        timestampConsistency = "missing",
        freshnessBucket = deterministicReport.freshnessAnalysis.bucket.wireValue,
        payerNameConsistency = "needs_review",
        metadataStatus = if (submission.exifTimestamp.isNotBlank()) "partially_available" else "unavailable",
        merchantTransactionConfirmed = false,
        riskLevel = deterministicReport.riskLevel.wireValue.lowercase(),
        recommendedAction = "manual_merchant_verification",
        reasonCodes = (deterministicReport.reasonCodes + "AI_SERVICE_UNAVAILABLE" + "NO_MERCHANT_SIDE_CONFIRMATION").distinct(),
        explanation = reason,
        aiServiceAvailable = false
    )
}
