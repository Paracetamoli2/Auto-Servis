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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OrderStatus
import com.example.data.PurchaseOrder
import com.example.data.ReceiptImageUtils
import com.example.data.Supplier
import com.example.data.SupplierPayment
import com.example.data.effectiveSortTimeMs
import com.example.data.formatLek
import com.example.data.formatTimestampLabel
import com.example.ui.SupplierHistoryType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FilterPillChip
import com.example.ui.components.PaidStatusBadge
import com.example.ui.components.WorkshopCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.EmeraldContainer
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
import kotlinx.coroutines.withContext

sealed interface SupplierHistoryEntry {
    val sortKey: Long
    val itemKey: String

    data class PaymentEntry(val payment: SupplierPayment) : SupplierHistoryEntry {
        override val sortKey: Long = effectiveSortTimeMs(payment.createdAt, payment.dateBucket)
        override val itemKey: String = "hist_pay_${payment.id}"
    }

    data class OrderEntry(val order: PurchaseOrder) : SupplierHistoryEntry {
        override val sortKey: Long = effectiveSortTimeMs(order.createdAt, "")
        override val itemKey: String = "hist_po_${order.id}"
    }
}

fun LazyListScope.supplierHistorySection(
    suppliers: List<Supplier>,
    allOrders: List<PurchaseOrder>,
    allPayments: List<SupplierPayment>,
    partOptions: List<String>,
    typeFilter: SupplierHistoryType,
    supplierFilterId: String?,
    partFilterName: String?,
    onSelectType: (SupplierHistoryType) -> Unit,
    onSelectSupplier: (String?) -> Unit,
    onSelectPart: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onPaymentClick: (SupplierPayment) -> Unit
) {
    val orderCodeById = allOrders.associate { it.id to it.poCode }

    val filteredPayments = allPayments.filter { p ->
        val matchesType = typeFilter == SupplierHistoryType.ALL || typeFilter == SupplierHistoryType.PAYMENTS
        val matchesSupplier = supplierFilterId == null || p.supplierId == supplierFilterId
        val matchesPart = partFilterName == null ||
            p.relatedPartName.equals(partFilterName, ignoreCase = true)
        matchesType && matchesSupplier && matchesPart
    }

    val filteredOrders = allOrders.filter { o ->
        val matchesType = typeFilter == SupplierHistoryType.ALL || typeFilter == SupplierHistoryType.ORDERS
        val matchesSupplier = supplierFilterId == null || o.supplierId == supplierFilterId
        val matchesPart = partFilterName == null ||
            o.partName.equals(partFilterName, ignoreCase = true) ||
            o.resolvedItems.any { it.partName.equals(partFilterName, ignoreCase = true) }
        matchesType && matchesSupplier && matchesPart
    }

    val entries = buildList<SupplierHistoryEntry> {
        filteredPayments.forEach { add(SupplierHistoryEntry.PaymentEntry(it)) }
        filteredOrders.forEach { add(SupplierHistoryEntry.OrderEntry(it)) }
    }.sortedByDescending { it.sortKey }

    val hasActiveFilters = typeFilter != SupplierHistoryType.ALL ||
        supplierFilterId != null ||
        partFilterName != null

    item(key = "history_header_block") {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Historiku i furnitorëve",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )
            if (hasActiveFilters) {
                TextButton(
                    onClick = onClearFilters,
                    modifier = Modifier.testTag("clear_history_filters_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = ElectricBlueBright,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pastro", color = ElectricBlueBright, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SupplierHistoryType.entries.forEach { type ->
                FilterPillChip(
                    label = type.label,
                    selected = typeFilter == type,
                    onClick = { onSelectType(type) },
                    testTag = "history_type_${type.name.lowercase()}"
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val selectedSupplierName = suppliers.firstOrNull { it.id == supplierFilterId }?.name
            HistoryDropdownChip(
                label = selectedSupplierName ?: "Furnitori: Të gjithë",
                isActive = supplierFilterId != null,
                options = listOf(null to "Të gjithë furnitorët") + suppliers.map { it.id to it.name },
                onSelect = onSelectSupplier,
                modifier = Modifier
                    .weight(1f)
                    .testTag("history_supplier_filter")
            )
            HistoryDropdownChip(
                label = partFilterName ?: "Pjesa: Të gjitha",
                isActive = partFilterName != null,
                options = listOf(null to "Të gjitha pjesët") + partOptions.map { it to it },
                onSelect = onSelectPart,
                modifier = Modifier
                    .weight(1f)
                    .testTag("history_part_filter")
            )
        }
    }

    if (entries.isEmpty()) {
        item(key = "history_empty") {
            EmptyStateCard(
                title = "Asnjë regjistrim në historik",
                subtitle = "Ndryshoni filtrat ose regjistroni një pagesë / porosi të re te furnitorët."
            )
        }
    } else {
        items(entries, key = { it.itemKey }) { entry ->
            when (entry) {
                is SupplierHistoryEntry.PaymentEntry -> SupplierPaymentHistoryCard(
                    payment = entry.payment,
                    linkedPoCode = if (entry.payment.relatedOrderId.isNotBlank()) {
                        orderCodeById[entry.payment.relatedOrderId] ?: entry.payment.relatedOrderId.take(10)
                    } else null,
                    onClick = { onPaymentClick(entry.payment) }
                )

                is SupplierHistoryEntry.OrderEntry -> SupplierOrderHistoryCard(
                    order = entry.order
                )
            }
        }
    }
}

@Composable
internal fun HistoryDropdownChip(
    label: String,
    isActive: Boolean,
    options: List<Pair<String?, String>>,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val bg = if (isActive) InkPrimary else PureWhite
    val border = if (isActive) InkPrimary else StrongBorder
    val fg = if (isActive) PureWhite else InkSecondary

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(14.dp),
            color = bg,
            border = BorderStroke(1.dp, border),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = PureWhite
        ) {
            options.forEach { (value, display) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = display,
                            color = InkPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    }
                )
            }
        }
    }
}

