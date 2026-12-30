package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.BusinessSettings
import com.example.data.model.FulfilmentType
import com.example.data.model.NotificationLang
import com.example.data.model.OrderItemRecord
import com.example.data.model.OrderRecord
import com.example.data.model.OrderSettings
import com.example.data.model.OrderStatus
import java.io.File
import java.io.FileOutputStream

object NotificationTemplateEngine {

    fun buildDedupKey(orderId: String, eventTag: String, lang: NotificationLang): String {
        val cleanTag = eventTag.uppercase().replace(Regex("[^A-Z0-9_]+"), "_").take(36)
        return "notif_${orderId}_${cleanTag}_${lang.wireValue}"
    }

    fun buildTitleAndMessage(
        order: OrderRecord,
        eventStatus: OrderStatus,
        lang: NotificationLang,
        extraDetail: String = ""
    ): Pair<String, String> {
        val total = CurrencyMath.formatPaiseToInr(order.grandTotalPaise)
        val slotInfo = if (order.slotWindowLabel.isNotBlank()) " (${order.slotDateIso} ${order.slotWindowLabel})" else ""
        val modeEn = if (order.fulfilmentTypeEnum == FulfilmentType.PICKUP) "Store Pickup at Vastral" else "Local Delivery"
        val modeGu = if (order.fulfilmentTypeEnum == FulfilmentType.PICKUP) "વસ્ત્રાલ દુકાનેથી પિકઅપ" else "હોમ ડિલિવરી"
        val modeHi = if (order.fulfilmentTypeEnum == FulfilmentType.PICKUP) "वस्त्राल दुकान से पिकअप" else "होम डिलीवरी"

        return when (lang) {
            NotificationLang.EN -> when (eventStatus) {
                OrderStatus.PENDING_PAYMENT -> "Order Received • ${order.orderNumber}" to
                    "Namaste ${order.customerName}, your BAJRANG VEGETABLE order ${order.orderNumber} ($total, $modeEn$slotInfo) is created. Complete UPI payment via the official QR and submit your screenshot."
                OrderStatus.PAYMENT_REVIEW -> "Screenshot Received • ${order.orderNumber}" to
                    "We received your UPI payment screenshot for ${order.orderNumber}. Merchant verification is in progress."
                OrderStatus.PAYMENT_VERIFIED, OrderStatus.CONFIRMED -> "Payment Verified • ${order.orderNumber}" to
                    "Thank you ${order.customerName}! Payment ($total, Ref: ${order.verifiedTransactionRef}) for ${order.orderNumber} is verified. Store team will confirm preparation shortly."
                OrderStatus.ACCEPTED -> "Order Accepted • ${order.orderNumber}" to
                    "BAJRANG VEGETABLE has accepted your order ${order.orderNumber}. Preparation will begin soon."
                OrderStatus.PREPARING -> "Preparing Fresh Produce • ${order.orderNumber}" to
                    "Your BAJRANG VEGETABLE order ${order.orderNumber} is now being hand-picked and packed. $extraDetail".trim()
                OrderStatus.READY_FOR_PICKUP -> "Ready for Pickup • ${order.orderNumber}" to
                    "Your order ${order.orderNumber} is packed and ready at BAJRANG VEGETABLE, 22–23 Swaminarayan Park, Vastral$slotInfo."
                OrderStatus.OUT_FOR_DELIVERY -> "Ready / Handover • ${order.orderNumber}" to
                    "Your order ${order.orderNumber} is ready for handover. $extraDetail".trim()
                OrderStatus.COMPLETED -> "Order Completed • ${order.orderNumber}" to
                    "Thank you for shopping fresh with BAJRANG VEGETABLE! Order ${order.orderNumber} ($total) is completed."
                OrderStatus.ON_HOLD -> "Clarification Needed • ${order.orderNumber}" to
                    "Store staff requested clarification on order ${order.orderNumber}: ${extraDetail.ifBlank { order.clarificationRequestNote.ifBlank { "Please reply in Support or call 9408802999." } }}"
                OrderStatus.CANCELLED -> "Order Cancelled • ${order.orderNumber}" to
                    "Order ${order.orderNumber} has been cancelled. ${extraDetail.ifBlank { "Any active stock reservation has been released." }}"
                OrderStatus.REFUND_PENDING -> "Refund Requested • ${order.orderNumber}" to
                    "Refund review initiated for cancelled paid order ${order.orderNumber}. Our team will update you once processed."
                OrderStatus.REFUNDED -> "Refund Sent • ${order.orderNumber}" to
                    "Refund for order ${order.orderNumber} has been processed. $extraDetail".trim()
                else -> "Order Update • ${order.orderNumber}" to
                    "Order ${order.orderNumber} is now ${eventStatus.label}. $extraDetail".trim()
            }

            NotificationLang.GU -> when (eventStatus) {
                OrderStatus.PENDING_PAYMENT -> "ઓર્ડર નોંધાયો • ${order.orderNumber}" to
                    "નમસ્તે ${order.customerName}, બજરંગ વેજીટેબલનો તમારો ઓર્ડર ${order.orderNumber} ($total, $modeGu$slotInfo) નોંધાયો છે. કૃપા કરીને ઓફિશિયલ UPI QR દ્વારા ચુકવણી કરીને સ્ક્રીનશોટ અપલોડ કરો."
                OrderStatus.PAYMENT_REVIEW -> "ચુકવણી સ્ક્રીનશોટ મળ્યો • ${order.orderNumber}" to
                    "તમારા ઓર્ડર ${order.orderNumber} માટે UPI સ્ક્રીનશોટ મળ્યો છે. વેપારી ચકાસણી ચાલુ છે."
                OrderStatus.PAYMENT_VERIFIED, OrderStatus.CONFIRMED -> "ચુકવણી ચકાસાયેલ • ${order.orderNumber}" to
                    "આભાર ${order.customerName}! ઓર્ડર ${order.orderNumber} માટે $total (Ref: ${order.verifiedTransactionRef}) ની ચુકવણી વેરિફાય થઈ ગઈ છે."
                OrderStatus.ACCEPTED -> "ઓર્ડર સ્વીકારાયેલ • ${order.orderNumber}" to
                    "બજરંગ વેજીટેબલે તમારો ઓર્ડર ${order.orderNumber} સ્વીકારી લીધો છે."
                OrderStatus.PREPARING -> "ઓર્ડર તૈયાર થઈ રહ્યો છે • ${order.orderNumber}" to
                    "તમારા ઓર્ડર ${order.orderNumber} ના તાજા શાકભાજી અને ફળો પસંદ કરીને પેક થઈ રહ્યા છે."
                OrderStatus.READY_FOR_PICKUP -> "પિકઅપ માટે તૈયાર • ${order.orderNumber}" to
                    "તમારો ઓર્ડર ${order.orderNumber} વસ્ત્રાલ સ્ટોર પરથી લેવા માટે તૈયાર છે$slotInfo."
                OrderStatus.OUT_FOR_DELIVERY -> "તૈયાર / હેન્ડઓવર • ${order.orderNumber}" to
                    "તમારો ઓર્ડર ${order.orderNumber} તૈયાર છે."
                OrderStatus.COMPLETED -> "ઓર્ડર પૂર્ણ • ${order.orderNumber}" to
                    "બજરંગ વેજીટેબલમાંથી ખરીદી કરવા બદલ આભાર! ઓર્ડર ${order.orderNumber} પૂર્ણ થયો છે."
                OrderStatus.ON_HOLD -> "સ્પષ્ટતા જરૂરી • ${order.orderNumber}" to
                    "ઓર્ડર ${order.orderNumber} માટે સ્ટોર તરફથી માહિતી મંગાવાઈ છે: ${extraDetail.ifBlank { order.clarificationRequestNote.ifBlank { "કૃપા કરીને સપોર્ટમાં જવાબ આપો અથવા 9408802999 પર કોલ કરો." } }}"
                OrderStatus.CANCELLED -> "ઓર્ડર રદ • ${order.orderNumber}" to
                    "તમારો ઓર્ડર ${order.orderNumber} રદ કરવામાં આવ્યો છે. ${extraDetail}".trim()
                OrderStatus.REFUND_PENDING -> "રિફંડ પ્રક્રિયામાં • ${order.orderNumber}" to
                    "રદ થયેલા ઓર્ડર ${order.orderNumber} માટે રિફંડ સમીક્ષા શરૂ કરવામાં આવી છે."
                OrderStatus.REFUNDED -> "રિફંડ પૂર્ણ • ${order.orderNumber}" to
                    "ઓર્ડર ${order.orderNumber} નું રિફંડ મોકલવામાં આવ્યું છે. $extraDetail".trim()
                else -> "ઓર્ડર અપડેટ • ${order.orderNumber}" to
                    "ઓર્ડર ${order.orderNumber} ની સ્થિતિ: ${eventStatus.label}."
            }

            NotificationLang.HI -> when (eventStatus) {
                OrderStatus.PENDING_PAYMENT -> "ऑर्डर प्राप्त • ${order.orderNumber}" to
                    "नमस्ते ${order.customerName}, बजरंग वेजीटेबल में आपका ऑर्डर ${order.orderNumber} ($total, $modeHi$slotInfo) दर्ज हो गया है। कृपया आधिकारिक UPI QR से भुगतान कर स्क्रीनशॉट अपलोड करें।"
                OrderStatus.PAYMENT_REVIEW -> "स्क्रीनशॉट प्राप्त • ${order.orderNumber}" to
                    "ऑर्डर ${order.orderNumber} के लिए भुगतान स्क्रीनशॉट प्राप्त हुआ है। मर्चेंट सत्यापन जारी है।"
                OrderStatus.PAYMENT_VERIFIED, OrderStatus.CONFIRMED -> "भुगतान सत्यापित • ${order.orderNumber}" to
                    "धन्यवाद ${order.customerName}! ऑर्डर ${order.orderNumber} ($total, Ref: ${order.verifiedTransactionRef}) का भुगतान सत्यापित हो गया है।"
                OrderStatus.ACCEPTED -> "ऑर्डर स्वीकृत • ${order.orderNumber}" to
                    "बजरंग वेजीटेबल ने आपका ऑर्डर ${order.orderNumber} स्वीकार कर लिया है।"
                OrderStatus.PREPARING -> "ऑर्डर पैक हो रहा है • ${order.orderNumber}" to
                    "आपके ऑर्डर ${order.orderNumber} की ताज़ा सब्ज़ियाँ और फल चुने जा रहे हैं।"
                OrderStatus.READY_FOR_PICKUP -> "पिकअप के लिए तैयार • ${order.orderNumber}" to
                    "आपका ऑर्डर ${order.orderNumber} वस्त्राल स्टोर पर पिकअप के लिए तैयार है$slotInfo।"
                OrderStatus.OUT_FOR_DELIVERY -> "तैयार / हैंडओवर • ${order.orderNumber}" to
                    "आपका ऑर्डर ${order.orderNumber} तैयार है।"
                OrderStatus.COMPLETED -> "ऑर्डर पूर्ण • ${order.orderNumber}" to
                    "बजरंग वेजीटेबल से खरीदारी के लिए धन्यवाद! ऑर्डर ${order.orderNumber} पूर्ण हुआ।"
                OrderStatus.ON_HOLD -> "स्पष्टीकरण आवश्यक • ${order.orderNumber}" to
                    "ऑर्डर ${order.orderNumber} के लिए दुकान की ओर से जानकारी माँगी गई है: ${extraDetail.ifBlank { order.clarificationRequestNote.ifBlank { "कृपया सपोर्ट में जवाब दें या 9408802999 पर कॉल करें।" } }}"
                OrderStatus.CANCELLED -> "ऑर्डर रद्द • ${order.orderNumber}" to
                    "आपका ऑर्डर ${order.orderNumber} रद्द कर दिया गया है। ${extraDetail}".trim()
                OrderStatus.REFUND_PENDING -> "रिफंड समीक्षा में • ${order.orderNumber}" to
                    "रद्द ऑर्डर ${order.orderNumber} के लिए रिफंड समीक्षा शुरू की गई है।"
                OrderStatus.REFUNDED -> "रिफंड पूर्ण • ${order.orderNumber}" to
                    "ऑर्डर ${order.orderNumber} का रिफंड भेज दिया गया है। $extraDetail".trim()
                else -> "ऑर्डर अपडेट • ${order.orderNumber}" to
                    "ऑर्डर ${order.orderNumber} की स्थिति: ${eventStatus.label}."
            }
        }
    }

