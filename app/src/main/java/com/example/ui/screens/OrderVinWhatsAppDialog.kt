package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PurchaseOrder
import com.example.data.ReceiptImageUtils
import com.example.data.Supplier
import com.example.ui.components.FilterPillChip
import com.example.ui.theme.CoralRed
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftPillBg
import com.example.ui.theme.StrongBorder
import com.example.ui.theme.SubtleBorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Reusable VIN entry, live camera scanner trigger, and Camera/Gallery VIN photo attachment card.
 * Automatically runs on-device ML Kit OCR on the selected photo to suggest/fill the VIN text.
 */
@Composable
internal fun VinPhotoAndScanCard(
    vin: String,
    onVinChange: (String) -> Unit,
    vinPhotoBase64: String,
    onVinPhotoChange: (String) -> Unit,
    isCompressing: Boolean,
    onCompressingChange: (Boolean) -> Unit,
    onScanVinClick: () -> Unit,
    onError: (String?) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isOcrRunning by remember { mutableStateOf(false) }
    var vinCandidates by remember { mutableStateOf<List<String>>(emptyList()) }
    var statusText by remember { mutableStateOf<String?>(null) }

    val previewBitmap by produceState<Bitmap?>(initialValue = null, key1 = vinPhotoBase64) {
        value = if (vinPhotoBase64.isNotBlank()) {
            withContext(Dispatchers.IO) {
                ReceiptImageUtils.decodeBase64ToBitmap(vinPhotoBase64)
            }
        } else null
    }

    val photoHelper = rememberReceiptPhotoHelper(
        context = context,
        onCompressingChange = onCompressingChange,
        onResult = { res ->
            res.onSuccess { encoded ->
                onVinPhotoChange(encoded)
                onError(null)
                vinCandidates = emptyList()
                statusText = null
                isOcrRunning = true
                scope.launch {
                    val bmp = withContext(Dispatchers.IO) {
                        ReceiptImageUtils.decodeBase64ToBitmap(encoded)
                    }
                    if (bmp != null) {
                        val ocrRes = VinExtractor.recognizeFromBitmap(bmp)
                        ocrRes.onSuccess { list ->
                            when {
                                list.isEmpty() -> {
                                    statusText = "Fotoja u ruajt. Nuk u lexua tekst VIN automatik — mund ta shkruani ose skanoni."
                                }
                                list.size == 1 -> {
                                    onVinChange(list.first().uppercase().take(30))
                                    statusText = "VIN u lexua automatikisht nga fotoja."
                                }
                                else -> {
                                    onVinChange(list.first().uppercase().take(30))
                                    vinCandidates = list
                                    statusText = "U gjetën disa kode — zgjidhni të saktin:"
                                }
                            }
                        }.onFailure {
                            statusText = "Fotoja u ruajt dhe është gati për WhatsApp."
                        }
                    }
                    isOcrRunning = false
                }
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Fotoja e VIN nuk u ngarkua dot.")
            }
        }
    )

    val isBusy = isCompressing || isOcrRunning

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SoftPillBg.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "VIN · skanim ose foto për furnitorin",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary
            )
            OutlinedTextField(
                value = vin,
                onValueChange = {
                    onVinChange(it.uppercase().take(30))
                    statusText = null
                },
                label = { Text("Numri VIN") },
                placeholder = { Text("p.sh. WVWZZZ1KZ...", color = InkMuted) },
                singleLine = true,
                trailingIcon = {
                    IconButton(
                        onClick = onScanVinClick,
                        modifier = Modifier.testTag("${tagPrefix}_vin_scan_icon_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DocumentScanner,
                            contentDescription = "Skano VIN me kamerë",
                            tint = ElectricBlueBright
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PureWhite,
                    unfocusedContainerColor = PureWhite,
                    focusedBorderColor = InkPrimary,
                    unfocusedBorderColor = SubtleBorder,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_vin_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onScanVinClick,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ElectricBlueBright.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ElectricBlueContainer.copy(alpha = 0.55f),
                        contentColor = ElectricBlueBright
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}_vin_scan_button")
                ) {
                    Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Skano", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { photoHelper.onCaptureCamera() },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, StrongBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = PureWhite,
                        contentColor = InkPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}_vin_camera_button")
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Foto", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { photoHelper.onPickGallery() },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, StrongBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = PureWhite,
                        contentColor = InkPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}_vin_gallery_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Galeria", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
            if (isBusy) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ElectricBlueBright
                    )
                    Text(
                        text = if (isOcrRunning) "Po lexohet VIN nga fotoja..." else "Po përgatitet fotoja e VIN...",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }
            statusText?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (vin.isNotBlank()) EmeraldGreen else InkSecondary
                )
            }
            if (vinCandidates.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    vinCandidates.forEach { candidate ->
                        FilterPillChip(
                            label = candidate,
                            selected = vin == candidate,
                            onClick = { onVinChange(candidate) }
                        )
                    }
                }
            }
            if (vinPhotoBase64.isNotBlank()) {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Fotoja e VIN e bashkëngjitur",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, SubtleBorder, RoundedCornerShape(12.dp))
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Foto VIN gati për WhatsApp",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = EmeraldGreen
                    )
                    TextButton(
                        onClick = {
                            onVinPhotoChange("")
                            statusText = null
                            vinCandidates = emptyList()
                        },
                        modifier = Modifier.testTag("${tagPrefix}_vin_remove_photo_button")
                    ) {
                        Text("Hiq foton", color = CoralRed)
                    }
                }
            }
        }
    }
}

