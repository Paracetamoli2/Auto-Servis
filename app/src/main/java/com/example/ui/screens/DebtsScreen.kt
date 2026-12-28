package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Client
import com.example.data.ClientPayment
import com.example.data.OrderStatus
import com.example.data.PurchaseOrder
import com.example.data.Supplier
import com.example.data.SupplierPayment
import com.example.data.WorkshopSnapshot
import com.example.data.effectiveSortTimeMs
import com.example.data.formatLek
import com.example.data.formatTimestampLabel
import com.example.ui.DebtsSegment
import com.example.ui.SupplierHistoryType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaidStatusBadge
import com.example.ui.components.PearlGlassCard
import com.example.ui.components.TopBrandBar
import com.example.ui.components.WorkshopCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralRed
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftPillBg
import com.example.ui.theme.SubtleBorder

@Composable
fun DebtsScreen(
    snapshot: WorkshopSnapshot,
    selectedSegment: DebtsSegment,
    historyTypeFilter: SupplierHistoryType,
    historySupplierFilterId: String?,
    historyPartFilterName: String?,
    clientPaymentFilterId: String?,
    onSelectSegment: (DebtsSegment) -> Unit,
    onSelectHistoryType: (SupplierHistoryType) -> Unit,
    onSelectHistorySupplier: (String?) -> Unit,
    onSelectHistoryPart: (String?) -> Unit,
    onClearHistoryFilters: () -> Unit,
    onSelectClientPaymentFilter: (String?) -> Unit,
    onPaySupplierClick: (Supplier) -> Unit,
    onPayOrderClick: (PurchaseOrder, Supplier) -> Unit,
    onPayClientClick: (Client) -> Unit,
    onAddSupplierClick: () -> Unit,
    onAddOrderClick: () -> Unit,
    onAddClientClick: () -> Unit,
    onDeleteSupplierClick: (Supplier) -> Unit,
    onDeleteClientClick: (Client) -> Unit,
    onReceiveOrderClick: (PurchaseOrder) -> Unit,
    onShareOrderWhatsAppClick: (PurchaseOrder, Supplier?) -> Unit,
    onDeleteOrderClick: (PurchaseOrder) -> Unit,
    onPaymentHistoryClick: (SupplierPayment) -> Unit,
    onDeleteClientPaymentClick: (ClientPayment) -> Unit,
    onBellClick: () -> Unit,
    onAvatarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalSupplierDebt = snapshot.suppliers.sumOf { it.debtLek }
    val totalClientDebt = snapshot.clients.sumOf { it.debtLek }
    val lowStockCount = snapshot.inventory.count { it.belowMinimum }
    val pendingOrders = snapshot.purchaseOrders.filter { it.statusEnum == OrderStatus.PENDING }
    val supplierById = remember(snapshot.suppliers) { snapshot.suppliers.associateBy { it.id } }

    val partOptions = remember(snapshot.inventory, snapshot.purchaseOrders, snapshot.supplierPayments) {
        buildSet {
            snapshot.inventory.forEach { if (it.name.isNotBlank()) add(it.name) }
            snapshot.purchaseOrders.forEach { po ->
                po.resolvedItems.forEach { item ->
                    if (item.partName.isNotBlank()) add(item.partName)
                }
            }
            snapshot.supplierPayments.forEach { if (it.relatedPartName.isNotBlank()) add(it.relatedPartName) }
        }.sortedBy { it.lowercase() }
    }

    val filteredClientPayments = remember(snapshot.clientPayments, clientPaymentFilterId) {
        snapshot.clientPayments.filter { cp ->
            clientPaymentFilterId == null || cp.clientId == clientPaymentFilterId
        }.sortedByDescending { effectiveSortTimeMs(it.createdAt, it.dateBucket) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("debts_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "top_bar") {
            TopBrandBar(
                title = "Detyrimet",
                hasAlertDot = lowStockCount > 0,
                onBellClick = onBellClick,
                onAvatarClick = onAvatarClick
            )
        }

        item(key = "segment_row") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DebtsSegmentedToggle(
                    selected = selectedSegment,
                    onSelect = onSelectSegment,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(InkPrimary)
                        .clickable {
                            if (selectedSegment == DebtsSegment.SUPPLIERS) onAddSupplierClick()
                            else onAddClientClick()
                        }
                        .testTag("add_party_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = if (selectedSegment == DebtsSegment.SUPPLIERS) {
                            "Shto furnitor"
                        } else {
                            "Shto klient"
                        },
                        tint = PureWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        item(key = "hero_total") {
            val isSuppliers = selectedSegment == DebtsSegment.SUPPLIERS
            val totalValue = if (isSuppliers) totalSupplierDebt else totalClientDebt
            val subtitle = if (isSuppliers) "Servisi u detyrohet furnitorëve" else "Klientët i detyrohen servisit"
            val countLabel = if (isSuppliers) {
                "${snapshot.suppliers.count { it.debtLek > 0L }} furnitorë aktivë · ${pendingOrders.size} porosi në pritje"
            } else {
                "${snapshot.clients.count { it.debtLek > 0L }} klientë me borxh · ${snapshot.clientPayments.size} arkëtime"
            }

            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                PearlGlassCard(cornerRadius = 26.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )
                        Text(
                            text = formatLek(totalValue),
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            color = if (totalValue > 0L) AmberGold else EmeraldGreen
                        )
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                    }
                }
            }
        }

        if (selectedSegment == DebtsSegment.SUPPLIERS) {
            item(key = "suppliers_section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Furnitorët (${snapshot.suppliers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    OutlinedButton(
                        onClick = onAddOrderClick,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, GlassBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PureWhite,
                            contentColor = InkPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("add_order_pill_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Shto porosi", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (snapshot.suppliers.isEmpty()) {
                item(key = "empty_suppliers") {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EmptyStateCard(
                            title = "Nuk ka furnitorë të regjistruar",
                            subtitle = "Shtypni butonin \"+\" lart për të shtuar furnitorin e parë."
                        )
                    }
                }
            } else {
                items(snapshot.suppliers, key = { it.id }) { supplier ->
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        SupplierCard(
                            supplier = supplier,
                            onPayClick = { onPaySupplierClick(supplier) },
                            onDeleteClick = { onDeleteSupplierClick(supplier) }
                        )
                    }
                }
            }

            item(key = "orders_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Porositë e pjesëve",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            if (pendingOrders.isEmpty()) {
                item(key = "empty_orders") {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EmptyStateCard(
                            title = "Nuk ka porosi në pritje",
                            subtitle = "Porositni pjesë nga skeda Inventari dhe ato do të shfaqen këtu."
                        )
                    }
                }
            } else {
                items(pendingOrders, key = { it.id }) { order ->
                    val matchedSupplier = supplierById[order.supplierId]
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        PurchaseOrderCard(
                            order = order,
                            canPayOrder = matchedSupplier != null && matchedSupplier.debtLek > 0L,
                            onPayClick = {
                                if (matchedSupplier != null) onPayOrderClick(order, matchedSupplier)
                            },
                            onReceiveClick = { onReceiveOrderClick(order) },
                            onWhatsAppClick = { onShareOrderWhatsAppClick(order, matchedSupplier) },
                            onDeleteClick = { onDeleteOrderClick(order) }
                        )
                    }
                }
            }

            // White rounded sheet container for supplier history
            item(key = "history_wrapper_spacer") {
                Spacer(modifier = Modifier.height(4.dp))
            }
            item(key = "history_section_card") {
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                    color = PureWhite.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                ) {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            // Render history inline with comfortable horizontal padding
            item(key = "history_divider_pad") {
                HorizontalDivider(
                    color = SubtleBorder,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            supplierHistorySectionPadded(
                suppliers = snapshot.suppliers,
                allOrders = snapshot.purchaseOrders,
                allPayments = snapshot.supplierPayments,
                partOptions = partOptions,
                typeFilter = historyTypeFilter,
                supplierFilterId = historySupplierFilterId,
                partFilterName = historyPartFilterName,
                onSelectType = onSelectHistoryType,
                onSelectSupplier = onSelectHistorySupplier,
                onSelectPart = onSelectHistoryPart,
                onClearFilters = onClearHistoryFilters,
                onPaymentClick = onPaymentHistoryClick
            )
        } else {
            item(key = "clients_section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Klientët (${snapshot.clients.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    OutlinedButton(
                        onClick = onAddClientClick,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, GlassBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PureWhite,
                            contentColor = InkPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("add_client_pill_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Shto klient", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (snapshot.clients.isEmpty()) {
                item(key = "empty_clients") {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EmptyStateCard(
                            title = "Nuk ka klientë ende",
                            subtitle = "Shtypni \"Shto klient\" ose regjistroni një mjet të ri."
                        )
                    }
                }
            } else {
                items(snapshot.clients, key = { it.id }) { client ->
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        ClientCard(
                            client = client,
                            onPayClick = { onPayClientClick(client) },
                            onDeleteClick = { onDeleteClientClick(client) }
                        )
                    }
                }
            }

            // Client payment history section
            item(key = "client_payments_header") {
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Historiku i arkëtimeve",
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkPrimary
                        )
                        if (clientPaymentFilterId != null) {
                            TextButton(
                                onClick = { onSelectClientPaymentFilter(null) },
                                modifier = Modifier.testTag("clear_client_payment_filter_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, tint = ElectricBlueBright, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Pastro", color = ElectricBlueBright, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    val selectedClientName = snapshot.clients.firstOrNull { it.id == clientPaymentFilterId }?.name
                    HistoryDropdownChip(
                        label = selectedClientName ?: "Klienti: Të gjithë",
                        isActive = clientPaymentFilterId != null,
                        options = listOf(null to "Të gjithë klientët") + snapshot.clients.map { it.id to it.name },
                        onSelect = onSelectClientPaymentFilter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("client_payment_filter_dropdown")
                    )
                }
            }

            if (filteredClientPayments.isEmpty()) {
                item(key = "empty_client_payments") {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        EmptyStateCard(
                            title = "Asnjë arkëtim ende",
                            subtitle = "Pagesat e klientëve do të ruhen dhe shfaqen këtu me datën dhe shënimin."
                        )
                    }
                }
            } else {
                items(filteredClientPayments, key = { "cpay_${it.id}" }) { payment ->
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        ClientPaymentHistoryCard(
                            payment = payment,
                            onDeleteClick = { onDeleteClientPaymentClick(payment) }
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.supplierHistorySectionPadded(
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
        val matchesPart = partFilterName == null || p.relatedPartName.equals(partFilterName, ignoreCase = true)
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

    // Delegate rendering via padded wrappers using our shared supplierHistorySection logic
    item(key = "sup_hist_controls_wrap") {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            val hasActiveFilters = typeFilter != SupplierHistoryType.ALL ||
                supplierFilterId != null || partFilterName != null
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Historiku i furnitorëve", style = MaterialTheme.typography.headlineSmall, color = InkPrimary)
                if (hasActiveFilters) {
                    TextButton(onClick = onClearFilters, modifier = Modifier.testTag("clear_history_filters_button")) {
                        Icon(Icons.Filled.Close, contentDescription = null, tint = ElectricBlueBright, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pastro", color = ElectricBlueBright, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SupplierHistoryType.entries.forEach { type ->
                    com.example.ui.components.FilterPillChip(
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
                    modifier = Modifier.weight(1f).testTag("history_supplier_filter")
                )
                HistoryDropdownChip(
                    label = partFilterName ?: "Pjesa: Të gjitha",
                    isActive = partFilterName != null,
                    options = listOf(null to "Të gjitha pjesët") + partOptions.map { it to it },
                    onSelect = onSelectPart,
                    modifier = Modifier.weight(1f).testTag("history_part_filter")
                )
            }
        }
    }

    if (entries.isEmpty()) {
        item(key = "sup_hist_empty_wrap") {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                EmptyStateCard(
                    title = "Asnjë regjistrim në historik",
                    subtitle = "Ndryshoni filtrat ose regjistroni një pagesë / porosi të re te furnitorët."
                )
            }
        }
    } else {
        items(entries, key = { it.itemKey }) { entry ->
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                when (entry) {
                    is SupplierHistoryEntry.PaymentEntry -> {
                        val linkedPo = if (entry.payment.relatedOrderId.isNotBlank()) {
                            orderCodeById[entry.payment.relatedOrderId] ?: entry.payment.relatedOrderId.take(10)
                        } else null
                        WorkshopCard(
                            onClick = { onPaymentClick(entry.payment) },
                            modifier = Modifier.testTag("payment_history_card_${entry.payment.id}")
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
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
                                            modifier = Modifier.size(36.dp).clip(CircleShape).background(EmeraldContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = "Pagesë", tint = EmeraldGreen, modifier = Modifier.size(18.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(entry.payment.supplierName, style = MaterialTheme.typography.titleMedium, color = InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "Pagesë · ${formatTimestampLabel(entry.payment.createdAt, entry.payment.dateBucket)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkSecondary
                                            )
                                        }
                                    }
                                    Text(formatLek(entry.payment.amountLek), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = EmeraldGreen)
                                }
                                if (!linkedPo.isNullOrBlank() || entry.payment.relatedPartName.isNotBlank() || entry.payment.note.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (!linkedPo.isNullOrBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(com.example.ui.theme.ElectricBlueContainer)
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(linkedPo, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ElectricBlueBright)
                                            }
                                        }
                                        if (entry.payment.relatedPartName.isNotBlank()) {
                                            Text("Pjesa: ${entry.payment.relatedPartName}", style = MaterialTheme.typography.bodySmall, color = ElectricBlueBright, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (entry.payment.note.isNotBlank()) {
                                        Text(entry.payment.note, style = MaterialTheme.typography.bodySmall, color = InkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (entry.payment.hasReceipt) "Mandati i bashkëngjitur · prek për ta parë" else "Pa mandat · prek për të ngarkuar",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (entry.payment.hasReceipt) InkPrimary else InkMuted
                                    )
                                    PaidStatusBadge("Paguar", true)
                                }
                            }
                        }
                    }

                    is SupplierHistoryEntry.OrderEntry -> {
                        val isReceived = entry.order.statusEnum == OrderStatus.RECEIVED
                        WorkshopCard(modifier = Modifier.testTag("order_history_card_${entry.order.id}")) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.order.poCode, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = InkPrimary)
                                        Text(entry.order.supplierName, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    }
                                    Text(formatLek(entry.order.totalCostLek), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = InkPrimary)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                val histItems = entry.order.resolvedItems
                                if (histItems.size > 1) {
                                    Text(
                                        text = "${histItems.size} pjesë këmbimi:",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = ElectricBlueBright
                                    )
                                    histItems.forEach { item ->
                                        Text(
                                            text = "• ${item.quantity} ${item.unitLabel} · ${item.partName} (${formatLek(item.subtotalLek)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkPrimary
                                        )
                                    }
                                } else {
                                    Text(
                                        "${entry.order.quantity} ${entry.order.unitLabel} · ${entry.order.partName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (isReceived) {
                                            "Porositur: ${formatTimestampLabel(entry.order.createdAt)} · Pranuar: ${formatTimestampLabel(entry.order.updatedAt)}"
                                        } else {
                                            "Porositur: ${formatTimestampLabel(entry.order.createdAt)}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkMuted,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    PaidStatusBadge(entry.order.statusEnum.label, isReceived)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DebtsSegmentedToggle(
    selected: DebtsSegment,
    onSelect: (DebtsSegment) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = PureWhite.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, GlassBorder),
        shadowElevation = 2.dp,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DebtsSegment.entries.forEach { segment ->
                val isSelected = selected == segment
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (isSelected) InkPrimary else Color.Transparent)
                        .clickable { onSelect(segment) }
                        .testTag("debts_segment_${segment.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = segment.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) PureWhite else InkSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SupplierCard(
    supplier: Supplier,
    onPayClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    WorkshopCard(modifier = Modifier.testTag("supplier_card_${supplier.id}")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = supplier.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOf(supplier.phone, supplier.city).filter { it.isNotBlank() }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = formatLek(supplier.debtLek),
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp),
                    color = if (supplier.debtLek > 0L) AmberGold else InkSecondary
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (supplier.debtLek > 0L) {
                    Button(
                        onClick = onPayClick,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = InkPrimary,
                            contentColor = PureWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("pay_supplier_button_${supplier.id}")
                    ) {
                        Text("Paguaj", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    PaidStatusBadge(label = "Pa borxh", isPositive = true)
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_supplier_button_${supplier.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Fshi furnitorin ${supplier.name}",
                        tint = CoralRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ClientCard(
    client: Client,
    onPayClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    WorkshopCard(modifier = Modifier.testTag("client_card_${client.id}")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = client.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (client.vehicleInfo.isNotBlank()) {
                    Text(
                        text = client.vehicleInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (client.debtLek > 0L) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = formatLek(client.debtLek),
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp),
                        color = AmberGold
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (client.debtLek > 0L) {
                    Button(
                        onClick = onPayClick,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = InkPrimary,
                            contentColor = PureWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("pay_client_button_${client.id}")
                    ) {
                        Text("Arkëto", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    PaidStatusBadge(label = "Pa borxh", isPositive = true)
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_client_button_${client.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Fshi klientin ${client.name}",
                        tint = CoralRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PurchaseOrderCard(
    order: PurchaseOrder,
    canPayOrder: Boolean,
    onPayClick: () -> Unit,
    onReceiveClick: () -> Unit,
    onWhatsAppClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    WorkshopCard(modifier = Modifier.testTag("order_card_${order.id}")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = order.poCode,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = InkPrimary
                )
                Text(
                    text = formatLek(order.totalCostLek),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            val orderItems = order.resolvedItems
            if (orderItems.size > 1) {
                Text(
                    text = "${orderItems.size} pjesë në këtë porosi:",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ElectricBlueBright
                )
                Spacer(modifier = Modifier.height(2.dp))
                orderItems.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "• ${item.quantity} ${item.unitLabel} · ${item.partName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            text = formatLek(item.subtotalLek),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = InkSecondary
                        )
                    }
                }
            } else {
                Text(
                    text = "${order.quantity} ${order.unitLabel} · ${order.partName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkPrimary
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${order.supplierName} · Porositur: ${formatTimestampLabel(order.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
            if (order.clientCode.isNotBlank() || order.vehiclePlate.isNotBlank() || order.vin.isNotBlank() || order.hasVinPhoto) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (order.clientCode.isNotBlank() || order.vehiclePlate.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (order.clientCode.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ElectricBlueContainer)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Kodi: ${order.clientCode}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = ElectricBlueBright
                                    )
                                }
                            }
                            if (order.vehiclePlate.isNotBlank() || order.clientName.isNotBlank()) {
                                Text(
                                    text = listOf(order.vehiclePlate, order.clientName)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (order.vin.isNotBlank() || order.hasVinPhoto) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (order.vin.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SoftPillBg)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "VIN: ${order.vin}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.sp,
                                        color = InkPrimary
                                    )
                                }
                            }
                            if (order.hasVinPhoto) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(EmeraldContainer)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoCamera,
                                        contentDescription = null,
                                        tint = EmeraldGreen,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Foto VIN",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EmeraldGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = SubtleBorder)
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onWhatsAppClick,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldGreen,
                        contentColor = PureWhite
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("whatsapp_order_button_${order.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (order.hasVinPhoto) {
                            "Dërgo në WhatsApp (me foto VIN)"
                        } else {
                            "VIN / Skano & Dërgo në WhatsApp"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onReceiveClick,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, SubtleBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("receive_order_button_${order.id}")
                    ) {
                        Text(
                            text = "Prano",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ElectricBlueBright
                        )
                    }
                    if (canPayOrder) {
                        Button(
                            onClick = onPayClick,
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PureWhite),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("pay_order_button_${order.id}")
                        ) {
                            Text("Paguaj", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                        }
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_order_button_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Fshi porosinë",
                            tint = CoralRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientPaymentHistoryCard(
    payment: ClientPayment,
    onDeleteClick: () -> Unit
) {
    WorkshopCard(modifier = Modifier.testTag("client_payment_card_${payment.id}")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(EmeraldContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Arkëtim",
                    tint = EmeraldGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = payment.clientName,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatTimestampLabel(payment.createdAt, payment.dateBucket),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                if (payment.note.isNotBlank()) {
                    Text(
                        text = payment.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+${formatLek(payment.amountLek)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = EmeraldGreen
                )
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_client_payment_${payment.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Fshi arkëtimin",
                        tint = InkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