    fun buildSubstitutionMessage(
        order: OrderRecord,
        originalName: String,
        substituteName: String,
        priceDiffPaise: Long,
        lang: NotificationLang
    ): Pair<String, String> {
        val diffText = when {
            priceDiffPaise > 0L -> "+${CurrencyMath.formatPaiseToInr(priceDiffPaise)}"
            priceDiffPaise < 0L -> "-${CurrencyMath.formatPaiseToInr(-priceDiffPaise)}"
            else -> "No price difference"
        }
        return when (lang) {
            NotificationLang.EN -> "Substitution Approval Needed • ${order.orderNumber}" to
                "$originalName is unavailable. We propose $substituteName ($diffText). Please approve or reject in your order tracker."
            NotificationLang.GU -> "અવેજી વસ્તુની મંજૂરી જરૂરી • ${order.orderNumber}" to
                "$originalName ઉપલબ્ધ નથી. તેના બદલે $substituteName ($diffText) મોકલી શકીએ? કૃપા કરીને મંજૂરી આપો."
            NotificationLang.HI -> "विकल्प स्वीकृति आवश्यक • ${order.orderNumber}" to
                "$originalName उपलब्ध नहीं है। इसके स्थान पर $substituteName ($diffText) का प्रस्ताव है। कृपया स्वीकृत या अस्वीकार करें।"
        }
    }
}

