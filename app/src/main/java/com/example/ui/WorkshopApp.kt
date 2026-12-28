package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutUser
import com.example.data.Client
import com.example.data.ExportUtils
import com.example.data.InventoryPart
import com.example.data.LocalGuestRepository
import com.example.data.OrderShareUtils
import com.example.data.PurchaseOrder
import com.example.data.ServiceCardShareUtils
import com.example.data.ServiceRecord
import com.example.data.Supplier
import com.example.data.SupplierPayment
import com.example.data.UiState
import com.example.data.WorkshopRepository
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SkyMistBackground
import com.example.ui.screens.AddPartyDialog
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BarcodeScannerOverlay
import com.example.ui.screens.CreateOrderDialog
import com.example.ui.screens.DebtsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.OrderVinWhatsAppDialog
import com.example.ui.screens.PartEditorDialog
import com.example.ui.screens.PaymentDialog
import com.example.ui.screens.ReceiptViewerDialog
import com.example.ui.screens.ServiceDetailSheet
import com.example.ui.screens.ServiceEditorSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SupplierPaymentDialog
import com.example.ui.screens.VinScannerOverlay
import com.example.ui.theme.CoralRed
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftPillBg
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun WorkshopApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isGuestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                WorkshopMainShell(
                    currentUserId = user.uid,
                    userEmail = user.email,
                    isGuest = false,
                    onExitGuest = {}
                )
            }
        }

        isGuestMode -> {
            key("guest_local_session") {
                WorkshopMainShell(
                    currentUserId = "guest_local",
                    userEmail = null,
                    isGuest = true,
                    onExitGuest = { isGuestMode = false }
                )
            }
        }

        else -> {
            AuthScreen(
                onAuthSuccess = {
                    isGuestMode = false
                    currentUser = Firebase.auth.currentUser
                },
                onContinueAsGuest = { isGuestMode = true }
            )
        }
    }
}

private enum class ScanTarget { INVENTORY_SEARCH, PART_EDITOR_OEM }
private enum class VinScanTarget { SERVICE_EDITOR, CREATE_ORDER, EXISTING_ORDER }

