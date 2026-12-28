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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.example.data.InventoryPart
import com.example.data.OrderItemDraft
import com.example.data.PartCategory
import com.example.data.PurchaseOrder
import com.example.data.ReceiptImageUtils
import com.example.data.Supplier
import com.example.data.formatLek
import com.example.ui.components.FilterPillChip
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralRed
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftPillBg
import com.example.ui.theme.StrongBorder
import com.example.ui.theme.SubtleBorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun WorkshopField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    placeholder: String? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = InkMuted) } },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = SoftPillBg,
            unfocusedContainerColor = SoftPillBg,
            focusedBorderColor = InkPrimary,
            unfocusedBorderColor = SubtleBorder,
            focusedTextColor = InkPrimary,
            unfocusedTextColor = InkPrimary,
            focusedLabelColor = InkPrimary,
            unfocusedLabelColor = InkSecondary
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun PartEditorDialog(
    existingPart: InventoryPart?,
    prefilledOemCode: String? = null,
    onScanOemClick: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        desc: String,
        oem: String,
        category: PartCategory,
        unitLabel: String,
        qty: Long,
        minQty: Long,
        unitPrice: Long
    ) -> Unit,
    onDelete: ((InventoryPart) -> Unit)? = null
) {
    var name by remember(existingPart?.id) { mutableStateOf(existingPart?.name ?: "") }
    var desc by remember(existingPart?.id) { mutableStateOf(existingPart?.description ?: "") }
    var oem by remember(existingPart?.id, prefilledOemCode) {
        mutableStateOf(prefilledOemCode ?: existingPart?.oemCode ?: "")
    }
    var category by remember(existingPart?.id) { mutableStateOf(existingPart?.categoryEnum ?: PartCategory.FILTRA) }
    var unitLabel by remember(existingPart?.id) { mutableStateOf(existingPart?.unitLabel ?: "copë") }
    var qtyText by remember(existingPart?.id) { mutableStateOf(existingPart?.quantity?.toString() ?: "0") }
    var minQtyText by remember(existingPart?.id) { mutableStateOf(existingPart?.minQuantity?.toString() ?: "5") }
    var priceText by remember(existingPart?.id) { mutableStateOf(existingPart?.unitPriceLek?.toString() ?: "0") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                if (existingPart == null) "Shto pjesë" else "Edito pjesën",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WorkshopField(name, { name = it }, "Emri i pjesës", modifier = Modifier.testTag("part_name_input"))
                WorkshopField(desc, { desc = it }, "Përshkrimi (opsional)")
                WorkshopField(
                    value = oem,
                    onValueChange = { oem = it.uppercase() },
                    label = "Kodi OEM / Barkod",
                    modifier = Modifier.testTag("part_oem_input"),
                    trailingIcon = onScanOemClick?.let { scan ->
                        {
                            IconButton(
                                onClick = scan,
                                modifier = Modifier.testTag("scan_oem_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QrCodeScanner,
                                    contentDescription = "Skano barkodin OEM",
                                    tint = InkPrimary
                                )
                            }
                        }
                    }
                )

                Text("Kategoria", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PartCategory.entries.forEach { cat ->
                        FilterPillChip(
                            label = cat.label,
                            selected = category == cat,
                            onClick = { category = cat }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkshopField(qtyText, { qtyText = it.filter(Char::isDigit) }, "Sasia", Modifier.weight(1f), KeyboardType.Number)
                    WorkshopField(minQtyText, { minQtyText = it.filter(Char::isDigit) }, "Minimumi", Modifier.weight(1f), KeyboardType.Number)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkshopField(unitLabel, { unitLabel = it }, "Njësia", Modifier.weight(1f), placeholder = "copë")
                    WorkshopField(priceText, { priceText = it.filter(Char::isDigit) }, "Çmimi (L)", Modifier.weight(1.3f), KeyboardType.Number)
                }

                if (errorText != null) {
                    Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = CoralRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyText.toLongOrNull() ?: -1L
                    val minQty = minQtyText.toLongOrNull() ?: -1L
                    val price = priceText.toLongOrNull() ?: -1L
                    when {
                        name.trim().isEmpty() -> errorText = "Emri i pjesës është i detyrueshëm."
                        oem.trim().isEmpty() -> errorText = "Kodi OEM është i detyrueshëm."
                        qty < 0L || minQty < 0L || price < 0L -> errorText = "Kontrolloni numrat e futur."
                        else -> onSave(existingPart?.id, name, desc, oem, category, unitLabel, qty, minQty, price)
                    }
                },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                modifier = Modifier.testTag("part_save_button")
            ) {
                Text("Ruaj")
            }
        },
        dismissButton = {
            Row {
                if (existingPart != null && onDelete != null) {
                    TextButton(onClick = { onDelete(existingPart) }) {
                        Text("Fshi", color = CoralRed)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Anulo", color = InkSecondary) }
            }
        }
    )
}

private data class PartSuggestion(
    val partId: String,
    val name: String,
    val subtitle: String,
    val unitLabel: String,
    val unitCostLek: Long,
    val isSavedInInventory: Boolean
)

@Composable
fun CreateOrderDialog(
    part: InventoryPart?,
    inventory: List<InventoryPart> = emptyList(),
    orderHistory: List<PurchaseOrder> = emptyList(),
    suppliers: List<Supplier>,
    scannedVin: String? = null,
    onVinConsumed: () -> Unit = {},
    onScanVinClick: () -> Unit = {},
    onDismiss: () -> Unit,
    onSubmit: (
        items: List<OrderItemDraft>,
        supplier: Supplier,
        vin: String,
        vinPhotoBase64: String,
        sendToWhatsApp: Boolean
    ) -> Unit
) {
    val density = LocalDensity.current

    // Merge inventory parts + unique past ordered part names into suggestions
    val allSuggestions = remember(inventory, orderHistory) {
        val seenNames = mutableSetOf<String>()
        buildList {
            inventory.forEach { inv ->
                val key = inv.name.trim().lowercase()
                if (key.isNotEmpty() && seenNames.add(key)) {
                    add(
                        PartSuggestion(
                            partId = inv.id,
                            name = inv.name.trim(),
                            subtitle = "${inv.oemCode} · Stoku: ${inv.quantity} ${inv.unitLabel} · ${formatLek(inv.unitPriceLek)}",
                            unitLabel = inv.unitLabel.ifBlank { "copë" },
                            unitCostLek = inv.unitPriceLek,
                            isSavedInInventory = true
                        )
                    )
                }
            }
            orderHistory.forEach { po ->
                po.resolvedItems.forEach { item ->
                    val key = item.partName.trim().lowercase()
                    if (key.isNotEmpty() && seenNames.add(key)) {
                        add(
                            PartSuggestion(
                                partId = item.partId,
                                name = item.partName.trim(),
                                subtitle = "Nga porosia e mëparshme · ${item.unitLabel} · ${formatLek(item.unitCostLek)}",
                                unitLabel = item.unitLabel.ifBlank { "copë" },
                                unitCostLek = item.unitCostLek,
                                isSavedInInventory = false
                            )
                        )
                    }
                }
            }
        }.sortedBy { it.name.lowercase() }
    }

    var selectedSupplier by remember(suppliers) { mutableStateOf(suppliers.firstOrNull()) }

    val orderItems = remember(part?.id) {
        mutableStateListOf<OrderItemDraft>().apply {
            if (part != null) {
                add(
                    OrderItemDraft(
                        partId = part.id,
                        partName = part.name,
                        quantity = 1L,
                        unitLabel = part.unitLabel.ifBlank { "copë" },
                        unitCostLek = part.unitPriceLek
                    )
                )
            }
        }
    }

    // Current draft input fields
    var partNameInput by remember { mutableStateOf("") }
    var matchedPartId by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var unitLabelInput by remember { mutableStateOf("copë") }
    var unitCostText by remember { mutableStateOf("0") }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var fieldWidthPx by remember { mutableIntStateOf(0) }
    var vinInput by remember { mutableStateOf("") }
    var vinPhotoBase64 by remember { mutableStateOf("") }
    var isCompressingVin by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(scannedVin) {
        if (!scannedVin.isNullOrBlank()) {
            vinInput = scannedVin.trim().uppercase().take(30)
            errorText = null
            onVinConsumed()
        }
    }

    val filteredSuggestions = remember(partNameInput, allSuggestions) {
        val q = partNameInput.trim().lowercase()
        if (q.isEmpty()) allSuggestions
        else allSuggestions.filter {
            it.name.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
        }
    }

    val exactInventoryMatch = remember(partNameInput, inventory) {
        val clean = partNameInput.trim()
        if (clean.isEmpty()) null
        else inventory.firstOrNull { it.name.equals(clean, ignoreCase = true) }
    }

    val isTypingNewPart = partNameInput.trim().isNotEmpty() && exactInventoryMatch == null

    fun addOrMergeItem(draft: OrderItemDraft) {
        val existingIdx = orderItems.indexOfFirst {
            it.partName.equals(draft.partName, ignoreCase = true)
        }
        if (existingIdx >= 0) {
            val current = orderItems[existingIdx]
            orderItems[existingIdx] = current.copy(
                quantity = (current.quantity + draft.quantity).coerceAtMost(100_000L),
                unitCostLek = if (draft.unitCostLek > 0L) draft.unitCostLek else current.unitCostLek,
                unitLabel = draft.unitLabel.ifBlank { current.unitLabel },
                partId = current.partId.ifBlank { draft.partId }
            )
        } else {
            orderItems.add(draft)
        }
    }

    fun tryAppendCurrentInput(): Boolean {
        val cleanName = partNameInput.trim()
        val qty = qtyText.toLongOrNull() ?: 0L
        val unitCost = unitCostText.toLongOrNull() ?: -1L
        val unit = unitLabelInput.trim().lowercase().ifEmpty { "copë" }
        return when {
            cleanName.isEmpty() -> {
                errorText = "Shkruani ose zgjidhni emrin e pjesës."
                false
            }
            qty < 1L -> {
                errorText = "Sasia duhet të jetë të paktën 1."
                false
            }
            unitCost < 0L -> {
                errorText = "Çmimi për njësi nuk është i vlefshëm."
                false
            }
            else -> {
                val resolvedId = matchedPartId.ifBlank { exactInventoryMatch?.id ?: "" }
                addOrMergeItem(
                    OrderItemDraft(
                        partId = resolvedId,
                        partName = cleanName,
                        quantity = qty,
                        unitLabel = unit,
                        unitCostLek = unitCost
                    )
                )
                partNameInput = ""
                matchedPartId = ""
                qtyText = "1"
                unitLabelInput = "copë"
                unitCostText = "0"
                dropdownExpanded = false
                errorText = null
                true
            }
        }
    }

    val totalOrderLek = orderItems.sumOf { it.subtotalLek }
    val draftQty = qtyText.toLongOrNull() ?: 0L
    val draftUnitCost = unitCostText.toLongOrNull() ?: 0L
    val draftSubtotal = if (partNameInput.trim().isNotEmpty() && draftQty > 0L) draftQty * draftUnitCost else 0L
    val canSubmit = suppliers.isNotEmpty() && !isCompressingVin && (orderItems.isNotEmpty() || partNameInput.trim().isNotEmpty())

    fun submitOrder(sendToWhatsApp: Boolean) {
        val sup = selectedSupplier
        if (sup == null) {
            errorText = "Zgjidhni një furnitor."
            return
        }
        if (isCompressingVin) {
            errorText = "Prisni sa të përfundojë ngarkimi i fotos së VIN."
            return
        }
        // Auto-add any typed item in progress before submitting
        if (partNameInput.trim().isNotEmpty()) {
            val added = tryAppendCurrentInput()
            if (!added) return
        }
        if (orderItems.isEmpty()) {
            errorText = "Shtoni të paktën një pjesë në porosi."
        } else {
            onSubmit(
                orderItems.toList(),
                sup,
                vinInput.trim().uppercase().take(30),
                vinPhotoBase64,
                sendToWhatsApp
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text("Krijo porosi", style = MaterialTheme.typography.headlineSmall, color = InkPrimary)
                Text(
                    "Shtoni 1 ose më shumë pjesë këmbimi",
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
                if (suppliers.isEmpty()) {
                    Text("Shtoni së pari një furnitor me butonin \"+\" te Detyrime.", color = AmberGold)
                } else {
                    Text("Furnitori", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suppliers.forEach { sup ->
                            FilterPillChip(
                                label = sup.name,
                                selected = selectedSupplier?.id == sup.id,
                                onClick = { selectedSupplier = sup }
                            )
                        }
                    }

                    // Draft item builder box
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SoftPillBg.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Zgjidh ose shkruaj pjesë",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = InkPrimary
                            )

                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = partNameInput,
                                    onValueChange = { next ->
                                        partNameInput = next
                                        val match = inventory.firstOrNull { it.name.equals(next.trim(), ignoreCase = true) }
                                        matchedPartId = match?.id ?: ""
                                        if (match != null) {
                                            unitLabelInput = match.unitLabel.ifBlank { "copë" }
                                            if (unitCostText == "0" || unitCostText.isBlank()) {
                                                unitCostText = match.unitPriceLek.toString()
                                            }
                                        }
                                        dropdownExpanded = true
                                        errorText = null
                                    },
                                    label = { Text("Emri i pjesës") },
                                    placeholder = { Text("p.sh. Bujina NGK, Filtër vaji...", color = InkMuted) },
                                    singleLine = true,
                                    trailingIcon = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (partNameInput.isNotEmpty()) {
                                                IconButton(
                                                    onClick = {
                                                        partNameInput = ""
                                                        matchedPartId = ""
                                                        unitCostText = "0"
                                                        dropdownExpanded = true
                                                    },
                                                    modifier = Modifier.testTag("order_clear_part_input")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Close,
                                                        contentDescription = "Pastro emrin",
                                                        tint = InkMuted,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { dropdownExpanded = !dropdownExpanded },
                                                modifier = Modifier.testTag("order_part_dropdown_toggle")
                                            ) {
                                                Icon(
                                                    imageVector = if (dropdownExpanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
                                                    contentDescription = "Shfaq sugjerimet",
                                                    tint = InkPrimary
                                                )
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = PureWhite,
                                        unfocusedContainerColor = PureWhite,
                                        focusedBorderColor = InkPrimary,
                                        unfocusedBorderColor = SubtleBorder,
                                        focusedTextColor = InkPrimary,
                                        unfocusedTextColor = InkPrimary,
                                        focusedLabelColor = InkPrimary,
                                        unfocusedLabelColor = InkSecondary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onGloballyPositioned { fieldWidthPx = it.size.width }
                                        .onFocusChanged { focusState ->
                                            if (focusState.isFocused && allSuggestions.isNotEmpty()) {
                                                dropdownExpanded = true
                                            }
                                        }
                                        .testTag("order_part_name_input")
                                )

                                DropdownMenu(
                                    expanded = dropdownExpanded && filteredSuggestions.isNotEmpty(),
                                    onDismissRequest = { dropdownExpanded = false },
                                    properties = PopupProperties(focusable = false),
                                    containerColor = PureWhite,
                                    modifier = Modifier
                                        .then(
                                            if (fieldWidthPx > 0) {
                                                Modifier.width(with(density) { fieldWidthPx.toDp() })
                                            } else {
                                                Modifier.fillMaxWidth(0.85f)
                                            }
                                        )
                                        .heightIn(max = 220.dp)
                                ) {
                                    filteredSuggestions.take(15).forEach { suggestion ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(
                                                        text = suggestion.name,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        color = InkPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = suggestion.subtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = InkSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            },
                                            onClick = {
                                                partNameInput = suggestion.name
                                                matchedPartId = suggestion.partId
                                                unitLabelInput = suggestion.unitLabel
                                                unitCostText = suggestion.unitCostLek.toString()
                                                dropdownExpanded = false
                                                errorText = null
                                            }
                                        )
                                    }
                                }
                            }

                            if (isTypingNewPart) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ElectricBlueContainer)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "Pjesë e re · do të ruhet për sugjerimet e ardhshme",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = ElectricBlueBright
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = qtyText,
                                    onValueChange = { qtyText = it.filter(Char::isDigit) },
                                    label = { Text("Sasia") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                                        .weight(0.9f)
                                        .testTag("order_qty_input")
                                )
                                OutlinedTextField(
                                    value = unitLabelInput,
                                    onValueChange = { unitLabelInput = it },
                                    label = { Text("Njësia") },
                                    placeholder = { Text("copë", color = InkMuted) },
                                    singleLine = true,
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
                                        .weight(0.9f)
                                        .testTag("order_unit_input")
                                )
                                OutlinedTextField(
                                    value = unitCostText,
                                    onValueChange = { unitCostText = it.filter(Char::isDigit) },
                                    label = { Text("Çmimi (L)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                                        .weight(1.2f)
                                        .testTag("order_cost_input")
                                )
                            }

                            OutlinedButton(
                                onClick = { tryAppendCurrentInput() },
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, InkPrimary),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = PureWhite,
                                    contentColor = InkPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("order_add_item_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (draftSubtotal > 0L) {
                                        "Shto në porosi (${formatLek(draftSubtotal)})"
                                    } else {
                                        "Shto pjesë në porosi"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    // List of parts currently in this order
                    if (orderItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pjesët në porosi (${orderItems.size})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = InkPrimary
                            )
                            Text(
                                text = "Totali: ${formatLek(totalOrderLek)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            orderItems.forEachIndexed { idx, item ->
                                val isNewItem = inventory.none { it.name.equals(item.partName, ignoreCase = true) }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = PureWhite,
                                    border = BorderStroke(1.dp, SubtleBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = item.partName,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = InkPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (isNewItem) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(ElectricBlueContainer)
                                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    ) {
                                                        Text(
                                                            text = "E re",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = ElectricBlueBright
                                                        )
                                                    }
                                                }
                                            }
                                            IconButton(
                                                onClick = { orderItems.removeAt(idx) },
                                                modifier = Modifier.testTag("order_remove_item_$idx")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Hiq ${item.partName}",
                                                    tint = CoralRed,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = {
                                                        if (item.quantity > 1L) {
                                                            orderItems[idx] = item.copy(quantity = item.quantity - 1L)
                                                        }
                                                    },
                                                    enabled = item.quantity > 1L
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Remove,
                                                        contentDescription = "Zbrit sasinë",
                                                        tint = if (item.quantity > 1L) InkPrimary else InkMuted,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "${item.quantity} ${item.unitLabel}",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = InkPrimary
                                                )
                                                IconButton(
                                                    onClick = {
                                                        orderItems[idx] = item.copy(quantity = (item.quantity + 1L).coerceAtMost(100_000L))
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Add,
                                                        contentDescription = "Shto sasinë",
                                                        tint = InkPrimary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = formatLek(item.subtotalLek),
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = InkPrimary,
                                                modifier = Modifier.padding(end = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (partNameInput.isBlank()) {
                        Text(
                            text = "Shkruani ose zgjidhni të paktën 1 pjesë për të krijuar porosinë.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
                        )
                    }

                    // Optional VIN scan & photo attachment card
                    VinPhotoAndScanCard(
                        vin = vinInput,
                        onVinChange = { vinInput = it },
                        vinPhotoBase64 = vinPhotoBase64,
                        onVinPhotoChange = { vinPhotoBase64 = it },
                        isCompressing = isCompressingVin,
                        onCompressingChange = { isCompressingVin = it },
                        onScanVinClick = onScanVinClick,
                        onError = { errorText = it },
                        tagPrefix = "order"
                    )

                    Button(
                        onClick = { submitOrder(sendToWhatsApp = true) },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldGreen,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("order_confirm_whatsapp_button")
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
                                "Ruaj & WhatsApp"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                if (errorText != null) {
                    HorizontalDivider(color = SubtleBorder)
                    Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = CoralRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submitOrder(sendToWhatsApp = false) },
                enabled = canSubmit,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                modifier = Modifier.testTag("order_confirm_button")
            ) {
                val count = orderItems.size + if (partNameInput.trim().isNotEmpty()) 1 else 0
                Text(if (count > 1) "Krijo porosi ($count)" else "Krijo porosi")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anulo", color = InkSecondary) }
        }
    )
}

@Composable
fun PaymentDialog(
    title: String,
    partyName: String,
    currentDebtLek: Long,
    onDismiss: () -> Unit,
    onConfirm: (amountLek: Long, note: String) -> Unit
) {
    var amountText by remember { mutableStateOf(currentDebtLek.toString()) }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title, style = MaterialTheme.typography.headlineSmall, color = InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(partyName, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                Text("Detyrimi aktual: ${formatLek(currentDebtLek)}", style = MaterialTheme.typography.bodyMedium, color = AmberGold)
                WorkshopField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = "Shuma e pagesës (L)",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.testTag("payment_amount_input")
                )
                WorkshopField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Shënim (opsional)",
                    placeholder = "p.sh. Cash / Transfertë bankare",
                    modifier = Modifier.testTag("payment_note_input")
                )
                OutlinedButton(
                    onClick = { amountText = currentDebtLek.toString() },
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, StrongBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Shlyej të plotë (${formatLek(currentDebtLek)})", color = InkPrimary)
                }
                if (errorText != null) {
                    Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = CoralRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    if (amount in 1L..currentDebtLek) onConfirm(amount, note.trim())
                    else errorText = "Vendosni një shumë midis 1 dhe ${formatLek(currentDebtLek)}."
                },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                modifier = Modifier.testTag("payment_confirm_button")
            ) {
                Text("Regjistro pagesën")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anulo", color = InkSecondary) }
        }
    )
}

@Composable
fun AddPartyDialog(
    isSupplier: Boolean,
    onDismiss: () -> Unit,
    onSaveSupplier: (name: String, phone: String, city: String, debt: Long) -> Unit,
    onSaveClient: (name: String, vehicleInfo: String, debt: Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var field2 by remember { mutableStateOf("") }
    var field3 by remember { mutableStateOf("") }
    var debtText by remember { mutableStateOf("0") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                if (isSupplier) "Shto furnitor" else "Shto klient",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WorkshopField(name, { name = it }, "Emri")
                if (isSupplier) {
                    WorkshopField(field2, { field2 = it }, "Telefoni", keyboardType = KeyboardType.Phone)
                    WorkshopField(field3, { field3 = it }, "Qyteti")
                } else {
                    WorkshopField(field2, { field2 = it }, "Mjeti / Targa (p.sh. VW Golf · AA 111 BB)")
                }
                WorkshopField(debtText, { debtText = it.filter(Char::isDigit) }, "Detyrimi fillestar (L)", keyboardType = KeyboardType.Number)
                if (errorText != null) {
                    Text(errorText ?: "", style = MaterialTheme.typography.bodySmall, color = CoralRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val debt = debtText.toLongOrNull() ?: 0L
                    if (name.trim().isEmpty()) {
                        errorText = "Emri është i detyrueshëm."
                    } else if (isSupplier) {
                        onSaveSupplier(name, field2, field3, debt)
                    } else {
                        onSaveClient(name, field2, debt)
                    }
                },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite)
            ) {
                Text("Ruaj")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anulo", color = InkSecondary) }
        }
    )
}