object OrderDocumentExporter {

    fun generateOrderReceiptPdf(
        context: Context,
        order: OrderRecord,
        items: List<OrderItemRecord>,
        businessSettings: BusinessSettings,
        orderSettings: OrderSettings
    ): Result<Uri> {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val pdfFile = File(exportDir, "${order.orderNumber}_receipt.pdf")
            val document = PdfDocument()
            val pageWidth = 595 // A4 width in pt
            val pageHeight = 842
            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas

            val headerPaint = Paint().apply {
                color = Color.rgb(27, 94, 32)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subHeaderPaint = Paint().apply {
                color = Color.rgb(60, 60, 60)
                textSize = 10f
            }
            val boldPaint = Paint().apply {
                color = Color.BLACK
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(33, 33, 33)
                textSize = 10.5f
            }
            val linePaint = Paint().apply {
                color = Color.rgb(210, 210, 210)
                strokeWidth = 1f
            }

            var y = 42f
            canvas.drawText("|| Shree Ganeshay Namah ||   •   || 卐 ||", 40f, y, subHeaderPaint)
            y += 22f
            canvas.drawText(
                "${businessSettings.businessName.ifBlank { "BAJRANG VEGETABLE" }}  (${businessSettings.gujaratiBusinessName.ifBlank { "બજરંગ વેજીટેબલ" }})",
                40f,
                y,
                headerPaint
            )
            y += 16f
            canvas.drawText(businessSettings.englishAddress.take(86), 40f, y, subHeaderPaint)
            y += 14f
            canvas.drawText(
                "Mobile: ${businessSettings.mobile}  |  WhatsApp: ${businessSettings.whatsapp}  |  IG: ${businessSettings.instagram}",
                40f,
                y,
                subHeaderPaint
            )
            if (orderSettings.gstTaxEnabled && orderSettings.gstin.isNotBlank()) {
                y += 14f
                canvas.drawText("GSTIN: ${orderSettings.gstin}", 40f, y, subHeaderPaint)
            }

            y += 12f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 20f

            canvas.drawText("TAX / RETAIL ORDER RECEIPT", 40f, y, boldPaint)
            canvas.drawText("Order No: ${order.orderNumber}", 360f, y, boldPaint)
            y += 16f
            canvas.drawText(
                "Date (IST): ${OrderValidationEngine.formatIstTimestamp(order.createdAt?.toDate()?.time)}",
                40f,
                y,
                bodyPaint
            )
            canvas.drawText("Status: ${order.orderStatusEnum.label}", 360f, y, bodyPaint)
            y += 16f
            canvas.drawText("Customer: ${order.customerName} (${order.customerMobile})", 40f, y, bodyPaint)
            canvas.drawText("Payment: ${order.paymentStatusEnum.label}", 360f, y, bodyPaint)
            y += 16f
            val fulfilmentLine = if (order.fulfilmentTypeEnum == FulfilmentType.PICKUP) {
                "Fulfilment: Store Pickup ${order.slotDateIso} ${order.slotWindowLabel}".trim()
            } else {
                "Delivery (${order.deliveryZoneName}): ${order.deliveryAddress.take(62)}"
            }
            canvas.drawText(fulfilmentLine, 40f, y, bodyPaint)
            if (order.verifiedTransactionRef.isNotBlank()) {
                y += 15f
                canvas.drawText("Verified Merchant UTR / Ref: ${order.verifiedTransactionRef}", 40f, y, boldPaint)
            }

            y += 14f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 18f

            // Table header
            canvas.drawText("Item", 40f, y, boldPaint)
            canvas.drawText("Unit", 250f, y, boldPaint)
            canvas.drawText("Qty (Req/Pick)", 315f, y, boldPaint)
            canvas.drawText("Rate", 420f, y, boldPaint)
            canvas.drawText("Total", 495f, y, boldPaint)
            y += 8f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 16f

            items.forEach { item ->
                if (y > 760f) {
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = 46f
                }
                val itemTitle = "${item.nameEn} ${if (item.nameGu.isNotBlank()) "(${item.nameGu})" else ""}".take(34)
                val effectiveQty = if (item.quantityPicked > 0.0) item.quantityPicked else item.quantityRequested
                val effectiveTotal = if (item.adjustedLineTotalPaise > 0L) item.adjustedLineTotalPaise else item.lineTotalPaise
                canvas.drawText(itemTitle, 40f, y, bodyPaint)
                canvas.drawText(item.optionName.take(12), 250f, y, bodyPaint)
                canvas.drawText("${item.quantityRequested} / $effectiveQty", 315f, y, bodyPaint)
                canvas.drawText(OrderValidationEngine.formatOrderAmountInr(item.unitPricePaiseSnapshot), 420f, y, bodyPaint)
                canvas.drawText(OrderValidationEngine.formatOrderAmountInr(effectiveTotal), 495f, y, bodyPaint)
                y += 18f
            }

            y += 8f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 18f

            canvas.drawText("Subtotal:", 380f, y, bodyPaint)
            canvas.drawText(OrderValidationEngine.formatOrderAmountInr(order.subtotalPaise), 495f, y, bodyPaint)
            y += 16f
            if (order.deliveryFeePaise > 0L) {
                canvas.drawText("Delivery Fee:", 380f, y, bodyPaint)
                canvas.drawText(OrderValidationEngine.formatOrderAmountInr(order.deliveryFeePaise), 495f, y, bodyPaint)
                y += 16f
            }
            if (orderSettings.gstTaxEnabled && order.taxPaise > 0L) {
                canvas.drawText("GST Tax:", 380f, y, bodyPaint)
                canvas.drawText(OrderValidationEngine.formatOrderAmountInr(order.taxPaise), 495f, y, bodyPaint)
                y += 16f
            }
            if (order.discountPaise > 0L) {
                canvas.drawText("Discount:", 380f, y, bodyPaint)
                canvas.drawText("-${OrderValidationEngine.formatOrderAmountInr(order.discountPaise)}", 495f, y, bodyPaint)
                y += 16f
            }
            canvas.drawText("Grand Total:", 380f, y, boldPaint)
            canvas.drawText(OrderValidationEngine.formatOrderAmountInr(order.grandTotalPaise), 495f, y, boldPaint)
            y += 16f
            canvas.drawText("Verified Paid:", 380f, y, bodyPaint)
            canvas.drawText(OrderValidationEngine.formatOrderAmountInr(order.verifiedPaidPaise), 495f, y, bodyPaint)
            if (order.balanceDuePaise > 0L) {
                y += 16f
                canvas.drawText("Balance Due:", 380f, y, boldPaint)
                canvas.drawText(OrderValidationEngine.formatOrderAmountInr(order.balanceDuePaise), 495f, y, boldPaint)
            }

            y += 28f
            canvas.drawText("Thank you for choosing fresh produce from BAJRANG VEGETABLE!", 40f, y, subHeaderPaint)
            document.finishPage(page)

            FileOutputStream(pdfFile).use { out ->
                document.writeTo(out)
            }
            document.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportOrdersCsvReport(
        context: Context,
        reportLabel: String,
        orders: List<OrderRecord>
    ): Result<Uri> {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = reportLabel.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
            val csvFile = File(exportDir, "bajrang_orders_${safeName}.csv")
            val sb = StringBuilder()
            sb.appendLine("order_number,date_ist,customer_name,mobile,fulfilment_type,slot,order_status,payment_status,verified_ref,subtotal_inr,delivery_fee_inr,tax_inr,grand_total_inr,verified_paid_inr")
            orders.forEach { o ->
                val dateIst = OrderValidationEngine.formatIstTimestamp(o.createdAt?.toDate()?.time).replace(",", "")
                val name = o.customerName.replace(",", " ")
                val slot = "${o.slotDateIso} ${o.slotWindowLabel}".trim().replace(",", " ")
                sb.appendLine(
                    listOf(
                        o.orderNumber,
                        dateIst,
                        name,
                        o.customerMobile,
                        o.fulfilmentType,
                        slot,
                        o.orderStatus,
                        o.paymentStatus,
                        o.verifiedTransactionRef,
                        CurrencyMath.formatPaisePlain(o.subtotalPaise),
                        CurrencyMath.formatPaisePlain(o.deliveryFeePaise),
                        CurrencyMath.formatPaisePlain(o.taxPaise),
                        CurrencyMath.formatPaisePlain(o.grandTotalPaise),
                        CurrencyMath.formatPaisePlain(o.verifiedPaidPaise)
                    ).joinToString(",")
                )
            }
            csvFile.writeText(sb.toString(), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", csvFile)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareFileIntent(context: Context, uri: Uri, mimeType: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