@Composable
private fun WorkshopMainShell(
    currentUserId: String,
    userEmail: String?,
    isGuest: Boolean,
    onExitGuest: () -> Unit
) {
    val viewModel: WorkshopViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource = if (isGuest) {
                    LocalGuestRepository(app)
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    WorkshopRepository(db)
                }
                WorkshopViewModel(dataSource, currentUserId)
            }
        }
    )

    val uiState by viewModel.workshopState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val serviceSearch by viewModel.serviceSearch.collectAsStateWithLifecycle()
    val serviceFilter by viewModel.selectedServiceFilter.collectAsStateWithLifecycle()
    val reportPeriod by viewModel.reportPeriod.collectAsStateWithLifecycle()
    val inventorySearch by viewModel.inventorySearch.collectAsStateWithLifecycle()
    val inventoryLowOnly by viewModel.inventoryFilterLowOnly.collectAsStateWithLifecycle()
    val inventoryCategory by viewModel.inventoryCategoryFilter.collectAsStateWithLifecycle()
    val debtsSegment by viewModel.debtsSegment.collectAsStateWithLifecycle()
    val historyTypeFilter by viewModel.historyTypeFilter.collectAsStateWithLifecycle()
    val historySupplierFilter by viewModel.historySupplierFilter.collectAsStateWithLifecycle()
    val historyPartFilter by viewModel.historyPartFilter.collectAsStateWithLifecycle()
    val clientPaymentFilter by viewModel.clientPaymentFilter.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back handler returns secondary tabs to Home
    BackHandler(enabled = selectedTab != MainTab.HOME) {
        viewModel.selectTab(MainTab.HOME)
    }

    // Modal & overlay state
    var showServiceEditor by remember { mutableStateOf(false) }
    var editingService by remember { mutableStateOf<ServiceRecord?>(null) }
    var scannedVin by remember { mutableStateOf<String?>(null) }
    var scannedOrderVin by remember { mutableStateOf<String?>(null) }
    var scannedExistingOrderVin by remember { mutableStateOf<String?>(null) }
    var activeVinScanTarget by remember { mutableStateOf<VinScanTarget?>(null) }
    var selectedService by remember { mutableStateOf<ServiceRecord?>(null) }
    var showPartEditor by remember { mutableStateOf(false) }
    var editingPart by remember { mutableStateOf<InventoryPart?>(null) }
    var prefilledOemCode by remember { mutableStateOf<String?>(null) }
    var orderingPart by remember { mutableStateOf<InventoryPart?>(null) }
    var showManualOrderDialog by remember { mutableStateOf(false) }
    var vinEditingOrder by remember { mutableStateOf<PurchaseOrder?>(null) }
    var payingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var payingInitialOrder by remember { mutableStateOf<PurchaseOrder?>(null) }
    var viewingPayment by remember { mutableStateOf<SupplierPayment?>(null) }
    var payingClient by remember { mutableStateOf<Client?>(null) }
    var showAddSupplier by remember { mutableStateOf(false) }
    var showAddClient by remember { mutableStateOf(false) }
    var supplierToDelete by remember { mutableStateOf<Supplier?>(null) }
    var clientToDelete by remember { mutableStateOf<Client?>(null) }
    var orderToDelete by remember { mutableStateOf<PurchaseOrder?>(null) }
    var activeScannerTarget by remember { mutableStateOf<ScanTarget?>(null) }

    SkyMistBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail) {
                        Surface(
                            color = PureWhite,
                            shadowElevation = 10.dp
                        ) {
                            NavigationBar(
                                containerColor = PureWhite,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = { TabIcon(tab, selected) },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = InkPrimary,
                                            selectedTextColor = InkPrimary,
                                            unselectedIconColor = InkMuted,
                                            unselectedTextColor = InkMuted,
                                            indicatorColor = Color.Transparent
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        Surface(color = PureWhite.copy(alpha = 0.92f), shadowElevation = 4.dp) {
                            NavigationRail(
                                containerColor = Color.Transparent,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Spacer(modifier = Modifier.height(16.dp))
                                MainTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = { TabIcon(tab, selected) },
                                        label = { Text(tab.label, maxLines = 1) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = InkPrimary,
                                            selectedTextColor = InkPrimary,
                                            unselectedIconColor = InkMuted,
                                            unselectedTextColor = InkMuted,
                                            indicatorColor = SoftPillBg
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)

                        when (val state = uiState) {
                            UiState.Loading -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(color = InkPrimary)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Duke ngarkuar të dhënat e servisit...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkSecondary
                                    )
                                }
                            }

                            is UiState.Error -> {
                                Column(
                                    modifier = contentModifier.padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    EmptyStateCard(
                                        title = "Gabim në ngarkim",
                                        subtitle = state.message
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = { viewModel.ensureSeededOnce() },
                                        shape = RoundedCornerShape(24.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = InkPrimary,
                                            contentColor = PureWhite
                                        )
                                    ) {
                                        Text("Riprovo")
                                    }
                                }
                            }

                            is UiState.Success -> {
                                val snapshot = state.data
                                val orderCodeById = remember(snapshot.purchaseOrders) {
                                    snapshot.purchaseOrders.associate { it.id to it.poCode }
                                }

                                AnimatedContent(
                                    targetState = selectedTab,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "tab_content"
                                ) { tab ->
                                    when (tab) {
                                        MainTab.HOME -> HomeScreen(
                                            snapshot = snapshot,
                                            selectedFilter = serviceFilter,
                                            searchQuery = serviceSearch,
                                            isGuest = isGuest,
                                            onSearchChange = viewModel::setServiceSearch,
                                            onSelectFilter = viewModel::setServiceFilter,
                                            onRegisterVehicleClick = {
                                                editingService = null
                                                showServiceEditor = true
                                            },
                                            onOpenAnalyticsClick = { viewModel.selectTab(MainTab.ANALYTICS) },
                                            onOpenInventoryClick = { viewModel.selectTab(MainTab.INVENTORY) },
                                            onOpenDebtsClick = { viewModel.selectTab(MainTab.DEBTS) },
                                            onLowStockClick = viewModel::openLowStockInventory,
                                            onSettingsClick = { viewModel.selectTab(MainTab.SETTINGS) },
                                            onServiceClick = { selectedService = it },
                                            modifier = contentModifier
                                        )

                                        MainTab.ANALYTICS -> AnalyticsScreen(
                                            snapshot = snapshot,
                                            period = reportPeriod,
                                            onSelectPeriod = viewModel::setReportPeriod,
                                            onExportPdf = { services, supPay, cliPay ->
                                                ExportUtils.exportWorkshopReportPdf(
                                                    context = context,
                                                    snapshot = snapshot,
                                                    periodLabel = reportPeriod.label,
                                                    services = services,
                                                    supplierPayments = supPay,
                                                    clientPayments = cliPay
                                                ).onSuccess {
                                                    viewModel.showMessage("Raporti PDF u gjenerua.")
                                                }.onFailure { err ->
                                                    viewModel.showMessage(err.localizedMessage ?: "Eksportimi PDF dështoi.")
                                                }
                                            },
                                            onExportCsv = { services, supPay, cliPay ->
                                                ExportUtils.exportWorkshopReportCsv(
                                                    context = context,
                                                    snapshot = snapshot,
                                                    periodLabel = reportPeriod.label,
                                                    services = services,
                                                    supplierPayments = supPay,
                                                    clientPayments = cliPay
                                                ).onSuccess {
                                                    viewModel.showMessage("Raporti CSV u gjenerua.")
                                                }.onFailure { err ->
                                                    viewModel.showMessage(err.localizedMessage ?: "Eksportimi CSV dështoi.")
                                                }
                                            },
                                            onBellClick = viewModel::openLowStockInventory,
                                            onAvatarClick = { viewModel.selectTab(MainTab.SETTINGS) },
                                            modifier = contentModifier
                                        )

                                        MainTab.INVENTORY -> InventoryScreen(
                                            snapshot = snapshot,
                                            searchQuery = inventorySearch,
                                            filterLowOnly = inventoryLowOnly,
                                            categoryFilter = inventoryCategory,
                                            onSearchChange = viewModel::setInventorySearch,
                                            onSelectAll = viewModel::selectInventoryAll,
                                            onSelectLowOnly = viewModel::selectInventoryLowOnly,
                                            onSelectCategory = viewModel::selectInventoryCategory,
                                            onAddPartClick = {
                                                editingPart = null
                                                prefilledOemCode = null
                                                showPartEditor = true
                                            },
                                            onEditPartClick = { part ->
                                                editingPart = part
                                                prefilledOemCode = null
                                                showPartEditor = true
                                            },
                                            onOrderPartClick = { orderingPart = it },
                                            onCreateOrderClick = {
                                                orderingPart = null
                                                showManualOrderDialog = true
                                            },
                                            onScanBarcodeClick = { activeScannerTarget = ScanTarget.INVENTORY_SEARCH },
                                            modifier = contentModifier
                                        )

                                        MainTab.DEBTS -> DebtsScreen(
                                            snapshot = snapshot,
                                            selectedSegment = debtsSegment,
                                            historyTypeFilter = historyTypeFilter,
                                            historySupplierFilterId = historySupplierFilter,
                                            historyPartFilterName = historyPartFilter,
                                            clientPaymentFilterId = clientPaymentFilter,
                                            onSelectSegment = viewModel::selectDebtsSegment,
                                            onSelectHistoryType = viewModel::selectHistoryType,
                                            onSelectHistorySupplier = viewModel::selectHistorySupplier,
                                            onSelectHistoryPart = viewModel::selectHistoryPart,
                                            onClearHistoryFilters = viewModel::clearHistoryFilters,
                                            onSelectClientPaymentFilter = viewModel::selectClientPaymentFilter,
                                            onPaySupplierClick = { sup ->
                                                payingInitialOrder = null
                                                payingSupplier = sup
                                            },
                                            onPayOrderClick = { order, sup ->
                                                payingInitialOrder = order
                                                payingSupplier = sup
                                            },
                                            onPayClientClick = { payingClient = it },
                                            onAddSupplierClick = { showAddSupplier = true },
                                            onAddOrderClick = { showManualOrderDialog = true },
                                            onAddClientClick = { showAddClient = true },
                                            onDeleteSupplierClick = { supplierToDelete = it },
                                            onDeleteClientClick = { clientToDelete = it },
                                            onReceiveOrderClick = { order ->
                                                viewModel.receiveOrder(order, snapshot.inventory, snapshot.suppliers)
                                            },
                                            onShareOrderWhatsAppClick = { order, _ ->
                                                scannedExistingOrderVin = null
                                                vinEditingOrder = order
                                            },
                                            onDeleteOrderClick = { orderToDelete = it },
                                            onPaymentHistoryClick = { viewingPayment = it },
                                            onDeleteClientPaymentClick = { cp ->
                                                viewModel.deleteClientPayment(cp.id)
                                            },
                                            onBellClick = viewModel::openLowStockInventory,
                                            onAvatarClick = { viewModel.selectTab(MainTab.SETTINGS) },
                                            modifier = contentModifier
                                        )

                                        MainTab.SETTINGS -> SettingsScreen(
                                            settings = snapshot.settings,
                                            userEmail = userEmail,
                                            isGuest = isGuest,
                                            lowStockCount = snapshot.inventory.count { it.belowMinimum },
                                            onSaveSettings = viewModel::saveWorkshopSettings,
                                            onResetSampleData = viewModel::resetSampleData,
                                            onExportPdf = {
                                                ExportUtils.exportWorkshopReportPdf(
                                                    context = context,
                                                    snapshot = snapshot,
                                                    periodLabel = "Të gjitha",
                                                    services = snapshot.services,
                                                    supplierPayments = snapshot.supplierPayments,
                                                    clientPayments = snapshot.clientPayments
                                                ).onSuccess {
                                                    viewModel.showMessage("Raporti PDF u gjenerua.")
                                                }.onFailure { err ->
                                                    viewModel.showMessage(err.localizedMessage ?: "Eksportimi PDF dështoi.")
                                                }
                                            },
                                            onExportCsv = {
                                                ExportUtils.exportWorkshopReportCsv(
                                                    context = context,
                                                    snapshot = snapshot,
                                                    periodLabel = "Të gjitha",
                                                    services = snapshot.services,
                                                    supplierPayments = snapshot.supplierPayments,
                                                    clientPayments = snapshot.clientPayments
                                                ).onSuccess {
                                                    viewModel.showMessage("Raporti CSV u gjenerua.")
                                                }.onFailure { err ->
                                                    viewModel.showMessage(err.localizedMessage ?: "Eksportimi CSV dështoi.")
                                                }
                                            },
                                            onSignOut = {
                                                if (isGuest) onExitGuest()
                                                else signOutUser(credentialManager, scope)
                                            },
                                            onBellClick = viewModel::openLowStockInventory,
                                            modifier = contentModifier
                                        )
                                    }
                                }

                                // Modal sheets & dialogs
                                if (showServiceEditor) {
                                    ServiceEditorSheet(
                                        existingService = editingService,
                                        inventory = snapshot.inventory,
                                        suppliers = snapshot.suppliers,
                                        scannedVin = scannedVin,
                                        onVinConsumed = { scannedVin = null },
                                        onScanVinClick = { activeVinScanTarget = VinScanTarget.SERVICE_EDITOR },
                                        onDismiss = {
                                            showServiceEditor = false
                                            editingService = null
                                            scannedVin = null
                                        },
                                        onSubmit = { plate, owner, model, vin, cat, desc, amount, paid, km, nextKm, nextDate, consumed, orderSupplier ->
                                            val currentEditing = editingService
                                            showServiceEditor = false
                                            editingService = null
                                            if (currentEditing == null) {
                                                viewModel.registerService(
                                                    plate = plate,
                                                    ownerName = owner,
                                                    vehicleModel = model,
                                                    vin = vin,
                                                    category = cat,
                                                    servicesText = desc,
                                                    amountLek = amount,
                                                    paid = paid,
                                                    existingClients = snapshot.clients,
                                                    mileageKm = km,
                                                    nextServiceKm = nextKm,
                                                    nextServiceDate = nextDate,
                                                    consumedParts = consumed,
                                                    orderSupplier = orderSupplier
                                                )
                                            } else {
                                                viewModel.updateService(
                                                    service = currentEditing,
                                                    plate = plate,
                                                    ownerName = owner,
                                                    vehicleModel = model,
                                                    vin = vin,
                                                    category = cat,
                                                    servicesText = desc,
                                                    amountLek = amount,
                                                    paid = paid,
                                                    mileageKm = km,
                                                    nextServiceKm = nextKm,
                                                    nextServiceDate = nextDate,
                                                    additionalConsumedParts = consumed,
                                                    orderSupplier = orderSupplier
                                                )
                                            }
                                        }
                                    )
                                }

                                selectedService?.let { svc ->
                                    val linkedOrders = remember(snapshot.purchaseOrders, svc.id, svc.clientCode) {
                                        snapshot.purchaseOrders.filter { po ->
                                            po.serviceId == svc.id ||
                                                (svc.clientCode.isNotBlank() && po.clientCode == svc.clientCode)
                                        }
                                    }
                                    ServiceDetailSheet(
                                        service = svc,
                                        linkedOrders = linkedOrders,
                                        onDismiss = { selectedService = null },
                                        onEdit = {
                                            selectedService = null
                                            editingService = svc
                                            showServiceEditor = true
                                        },
                                        onExportInvoicePdf = {
                                            ExportUtils.exportServiceInvoicePdf(
                                                context = context,
                                                workshopName = snapshot.settings.workshopName,
                                                service = svc
                                            ).onSuccess {
                                                viewModel.showMessage("Fatura PDF u gjenerua.")
                                            }.onFailure { err ->
                                                viewModel.showMessage(err.localizedMessage ?: "Eksportimi i faturës dështoi.")
                                            }
                                        },
                                        onShareWhatsAppPhoto = {
                                            ServiceCardShareUtils.shareServicePhotoWhatsApp(
                                                context = context,
                                                workshopName = snapshot.settings.workshopName,
                                                service = svc,
                                                inventory = snapshot.inventory
                                            ).onSuccess { sentDirect ->
                                                viewModel.showMessage(
                                                    if (sentDirect) "Duke hapur WhatsApp me kartën e shërbimit..."
                                                    else "Fotoja u përgatit për shpërndarje."
                                                )
                                            }.onFailure { err ->
                                                viewModel.showMessage(err.localizedMessage ?: "Dërgimi i fotos dështoi.")
                                            }
                                        },
                                        onMarkPaid = {
                                            selectedService = null
                                            viewModel.markServicePaid(svc, snapshot.clients)
                                        },
                                        onDelete = {
                                            selectedService = null
                                            viewModel.deleteService(svc.id)
                                        }
                                    )
                                }

                                if (showPartEditor) {
                                    PartEditorDialog(
                                        existingPart = editingPart,
                                        prefilledOemCode = prefilledOemCode,
                                        onScanOemClick = {
                                            activeScannerTarget = ScanTarget.PART_EDITOR_OEM
                                        },
                                        onDismiss = {
                                            showPartEditor = false
                                            editingPart = null
                                            prefilledOemCode = null
                                        },
                                        onSave = { id, name, desc, oem, cat, unit, qty, minQty, price ->
                                            showPartEditor = false
                                            editingPart = null
                                            prefilledOemCode = null
                                            viewModel.savePart(id, name, desc, oem, cat, unit, qty, minQty, price)
                                        },
                                        onDelete = { part ->
                                            showPartEditor = false
                                            editingPart = null
                                            prefilledOemCode = null
                                            viewModel.deletePart(part.id)
                                        }
                                    )
                                }

                                if (orderingPart != null || showManualOrderDialog) {
                                    CreateOrderDialog(
                                        part = orderingPart,
                                        inventory = snapshot.inventory,
                                        orderHistory = snapshot.purchaseOrders,
                                        suppliers = snapshot.suppliers,
                                        scannedVin = scannedOrderVin,
                                        onVinConsumed = { scannedOrderVin = null },
                                        onScanVinClick = { activeVinScanTarget = VinScanTarget.CREATE_ORDER },
                                        onDismiss = {
                                            orderingPart = null
                                            showManualOrderDialog = false
                                            scannedOrderVin = null
                                        },
                                        onSubmit = { items, supplier, vin, vinPhotoBase64, sendToWhatsApp ->
                                            orderingPart = null
                                            showManualOrderDialog = false
                                            scannedOrderVin = null
                                            viewModel.createPurchaseOrder(items, supplier, snapshot.inventory, vin, vinPhotoBase64)
                                            if (sendToWhatsApp) {
                                                OrderShareUtils.sharePurchaseOrderToWhatsApp(
                                                    context = context,
                                                    workshopName = snapshot.settings.workshopName,
                                                    poCode = null,
                                                    supplier = supplier,
                                                    supplierNameFallback = supplier.name,
                                                    items = items,
                                                    vin = vin,
                                                    vinPhotoBase64 = vinPhotoBase64
                                                ).onSuccess { sentDirect ->
                                                    viewModel.showMessage(
                                                        if (sentDirect) "Duke hapur WhatsApp..." else "Porosia u përgatit për shpërndarje."
                                                    )
                                                }.onFailure { err ->
                                                    viewModel.showMessage(err.localizedMessage ?: "Dërgimi në WhatsApp dështoi.")
                                                }
                                            }
                                        }
                                    )
                                }

                                vinEditingOrder?.let { order ->
                                    val liveOrder = snapshot.purchaseOrders.firstOrNull { it.id == order.id } ?: order
                                    val matchedSup = snapshot.suppliers.firstOrNull { it.id == liveOrder.supplierId }
                                    OrderVinWhatsAppDialog(
                                        order = liveOrder,
                                        supplier = matchedSup,
                                        scannedVin = scannedExistingOrderVin,
                                        onVinConsumed = { scannedExistingOrderVin = null },
                                        onScanVinClick = { activeVinScanTarget = VinScanTarget.EXISTING_ORDER },
                                        onDismiss = {
                                            vinEditingOrder = null
                                            scannedExistingOrderVin = null
                                        },
                                        onSave = { vin, vinPhotoBase64, sendToWhatsApp ->
                                            vinEditingOrder = null
                                            scannedExistingOrderVin = null
                                            viewModel.updatePurchaseOrderVin(
                                                orderId = liveOrder.id,
                                                vin = vin,
                                                vinPhotoBase64 = vinPhotoBase64,
                                                showToast = !sendToWhatsApp
                                            )
                                            if (sendToWhatsApp) {
                                                OrderShareUtils.shareExistingOrder(
                                                    context = context,
                                                    workshopName = snapshot.settings.workshopName,
                                                    order = liveOrder.copy(vin = vin, vinPhotoBase64 = vinPhotoBase64),
                                                    supplier = matchedSup
                                                ).onSuccess { sentDirect ->
                                                    viewModel.showMessage(
                                                        if (sentDirect) "VIN u ruajt · duke hapur WhatsApp..."
                                                        else "VIN u ruajt · porosia u përgatit për shpërndarje."
                                                    )
                                                }.onFailure { err ->
                                                    viewModel.showMessage(err.localizedMessage ?: "Dërgimi në WhatsApp dështoi.")
                                                }
                                            }
                                        }
                                    )
                                }

                                payingSupplier?.let { sup ->
                                    val supOrders = remember(snapshot.purchaseOrders, sup.id) {
                                        snapshot.purchaseOrders.filter { it.supplierId == sup.id }
                                    }
                                    SupplierPaymentDialog(
                                        supplier = sup,
                                        inventory = snapshot.inventory,
                                        supplierOrders = supOrders,
                                        initialOrder = payingInitialOrder,
                                        onDismiss = {
                                            payingSupplier = null
                                            payingInitialOrder = null
                                        },
                                        onConfirm = { amount, partName, orderId, note, receiptBase64 ->
                                            payingSupplier = null
                                            payingInitialOrder = null
                                            viewModel.paySupplier(
                                                supplier = sup,
                                                amountLek = amount,
                                                relatedPartName = partName,
                                                relatedOrderId = orderId,
                                                note = note,
                                                receiptBase64 = receiptBase64
                                            )
                                        }
                                    )
                                }

                                viewingPayment?.let { payment ->
                                    ReceiptViewerDialog(
                                        payment = payment,
                                        linkedPoCode = if (payment.relatedOrderId.isNotBlank()) {
                                            orderCodeById[payment.relatedOrderId] ?: payment.relatedOrderId.take(10)
                                        } else null,
                                        onDismiss = { viewingPayment = null },
                                        onUpdateReceipt = { note, receiptBase64, relatedPartName ->
                                            viewModel.updateSupplierPaymentReceipt(
                                                paymentId = payment.id,
                                                note = note,
                                                receiptBase64 = receiptBase64,
                                                relatedPartName = relatedPartName
                                            )
                                        },
                                        onDelete = {
                                            viewingPayment = null
                                            viewModel.deleteSupplierPayment(payment.id)
                                        }
                                    )
                                }

                                payingClient?.let { cli ->
                                    PaymentDialog(
                                        title = "Arkëtim nga klienti",
                                        partyName = cli.name,
                                        currentDebtLek = cli.debtLek,
                                        onDismiss = { payingClient = null },
                                        onConfirm = { amount, note ->
                                            payingClient = null
                                            viewModel.collectClientPayment(cli, amount, note)
                                        }
                                    )
                                }

                                if (showAddSupplier) {
                                    AddPartyDialog(
                                        isSupplier = true,
                                        onDismiss = { showAddSupplier = false },
                                        onSaveSupplier = { name, phone, city, debt ->
                                            showAddSupplier = false
                                            viewModel.addSupplier(name, phone, city, debt)
                                        },
                                        onSaveClient = { _, _, _ -> }
                                    )
                                }

                                if (showAddClient) {
                                    AddPartyDialog(
                                        isSupplier = false,
                                        onDismiss = { showAddClient = false },
                                        onSaveSupplier = { _, _, _, _ -> },
                                        onSaveClient = { name, vehicle, debt ->
                                            showAddClient = false
                                            viewModel.addClient(name, vehicle, debt)
                                        }
                                    )
                                }

                                orderToDelete?.let { order ->
                                    AlertDialog(
                                        onDismissRequest = { orderToDelete = null },
                                        containerColor = PureWhite,
                                        shape = RoundedCornerShape(24.dp),
                                        title = { Text("Fshi porosinë?", color = InkPrimary) },
                                        text = {
                                            Text(
                                                "Porosia ${order.poCode} (${order.partName}) do të fshihet.",
                                                color = InkSecondary
                                            )
                                        },
                                        confirmButton = {
                                            TextButton(
                                                onClick = {
                                                    orderToDelete = null
                                                    viewModel.deleteOrder(order.id)
                                                }
                                            ) {
                                                Text("Fshi", color = CoralRed)
                                            }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { orderToDelete = null }) {
                                                Text("Anulo", color = InkSecondary)
                                            }
                                        }
                                    )
                                }

                                supplierToDelete?.let { sup ->
                                    AlertDialog(
                                        onDismissRequest = { supplierToDelete = null },
                                        containerColor = PureWhite,
                                        shape = RoundedCornerShape(24.dp),
                                        title = { Text("Fshi furnitorin?", color = InkPrimary) },
                                        text = {
                                            Text(
                                                "Furnitori \"${sup.name}\" do të fshihet nga lista.",
                                                color = InkSecondary
                                            )
                                        },
                                        confirmButton = {
                                            TextButton(
                                                onClick = {
                                                    supplierToDelete = null
                                                    viewModel.deleteSupplier(sup.id)
                                                },
                                                modifier = Modifier.testTag("confirm_delete_supplier_button")
                                            ) {
                                                Text("Fshi", color = CoralRed)
                                            }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { supplierToDelete = null }) {
                                                Text("Anulo", color = InkSecondary)
                                            }
                                        }
                                    )
                                }

                                clientToDelete?.let { cli ->
                                    AlertDialog(
                                        onDismissRequest = { clientToDelete = null },
                                        containerColor = PureWhite,
                                        shape = RoundedCornerShape(24.dp),
                                        title = { Text("Fshi klientin?", color = InkPrimary) },
                                        text = {
                                            Text(
                                                "Klienti \"${cli.name}\" do të fshihet nga lista.",
                                                color = InkSecondary
                                            )
                                        },
                                        confirmButton = {
                                            TextButton(
                                                onClick = {
                                                    clientToDelete = null
                                                    viewModel.deleteClient(cli.id)
                                                },
                                                modifier = Modifier.testTag("confirm_delete_client_button")
                                            ) {
                                                Text("Fshi", color = CoralRed)
                                            }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { clientToDelete = null }) {
                                                Text("Anulo", color = InkSecondary)
                                            }
                                        }
                                    )
                                }

                                activeVinScanTarget?.let { target ->
                                    Dialog(
                                        onDismissRequest = { activeVinScanTarget = null },
                                        properties = DialogProperties(
                                            usePlatformDefaultWidth = false,
                                            decorFitsSystemWindows = false
                                        )
                                    ) {
                                        VinScannerOverlay(
                                            onVinDetected = { code ->
                                                activeVinScanTarget = null
                                                when (target) {
                                                    VinScanTarget.SERVICE_EDITOR -> scannedVin = code
                                                    VinScanTarget.CREATE_ORDER -> scannedOrderVin = code
                                                    VinScanTarget.EXISTING_ORDER -> scannedExistingOrderVin = code
                                                }
                                                viewModel.showMessage("VIN u skanua: $code")
                                            },
                                            onDismiss = { activeVinScanTarget = null }
                                        )
                                    }
                                }

                                // Real CameraX + ML Kit Barcode/QR scanner overlay
                                activeScannerTarget?.let { target ->
                                    BarcodeScannerOverlay(
                                        onCodeScanned = { code ->
                                            activeScannerTarget = null
                                            when (target) {
                                                ScanTarget.PART_EDITOR_OEM -> {
                                                    prefilledOemCode = code
                                                    viewModel.showMessage("Kodi u skanua: $code")
                                                }

                                                ScanTarget.INVENTORY_SEARCH -> {
                                                    val matched = snapshot.inventory.firstOrNull {
                                                        it.oemCode.equals(code, ignoreCase = true)
                                                    }
                                                    if (matched != null) {
                                                        viewModel.selectInventoryAll()
                                                        viewModel.setInventorySearch(code)
                                                        viewModel.showMessage("U gjet pjesa: ${matched.name}")
                                                    } else {
                                                        editingPart = null
                                                        prefilledOemCode = code
                                                        showPartEditor = true
                                                        viewModel.showMessage("Kodi $code nuk u gjet — shtoni pjesën e re.")
                                                    }
                                                }
                                            }
                                        },
                                        onDismiss = { activeScannerTarget = null }
                                    )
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
private fun TabIcon(tab: MainTab, selected: Boolean) {
    val icon = when (tab) {
        MainTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
        MainTab.ANALYTICS -> if (selected) Icons.Filled.BarChart else Icons.Outlined.BarChart
        MainTab.INVENTORY -> if (selected) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2
        MainTab.DEBTS -> if (selected) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
        MainTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    }
    Icon(
        imageVector = icon,
        contentDescription = tab.label,
        modifier = Modifier.size(23.dp)
    )
}
