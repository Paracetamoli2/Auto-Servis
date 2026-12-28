package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.R
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a price-free service summary image (PNG) for Oil & Filter services
 * and shares it directly to WhatsApp via FileProvider (zero storage permissions).
 */
object ServiceCardShareUtils {

    private data class PartLine(
        val name: String,
        val qtyLabel: String,
        val oemCode: String,
        val description: String
    )

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun resolvePartLines(
        service: ServiceRecord,
        inventory: List<InventoryPart>
    ): List<PartLine> {
        val summary = service.consumedPartsSummary.trim()
        if (summary.isEmpty()) return emptyList()

        val regex = Regex("^(.*?)\\s+x(\\d+)$", RegexOption.IGNORE_CASE)
        return summary.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { token ->
                val match = regex.find(token)
                val name = match?.groupValues?.get(1)?.trim() ?: token
                val qtyNum = match?.groupValues?.get(2)?.trim() ?: ""
                val matchedPart = inventory.firstOrNull {
                    it.name.equals(name, ignoreCase = true)
                } ?: inventory.firstOrNull {
                    it.name.contains(name, ignoreCase = true) || name.contains(it.name, ignoreCase = true)
                }
                val qtyLabel = when {
                    qtyNum.isEmpty() -> ""
                    matchedPart != null && matchedPart.unitLabel.isNotBlank() -> "$qtyNum ${matchedPart.unitLabel}"
                    else -> "x$qtyNum"
                }
                PartLine(
                    name = matchedPart?.name ?: name,
                    qtyLabel = qtyLabel,
                    oemCode = matchedPart?.oemCode.orEmpty(),
                    description = matchedPart?.description.orEmpty()
                )
            }
    }

