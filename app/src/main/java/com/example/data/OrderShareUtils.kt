package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * Shares a supplier purchase order to WhatsApp along with an optional attached VIN photo
 * via FileProvider (zero storage permissions).
 */
object OrderShareUtils {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun normalizeWhatsAppDigits(phone: String): String {
        val digits = phone.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return when {
            digits.startsWith("00") -> digits.drop(2)
            digits.startsWith("0") && digits.length in 9..10 -> "355${digits.drop(1)}"
            else -> digits
        }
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

    private fun buildOrderCaption(
        workshopName: String,
        poCode: String?,
        supplierName: String,
        items: List<OrderItemDraft>,
        vin: String,
        clientCode: String = "",
        vehiclePlate: String = ""
    ): String = buildString {
        append("$workshopName · Porosi pjesësh")
        if (!poCode.isNullOrBlank()) append(" ($poCode)")
        append("\nFurnitori: $supplierName")
        if (clientCode.isNotBlank()) append("\nKodi i klientit: ${clientCode.trim().uppercase()}")
        if (vehiclePlate.isNotBlank()) append("\nMjeti: ${vehiclePlate.trim().uppercase()}")
        if (vin.isNotBlank()) append("\nVIN: ${vin.trim().uppercase()}")
        append("\n\nPjesët e kërkuara:")
        items.forEach { item ->
            append("\n• ${item.quantity} ${item.unitLabel.ifBlank { "copë" }} · ${item.partName}")
        }
        append("\n\nJu lutem na konfirmoni disponueshmërinë dhe çmimin. Faleminderit!")
    }

    fun sharePurchaseOrderToWhatsApp(
        context: Context,
        workshopName: String,
        poCode: String?,
        supplier: Supplier?,
        supplierNameFallback: String,
        items: List<OrderItemDraft>,
        vin: String,
        vinPhotoBase64: String,
        clientCode: String = "",
        vehiclePlate: String = ""
    ): Result<Boolean> = runCatching {
        val safeItems = items.filter { it.partName.trim().isNotEmpty() && it.quantity >= 1L }
        require(safeItems.isNotEmpty()) { "Shtoni të paktën një pjesë për ta dërguar." }

        val supplierName = supplier?.name?.ifBlank { supplierNameFallback } ?: supplierNameFallback
        val caption = buildOrderCaption(workshopName, poCode, supplierName, safeItems, vin, clientCode, vehiclePlate)
        val whatsappPkg = findInstalledWhatsAppPackage(context.packageManager)
        val phoneDigits = normalizeWhatsAppDigits(supplier?.phone.orEmpty())

        if (vinPhotoBase64.isNotBlank()) {
            val photoBytes = Base64.decode(vinPhotoBase64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(photoBytes, 0, photoBytes.size)
                ?: error("Fotoja e VIN nuk mund të lexohej.")

            val safeCode = (poCode ?: "porosi").replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(exportsDir(context), "VIN_${safeCode}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            bitmap.recycle()

            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, file)

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (whatsappPkg != null) {
                    setPackage(whatsappPkg)
                    if (phoneDigits.length >= 8) {
                        putExtra("jid", "$phoneDigits@s.whatsapp.net")
                    }
                }
            }

            val launchIntent = if (whatsappPkg != null) {
                shareIntent.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            } else {
                Intent.createChooser(shareIntent, "Dërgo porosinë me foton VIN").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(launchIntent)
            whatsappPkg != null
        } else {
            if (whatsappPkg != null && phoneDigits.length >= 8) {
                val waUri = Uri.parse("https://api.whatsapp.com/send?phone=$phoneDigits&text=${Uri.encode(caption)}")
                val directIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
                    setPackage(whatsappPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(directIntent)
                true
            } else {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, caption)
                    if (whatsappPkg != null) {
                        setPackage(whatsappPkg)
                    }
                }
                val launchIntent = if (whatsappPkg != null) {
                    shareIntent.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                } else {
                    Intent.createChooser(shareIntent, "Dërgo porosinë te furnitori").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(launchIntent)
                whatsappPkg != null
            }
        }
    }

    fun shareExistingOrder(
        context: Context,
        workshopName: String,
        order: PurchaseOrder,
        supplier: Supplier?
    ): Result<Boolean> {
        val drafts = order.resolvedItems.map {
            OrderItemDraft(
                partId = it.partId,
                partName = it.partName,
                quantity = it.quantity,
                unitLabel = it.unitLabel,
                unitCostLek = it.unitCostLek
            )
        }
        return sharePurchaseOrderToWhatsApp(
            context = context,
            workshopName = workshopName,
            poCode = order.poCode,
            supplier = supplier,
            supplierNameFallback = order.supplierName,
            items = drafts,
            vin = order.vin,
            vinPhotoBase64 = order.vinPhotoBase64,
            clientCode = order.clientCode,
            vehiclePlate = order.vehiclePlate
        )
    }
}