@Composable
private fun SupplierPaymentHistoryCard(
    payment: SupplierPayment,
    linkedPoCode: String?,
    onClick: () -> Unit
) {
    val thumbBitmap by produceState<Bitmap?>(initialValue = null, key1 = payment.receiptBase64) {
        value = if (payment.hasReceipt) {
            withContext(Dispatchers.IO) {
                ReceiptImageUtils.decodeBase64ToBitmap(payment.receiptBase64)
            }
        } else null
    }

    WorkshopCard(
        onClick = onClick,
        modifier = Modifier.testTag("payment_history_card_${payment.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(EmeraldContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Pagesë",
                            tint = EmeraldGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = payment.supplierName,
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Pagesë · ${formatTimestampLabel(payment.createdAt, payment.dateBucket)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatLek(payment.amountLek),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = EmeraldGreen
                )
            }

            if (!linkedPoCode.isNullOrBlank() || payment.relatedPartName.isNotBlank() || payment.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!linkedPoCode.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ElectricBlueContainer)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = linkedPoCode,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ElectricBlueBright
                            )
                        }
                    }
                    if (payment.relatedPartName.isNotBlank()) {
                        Text(
                            text = "Pjesa: ${payment.relatedPartName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricBlueBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (payment.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = payment.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (payment.hasReceipt) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(SoftPillBg)
                            .border(1.dp, SubtleBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        val bmp = thumbBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Mandati i pagesës",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.ReceiptLong,
                                contentDescription = null,
                                tint = InkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Shiko mandatin",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = InkPrimary
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AttachFile,
                            contentDescription = null,
                            tint = InkMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Pa mandat · prek për të ngarkuar",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
                        )
                    }
                }
                PaidStatusBadge(label = "Paguar", isPositive = true)
            }
        }
    }
}

@Composable
private fun SupplierOrderHistoryCard(order: PurchaseOrder) {
    val isReceived = order.statusEnum == OrderStatus.RECEIVED
    WorkshopCard(
        borderColor = SubtleBorder,
        modifier = Modifier.testTag("order_history_card_${order.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (isReceived) ElectricBlueContainer else AmberGoldContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingCart,
                            contentDescription = "Porosi",
                            tint = if (isReceived) ElectricBlueBright else AmberGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = order.poCode,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = InkPrimary
                        )
                        Text(
                            text = order.supplierName,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = formatLek(order.totalCostLek),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            val itemsList = order.resolvedItems
            if (itemsList.size > 1) {
                Text(
                    text = "${itemsList.size} pjesë këmbimi:",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ElectricBlueBright
                )
                itemsList.forEach { item ->
                    Text(
                        text = "• ${item.quantity} ${item.unitLabel} · ${item.partName} (${formatLek(item.subtotalLek)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkPrimary
                    )
                }
            } else {
                Text(
                    text = "${order.quantity} ${order.unitLabel} · ${order.partName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkPrimary
                )
            }
            if (order.clientCode.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(ElectricBlueContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = buildString {
                            append("Kodi: ${order.clientCode}")
                            if (order.vehiclePlate.isNotBlank()) append(" · ${order.vehiclePlate}")
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        color = ElectricBlueBright
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isReceived) {
                        "Porositur: ${formatTimestampLabel(order.createdAt)} · Pranuar: ${formatTimestampLabel(order.updatedAt)}"
                    } else {
                        "Porositur: ${formatTimestampLabel(order.createdAt)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                PaidStatusBadge(
                    label = order.statusEnum.label,
                    isPositive = isReceived
                )
            }
        }
    }
}