    private fun staticLayout(
        text: String,
        paint: TextPaint,
        widthPx: Int
    ): StaticLayout = StaticLayout.Builder
        .obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(100))
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(4f, 1.15f)
        .setIncludePad(false)
        .build()

    fun shareServicePhotoWhatsApp(
        context: Context,
        workshopName: String,
        service: ServiceRecord,
        inventory: List<InventoryPart>
    ): Result<Boolean> = runCatching {
        val parts = resolvePartLines(service, inventory)
        val logoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.logo_auto_kopaci)
        }.getOrNull()
        val bitmap = try {
            renderServiceCardBitmap(workshopName, service, parts, logoBitmap)
        } finally {
            logoBitmap?.recycle()
        }

        val safePlate = service.plate.replace(Regex("[^A-Za-z0-9]"), "_")
        val file = File(exportsDir(context), "Sherbimi_${safePlate}_${service.dateBucket}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()

        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)

        // Caption deliberately contains NO prices
        val caption = buildString {
            append("$workshopName · ${service.categoryEnum.label}\n")
            append("Mjeti: ${service.vehicleModel} (${service.plate})\n")
            append("Data: ${service.dateBucket}")
            if (service.mileageKm > 0L) append(" · ${formatNumber(service.mileageKm)} km")
            if (service.nextServiceKm > 0L) append("\nShërbimi i radhës: ${formatNumber(service.nextServiceKm)} km")
            if (service.nextServiceDate.isNotBlank()) append("\nData e radhës: ${service.nextServiceDate}")
        }

        val whatsappPkg = findInstalledWhatsAppPackage(context.packageManager)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (whatsappPkg != null) {
                setPackage(whatsappPkg)
            }
        }

        val launchIntent = if (whatsappPkg != null) {
            shareIntent.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        } else {
            Intent.createChooser(shareIntent, "Dërgo kartën e shërbimit").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(launchIntent)
        whatsappPkg != null
    }

    @Suppress("DEPRECATION")
    private fun findInstalledWhatsAppPackage(pm: PackageManager): String? {
        val candidates = listOf("com.whatsapp", "com.whatsapp.w4b")
        return candidates.firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun renderServiceCardBitmap(
        workshopName: String,
        service: ServiceRecord,
        parts: List<PartLine>,
        logoBitmap: Bitmap?
    ): Bitmap {
        val width = 1080
        val outerPad = 52f
        val cardLeft = outerPad
        val cardRight = width - outerPad
        val innerPad = 48f
        val contentLeft = cardLeft + innerPad
        val contentWidth = (cardRight - cardLeft - innerPad * 2).toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111318")
            textSize = 46f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            textSize = 26f
        }
        val sectionLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 22f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111318")
            textSize = 31f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 28f
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 24f
        }
        val monoPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2563EB")
            textSize = 23f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val qtyTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111318")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // Pre-measure dynamic multi-line blocks
        val serviceDescLayout = staticLayout(service.servicesText, bodyBoldPaint, contentWidth - 40)
        val partLayouts = parts.map { part ->
            val descLayout = if (part.description.isNotBlank()) {
                staticLayout(part.description, mutedPaint, contentWidth - 52)
            } else null
            val nameLayout = staticLayout(part.name, bodyBoldPaint, contentWidth - 190)
            Triple(part, nameLayout, descLayout)
        }

        val hasMileageBox = service.mileageKm > 0L || service.nextServiceKm > 0L || service.nextServiceDate.isNotBlank()
        var calcHeight = 0f
        calcHeight += 170f // top sky header area
        calcHeight += 140f // plate + owner + vehicle row inside card
        if (service.vin.isNotBlank()) calcHeight += 42f
        if (hasMileageBox) calcHeight += 148f
        calcHeight += 64f + serviceDescLayout.height + 56f // service description box
        calcHeight += 56f // parts header
        if (partLayouts.isEmpty()) {
            calcHeight += 96f
        } else {
            partLayouts.forEach { (part, nameL, descL) ->
                var rowH = 26f + nameL.height + 24f
                if (part.oemCode.isNotBlank()) rowH += 34f
                if (descL != null) rowH += 10f + descL.height
                calcHeight += rowH + 18f
            }
        }
        calcHeight += 140f // footer & bottom padding

        val totalHeight = calcHeight.toInt().coerceAtLeast(1120)
        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Airy sky-mist gradient background matching app aesthetic
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, totalHeight.toFloat(),
                intArrayOf(
                    Color.parseColor("#C7DDE9"),
                    Color.parseColor("#E3EEF4"),
                    Color.parseColor("#F3F6F9")
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), totalHeight.toFloat(), bgPaint)

        // Header branding with official Auto Kopaci logo
        var y = 84f
        if (logoBitmap != null && logoBitmap.width > 0 && logoBitmap.height > 0) {
            val logoHeight = 82f
            val logoWidth = logoHeight * (logoBitmap.width.toFloat() / logoBitmap.height.toFloat())
            val logoRect = RectF(cardLeft, 28f, cardLeft + logoWidth, 28f + logoHeight)
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(logoBitmap, null, logoRect, imgPaint)
            canvas.drawText("Kartë shërbimi · Vaj & Filtra", cardLeft, 134f, subtitlePaint)
        } else {
            canvas.drawText(workshopName, cardLeft, y, titlePaint)
            y += 38f
            canvas.drawText("Kartë shërbimi · Vaj & Filtra", cardLeft, y, subtitlePaint)
        }

        // Dark pill badge top-right
        val pillText = "PA ÇMIME"
        val pillW = badgeTextPaint.measureText(pillText) + 44f
        val pillRect = RectF(cardRight - pillW, 44f, cardRight, 94f)
        val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111318") }
        canvas.drawRoundRect(pillRect, 26f, 26f, blackPaint)
        canvas.drawText(pillText, pillRect.left + 22f, pillRect.top + 33f, badgeTextPaint)

        // White rounded main card
        val cardTop = 158f
        val cardBottom = totalHeight - 104f
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#E5EBF2")
        }
        canvas.drawRoundRect(RectF(cardLeft, cardTop, cardRight, cardBottom), 40f, 40f, whitePaint)
        canvas.drawRoundRect(RectF(cardLeft, cardTop, cardRight, cardBottom), 40f, 40f, borderPaint)

        y = cardTop + 56f

        // Stylized Albanian license plate
        val plateText = service.plate.uppercase()
        val platePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111318")
            textSize = 32f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val plateW = platePaint.measureText(plateText) + 64f
        val plateRect = RectF(contentLeft, y - 34f, contentLeft + plateW, y + 26f)
        val plateBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val plateBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.parseColor("#CBD5E1")
        }
        val bandBlue = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D4ED8") }
        canvas.drawRoundRect(plateRect, 10f, 10f, plateBg)
        canvas.drawRoundRect(RectF(plateRect.left, plateRect.top, plateRect.left + 14f, plateRect.bottom), 8f, 8f, bandBlue)
        canvas.drawRoundRect(RectF(plateRect.right - 14f, plateRect.top, plateRect.right, plateRect.bottom), 8f, 8f, bandBlue)
        canvas.drawRoundRect(plateRect, 10f, 10f, plateBorder)
        canvas.drawText(plateText, plateRect.left + 32f, y + 7f, platePaint)

        // Date on right
        val dateText = service.dateBucket
        val dateW = mutedPaint.measureText(dateText)
        canvas.drawText(dateText, cardRight - innerPad - dateW, y + 6f, mutedPaint)

        y += 66f
        canvas.drawText("${service.vehicleModel} · ${service.ownerName}", contentLeft, y, bodyBoldPaint)
        y += 12f

        if (service.vin.isNotBlank()) {
            y += 28f
            canvas.drawText("VIN: ${service.vin}", contentLeft, y, monoPaint)
            y += 10f
        }

        // Mileage & next service strip
        if (hasMileageBox) {
            y += 22f
            val boxRect = RectF(contentLeft, y, cardRight - innerPad, y + 112f)
            val softBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
            canvas.drawRoundRect(boxRect, 22f, 22f, softBoxPaint)

            if (service.mileageKm > 0L) {
                canvas.drawText("KILOMETRAZHI AKTUAL", contentLeft + 26f, y + 38f, sectionLabelPaint)
                canvas.drawText("${formatNumber(service.mileageKm)} km", contentLeft + 26f, y + 78f, bodyBoldPaint)
            }
            val rightColX = contentLeft + contentWidth * 0.52f
            if (service.nextServiceKm > 0L || service.nextServiceDate.isNotBlank()) {
                canvas.drawText("SHËRBIMI I RADHËS", rightColX, y + 38f, sectionLabelPaint)
                val nextLabel = buildString {
                    if (service.nextServiceKm > 0L) append("${formatNumber(service.nextServiceKm)} km")
                    if (service.nextServiceDate.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(service.nextServiceDate)
                    }
                }
                val blueBold = TextPaint(bodyBoldPaint).apply { color = Color.parseColor("#2563EB") }
                canvas.drawText(nextLabel, rightColX, y + 78f, blueBold)
            }
            y += 130f
        }

        // Divider
        y += 18f
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#E5EBF2")
            strokeWidth = 2f
        }
        canvas.drawLine(contentLeft, y, cardRight - innerPad, y, dividerPaint)
        y += 38f

        // Service description block
        canvas.drawText("SHËRBIMI I KRYER", contentLeft, y, sectionLabelPaint)
        y += 18f
        val svcBoxTop = y
        val svcBoxBottom = svcBoxTop + serviceDescLayout.height + 36f
        val greenTintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EEFBF3") }
        canvas.drawRoundRect(RectF(contentLeft, svcBoxTop, cardRight - innerPad, svcBoxBottom), 20f, 20f, greenTintPaint)
        canvas.save()
        canvas.translate(contentLeft + 22f, svcBoxTop + 18f)
        serviceDescLayout.draw(canvas)
        canvas.restore()
        y = svcBoxBottom + 36f

        // Parts used + descriptions block
        canvas.drawText("PJESËT E PËRDORURA & PËRSHKRIMET", contentLeft, y, sectionLabelPaint)
        y += 20f

        if (partLayouts.isEmpty()) {
            val emptyRect = RectF(contentLeft, y, cardRight - innerPad, y + 78f)
            val softPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
            canvas.drawRoundRect(emptyRect, 18f, 18f, softPaint)
            canvas.drawText("Nuk ka pjesë shtesë të listuara veç shërbimit më sipër.", contentLeft + 24f, y + 48f, bodyPaint)
        } else {
            val softPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
            val qtyPillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }

            partLayouts.forEach { (part, nameL, descL) ->
                var rowH = 22f + nameL.height + 22f
                if (part.oemCode.isNotBlank()) rowH += 34f
                if (descL != null) rowH += 10f + descL.height

                val rowRect = RectF(contentLeft, y, cardRight - innerPad, y + rowH)
                canvas.drawRoundRect(rowRect, 20f, 20f, softPaint)
                canvas.drawRoundRect(rowRect, 20f, 20f, borderPaint)

                // Quantity pill top-right
                if (part.qtyLabel.isNotBlank()) {
                    val qW = qtyTextPaint.measureText(part.qtyLabel) + 32f
                    val qRect = RectF(rowRect.right - 22f - qW, y + 18f, rowRect.right - 22f, y + 58f)
                    canvas.drawRoundRect(qRect, 16f, 16f, qtyPillBg)
                    canvas.drawText(part.qtyLabel, qRect.left + 16f, qRect.top + 28f, qtyTextPaint)
                }

                var innerY = y + 22f
                canvas.save()
                canvas.translate(contentLeft + 24f, innerY)
                nameL.draw(canvas)
                canvas.restore()
                innerY += nameL.height

                if (part.oemCode.isNotBlank()) {
                    innerY += 28f
                    canvas.drawText("Kodi OEM: ${part.oemCode}", contentLeft + 24f, innerY, monoPaint)
                    innerY += 6f
                }

                if (descL != null) {
                    innerY += 10f
                    canvas.save()
                    canvas.translate(contentLeft + 24f, innerY)
                    descL.draw(canvas)
                    canvas.restore()
                }

                y += rowH + 16f
            }
        }

        // Footer
        val footerText = "Faleminderit që zgjodhët $workshopName!"
        val footerW = subtitlePaint.measureText(footerText)
        canvas.drawText(footerText, (width - footerW) / 2f, totalHeight - 44f, subtitlePaint)

        return bitmap
    }
}