/**
 * Dialog for attaching/scanning a VIN photo on an existing pending purchase order
 * and saving or sending it directly to the supplier on WhatsApp.
 */
@Composable
fun OrderVinWhatsAppDialog(
    order: PurchaseOrder,
    supplier: Supplier?,
    scannedVin: String? = null,
    onVinConsumed: () -> Unit = {},
    onScanVinClick: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (vin: String, vinPhotoBase64: String, sendToWhatsApp: Boolean) -> Unit
) {
    var vinInput by remember(order.id) { mutableStateOf(order.vin) }
    var vinPhotoBase64 by remember(order.id) { mutableStateOf(order.vinPhotoBase64) }
    var isCompressing by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(scannedVin) {
        if (!scannedVin.isNullOrBlank()) {
            vinInput = scannedVin.trim().uppercase().take(30)
            errorText = null
            onVinConsumed()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text(
                    text = "Dërgo te furnitori",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary
                )
                Text(
                    text = buildString {
                        append(order.poCode)
                        append(" · ")
                        append(supplier?.name ?: order.supplierName)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ElectricBlueContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (order.clientCode.isNotBlank() || order.vehiclePlate.isNotBlank()) {
                            Text(
                                text = listOf(
                                    order.clientCode.takeIf { it.isNotBlank() }?.let { "Kodi: $it" },
                                    order.vehiclePlate.takeIf { it.isNotBlank() }
                                ).filterNotNull().joinToString(" · "),
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = ElectricBlueBright
                            )
                        }
                        order.resolvedItems.forEach { item ->
                            Text(
                                text = "• ${item.quantity} ${item.unitLabel} · ${item.partName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!supplier?.phone.isNullOrBlank()) {
                            Text(
                                text = "WhatsApp furnitori: ${supplier?.phone}",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                        } else {
                            Text(
                                text = "Shënim: Furnitori nuk ka numër telefoni të ruajtur — do të hapet zgjedhja e kontaktit.",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted
                            )
                        }
                    }
                }

                VinPhotoAndScanCard(
                    vin = vinInput,
                    onVinChange = { vinInput = it },
                    vinPhotoBase64 = vinPhotoBase64,
                    onVinPhotoChange = { vinPhotoBase64 = it },
                    isCompressing = isCompressing,
                    onCompressingChange = { isCompressing = it },
                    onScanVinClick = onScanVinClick,
                    onError = { errorText = it },
                    tagPrefix = "existing_order"
                )

                Button(
                    onClick = { onSave(vinInput.trim().uppercase().take(30), vinPhotoBase64, true) },
                    enabled = !isCompressing,
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldGreen,
                        contentColor = PureWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("existing_order_send_whatsapp_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (vinPhotoBase64.isNotBlank()) {
                            "Ruaj & WhatsApp (me foto VIN)"
                        } else {
                            "Ruaj & Dërgo në WhatsApp"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (errorText != null) {
                    HorizontalDivider(color = SubtleBorder)
                    Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = CoralRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(vinInput.trim().uppercase().take(30), vinPhotoBase64, false) },
                enabled = !isCompressing,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                modifier = Modifier.testTag("existing_order_save_vin_button")
            ) {
                Text("Ruaj VIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Mbyll", color = InkSecondary)
            }
        }
    )
}
