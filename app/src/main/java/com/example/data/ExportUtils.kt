package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.R
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportUtils {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun exportServiceInvoicePdf(
        context: Context,
        workshopName: String,
        service: ServiceRecord
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111318")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 12f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111318")
            textSize = 13f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111318")
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val totalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111318")
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E5E7EB")
            strokeWidth = 1.5f
        }
        val boxPaint = Paint().apply {
            color = Color.parseColor("#F3F6F9")
        }

        // Header
        val logoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.logo_auto_kopaci)
        }.getOrNull()
        try {
            if (logoBitmap != null && logoBitmap.width > 0 && logoBitmap.height > 0) {
                val logoH = 44f
                val logoW = logoH * (logoBitmap.width.toFloat() / logoBitmap.height.toFloat())
                val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(logoBitmap, null, RectF(48f, 34f, 48f + logoW, 34f + logoH), imgPaint)
                canvas.drawText("FATURË SHËRBIMI · $workshopName", 48f, 96f, labelPaint)
            } else {
                canvas.drawText(workshopName, 48f, 68f, titlePaint)
                canvas.drawText("FATURË SHËRBIMI", 48f, 92f, labelPaint)
            }
        } finally {
            logoBitmap?.recycle()
        }
        val nowStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date())
        canvas.drawText("Data e lëshimit: $nowStr", 380f, 68f, subPaint)
        canvas.drawText("Nr: SRV-${service.id.takeLast(6).uppercase()}", 380f, 88f, bodyPaint)

        canvas.drawLine(48f, 114f, 547f, 114f, linePaint)

        // Client & Vehicle card
        canvas.drawRoundRect(48f, 134f, 547f, 254f, 12f, 12f, boxPaint)
        canvas.drawText("KLIENTI", 68f, 160f, labelPaint)
        canvas.drawText(service.ownerName, 68f, 180f, boldBodyPaint)
        canvas.drawText("Statusi: ${if (service.paid) "E PAGUAR" else "NË BORXH"}", 68f, 206f, bodyPaint)
        canvas.drawText("Data e shërbimit: ${service.dateBucket}", 68f, 228f, subPaint)

        canvas.drawText("MJETI", 315f, 160f, labelPaint)
        canvas.drawText("${service.vehicleModel} · ${service.plate}", 315f, 180f, boldBodyPaint)
        if (service.vin.isNotBlank()) {
            canvas.drawText("VIN: ${service.vin}", 315f, 202f, subPaint)
        }
        if (service.mileageKm > 0L) {
            canvas.drawText("Kilometrazhi: ${formatNumber(service.mileageKm)} km", 315f, 222f, subPaint)
        }
        if (service.nextServiceKm > 0L) {
            canvas.drawText("Shërbimi i radhës: ${formatNumber(service.nextServiceKm)} km", 315f, 240f, subPaint)
        }

        // Service Details
        var y = 296f
        canvas.drawText("PËRSHKRIMI I SHËRBIMEVE", 48f, y, labelPaint)
        y += 10f
        canvas.drawLine(48f, y, 547f, y, linePaint)
        y += 28f
        canvas.drawText(service.categoryEnum.label, 48f, y, labelPaint)
        y += 20f
        canvas.drawText(service.servicesText, 48f, y, boldBodyPaint)
        canvas.drawText(formatLek(service.amountLek), 445f, y, boldBodyPaint)
        y += 24f

        if (service.consumedPartsSummary.isNotBlank()) {
            canvas.drawText("Pjesë të përdorura:", 48f, y, labelPaint)
            y += 18f
            canvas.drawText(service.consumedPartsSummary.take(80), 48f, y, bodyPaint)
            y += 22f
        }

        if (service.nextServiceDate.isNotBlank()) {
            canvas.drawText("Kujtesë data e radhës: ${service.nextServiceDate}", 48f, y, subPaint)
            y += 22f
        }

        y += 14f
        canvas.drawLine(48f, y, 547f, y, linePaint)
        y += 38f
        canvas.drawText("TOTALI", 48f, y, boldBodyPaint)
        canvas.drawText(formatLek(service.amountLek), 410f, y, totalPaint)

        canvas.drawText("Faleminderit që zgjodhët $workshopName!", 48f, 790f, subPaint)

        doc.finishPage(page)
        val safePlate = service.plate.replace(Regex("[^A-Za-z0-9]"), "_")
        val file = File(exportsDir(context), "Fature_${safePlate}_${service.dateBucket}.pdf")
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()

        shareFile(context, file, "application/pdf", "Faturë ${service.plate} - $workshopName")
    }

    fun exportWorkshopReportPdf(
        context: Context,
        snapshot: WorkshopSnapshot,
        periodLabel: String,
        services: List<ServiceRecord>,
        supplierPayments: List<SupplierPayment>,
        clientPayments: List<ClientPayment>
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111318")
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111318")
            textSize = 12f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111318")
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E5E7EB")
            strokeWidth = 1.2f
        }
        val boxPaint = Paint().apply {
            color = Color.parseColor("#F3F6F9")
        }

        val totalRevenue = services.sumOf { it.amountLek }
        val totalSupPaid = supplierPayments.sumOf { it.amountLek }
        val totalCliPaid = clientPayments.sumOf { it.amountLek }
        val netBalance = totalRevenue - totalSupPaid
        val supDebt = snapshot.suppliers.sumOf { it.debtLek }
        val cliDebt = snapshot.clients.sumOf { it.debtLek }

        val reportLogo = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.logo_auto_kopaci)
        }.getOrNull()
        try {
            if (reportLogo != null && reportLogo.width > 0 && reportLogo.height > 0) {
                val logoH = 42f
                val logoW = logoH * (reportLogo.width.toFloat() / reportLogo.height.toFloat())
                val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(reportLogo, null, RectF(44f, 28f, 44f + logoW, 28f + logoH), imgPaint)
                canvas.drawText("RAPORT FINANCIAR · $periodLabel", 44f, 86f, labelPaint)
            } else {
                canvas.drawText(snapshot.settings.workshopName, 44f, 60f, titlePaint)
                canvas.drawText("RAPORT FINANCIAR · $periodLabel", 44f, 82f, labelPaint)
            }
        } finally {
            reportLogo?.recycle()
        }
        val today = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date())
        canvas.drawText("Gjeneruar: $today", 410f, 60f, labelPaint)

        canvas.drawLine(44f, 98f, 551f, 98f, linePaint)

        // Summary box
        canvas.drawRoundRect(44f, 114f, 551f, 232f, 12f, 12f, boxPaint)
        canvas.drawText("Xhiro totale: ${formatLek(totalRevenue)} (${services.size} shërbime)", 62f, 142f, boldPaint)
        canvas.drawText("Pagesa furnitorëve: ${formatLek(totalSupPaid)}", 62f, 166f, bodyPaint)
        canvas.drawText("Arkëtime nga klientët: ${formatLek(totalCliPaid)}", 62f, 188f, bodyPaint)
        canvas.drawText("Bilanci neto (Xhiro - Furnitorë): ${formatLek(netBalance)}", 62f, 214f, boldPaint)

        canvas.drawText("Detyrime furnitorëve: ${formatLek(supDebt)}", 345f, 166f, bodyPaint)
        canvas.drawText("Borxhe klientësh: ${formatLek(cliDebt)}", 345f, 188f, bodyPaint)

        var y = 266f
        canvas.drawText("SHËRBIMET (${services.size})", 44f, y, labelPaint)
        y += 8f
        canvas.drawLine(44f, y, 551f, y, linePaint)
        y += 18f

        services.take(18).forEach { s ->
            val line = "${s.dateBucket} · ${s.plate} · ${s.ownerName.take(18)} · ${s.servicesText.take(24)}"
            canvas.drawText(line, 44f, y, bodyPaint)
            canvas.drawText(formatLek(s.amountLek), 460f, y, bodyPaint)
            y += 18f
        }

        y += 16f
        if (y < 760f) {
            canvas.drawText("PAGESAT NDAJ FURNITORËVE (${supplierPayments.size})", 44f, y, labelPaint)
            y += 8f
            canvas.drawLine(44f, y, 551f, y, linePaint)
            y += 18f
            supplierPayments.take(10).forEach { p ->
                val line = "${p.dateBucket} · ${p.supplierName.take(24)} · ${p.note.take(24)}"
                canvas.drawText(line, 44f, y, bodyPaint)
                canvas.drawText("-${formatLek(p.amountLek)}", 454f, y, bodyPaint)
                y += 18f
            }
        }

        doc.finishPage(page)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(exportsDir(context), "Raport_Kopaci_$stamp.pdf")
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()

        shareFile(context, file, "application/pdf", "Raport Financiar - ${snapshot.settings.workshopName}")
    }

    fun exportWorkshopReportCsv(
        context: Context,
        snapshot: WorkshopSnapshot,
        periodLabel: String,
        services: List<ServiceRecord>,
        supplierPayments: List<SupplierPayment>,
        clientPayments: List<ClientPayment>
    ): Result<Unit> = runCatching {
        val sb = StringBuilder()
        sb.appendLine("Raporti,${csv(snapshot.settings.workshopName)},Periudha,${csv(periodLabel)}")
        sb.appendLine()
        sb.appendLine("Lloji,Data,Subjekti,Detaje,ShumaLek,Statusi")
        services.forEach { s ->
            sb.appendLine(
                "Sherbim,${s.dateBucket},${csv(s.ownerName)},${csv("${s.plate} - ${s.vehicleModel} - ${s.servicesText}")},${s.amountLek},${if (s.paid) "Paguar" else "Borxh"}"
            )
        }
        supplierPayments.forEach { p ->
            sb.appendLine(
                "PageseFurnitor,${p.dateBucket},${csv(p.supplierName)},${csv("${p.relatedPartName} ${p.note}".trim())},-${p.amountLek},Paguar"
            )
        }
        clientPayments.forEach { cp ->
            sb.appendLine(
                "ArketimKlient,${cp.dateBucket},${csv(cp.clientName)},${csv(cp.note)},${cp.amountLek},Arketuar"
            )
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(exportsDir(context), "Raport_Kopaci_$stamp.csv")
        file.writeText(sb.toString(), Charsets.UTF_8)
        shareFile(context, file, "text/csv", "Raport CSV - ${snapshot.settings.workshopName}")
    }

    private fun csv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
