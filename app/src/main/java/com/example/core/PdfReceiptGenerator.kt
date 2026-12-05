package com.example.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.Order
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReceiptGenerator {

    fun saveOrderReceiptPdf(context: Context, order: Order): Result<String> {
        return try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.parseColor("#B43719")
                textSize = 22f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint().apply {
                color = Color.DKGRAY
                textSize = 11f
            }
            val headerPaint = Paint().apply {
                color = Color.BLACK
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.BLACK
                textSize = 11.5f
            }
            val linePaint = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 1f
            }

            var y = 48f
            val left = 40f
            val right = 555f

            canvas.drawText("BITEMATE", left, y, titlePaint)
            y += 18f
            canvas.drawText("Freshly Made. Happily Delivered. | Latifabad Unit No. 8, Hyderabad", left, y, subPaint)
            y += 16f
            canvas.drawLine(left, y, right, y, linePaint)
            y += 24f

            val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
                .format(order.createdAt?.toDate() ?: Date())

            canvas.drawText("Official Order Receipt", left, y, headerPaint)
            y += 18f
            canvas.drawText("Order ID: ${order.orderNumber}", left, y, bodyPaint)
            y += 16f
            canvas.drawText("Date/Time: $dateStr", left, y, bodyPaint)
            y += 16f
            canvas.drawText("Customer: ${order.customerName} (${order.customerPhone})", left, y, bodyPaint)
            y += 16f
            canvas.drawText("Fulfilment: ${order.fulfilmentType}", left, y, bodyPaint)
            y += 16f
            if (order.fulfilmentType == "DELIVERY") {
                canvas.drawText("Address: ${order.deliveryAddressText.take(72)}", left, y, bodyPaint)
                y += 16f
            } else {
                canvas.drawText("Pickup: Show Order ID ${order.orderNumber} at BITEMATE outlet", left, y, bodyPaint)
                y += 16f
            }
            canvas.drawText("Status: ${order.status}", left, y, bodyPaint)
            y += 16f
            canvas.drawLine(left, y, right, y, linePaint)
            y += 22f

            canvas.drawText("Items (Prices include applicable taxes)", left, y, headerPaint)
            y += 18f

            order.items.forEach { item ->
                if (y < 720f) {
                    canvas.drawText("${item.quantity}x ${item.nameEn}", left, y, bodyPaint)
                    canvas.drawText("Rs. ${item.lineTotalPkr}", right - 80f, y, bodyPaint)
                    y += 16f
                }
            }

            y += 6f
            canvas.drawLine(left, y, right, y, linePaint)
            y += 20f

            canvas.drawText("Subtotal (tax inclusive):", left, y, bodyPaint)
            canvas.drawText("Rs. ${order.subtotalPkr}", right - 80f, y, bodyPaint)
            y += 16f

            if (order.discountPkr > 0) {
                canvas.drawText("Discount (${order.couponCode}):", left, y, bodyPaint)
                canvas.drawText("-Rs. ${order.discountPkr}", right - 80f, y, bodyPaint)
                y += 16f
            }

            canvas.drawText("Delivery Fee (100% paid to rider):", left, y, bodyPaint)
            canvas.drawText("Rs. ${order.deliveryFeePkr}", right - 80f, y, bodyPaint)
            y += 18f

            canvas.drawText("Total Amount:", left, y, headerPaint)
            canvas.drawText("Rs. ${order.totalPkr}", right - 80f, y, headerPaint)
            y += 20f

            canvas.drawText("Advance (${order.advancePercent}% - ${order.paymentMethod}):", left, y, bodyPaint)
            canvas.drawText("Rs. ${order.advanceAmountPkr}", right - 80f, y, bodyPaint)
            y += 16f
            canvas.drawText("Payment Status:", left, y, bodyPaint)
            canvas.drawText(if (order.paymentVerified) "Verified" else "Pending Verification", right - 120f, y, bodyPaint)
            y += 16f
            canvas.drawText("Remaining Balance (${order.remainingPaymentMethod}):", left, y, bodyPaint)
            canvas.drawText("Rs. ${order.remainingAmountPkr}", right - 80f, y, bodyPaint)

            document.finishPage(page)

            val fileName = "BITEMATE_Receipt_${order.orderNumber}.pdf"
            val savedLocation: String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BITEMATE")
                }
                val uri: Uri? = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        document.writeTo(out)
                    }
                    "Downloads/BITEMATE/$fileName"
                } else {
                    val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), fileName)
                    FileOutputStream(file).use { document.writeTo(it) }
                    file.absolutePath
                }
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
                val file = File(dir, fileName)
                FileOutputStream(file).use { document.writeTo(it) }
                file.absolutePath
            }

            document.close()
            Result.success(savedLocation)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
