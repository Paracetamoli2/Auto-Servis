package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Client
import com.example.data.ConsumedPartSelection
import com.example.data.InventoryPart
import com.example.data.OrderItemDraft
import com.example.data.PartCategory
import com.example.data.PurchaseOrder
import com.example.data.ServiceCategory
import com.example.data.ServiceRecord
import com.example.data.Supplier
import com.example.data.UiState
import com.example.data.WorkshopDataSource
import com.example.data.WorkshopSnapshot
import com.example.data.userFriendlyFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab(val label: String) {
    HOME("Kryesore"),
    ANALYTICS("Raporte"),
    INVENTORY("Inventari"),
    DEBTS("Detyrime"),
    SETTINGS("Cilësimet")
}

enum class DebtsSegment(val label: String) {
    SUPPLIERS("Furnitorë"),
    CLIENTS("Klientë")
}

enum class SupplierHistoryType(val label: String) {
    ALL("Të gjitha"),
    PAYMENTS("Pagesa"),
    ORDERS("Porosi")
}

enum class ReportPeriod(val label: String, val days: Int?) {
    TODAY("Sot", 1),
    WEEK("Kjo javë", 7),
    MONTH("Ky muaj", 30),
    ALL("Të gjitha", null)
}

class WorkshopViewModel(
    private val repository: WorkshopDataSource,
    private val currentUserId: String
) : ViewModel() {

    val workshopState: StateFlow<UiState<WorkshopSnapshot>> = repository
        .observeWorkshop(currentUserId)
        .map<WorkshopSnapshot, UiState<WorkshopSnapshot>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing workshop", rootError)
            emit(UiState.Error(userFriendlyFirestoreError(rootError)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _serviceSearch = MutableStateFlow("")
    val serviceSearch: StateFlow<String> = _serviceSearch.asStateFlow()

    private val _selectedServiceFilter = MutableStateFlow<ServiceCategory?>(null)
    val selectedServiceFilter: StateFlow<ServiceCategory?> = _selectedServiceFilter.asStateFlow()

    private val _reportPeriod = MutableStateFlow(ReportPeriod.WEEK)
    val reportPeriod: StateFlow<ReportPeriod> = _reportPeriod.asStateFlow()

    private val _inventorySearch = MutableStateFlow("")
    val inventorySearch: StateFlow<String> = _inventorySearch.asStateFlow()

    private val _inventoryFilterLowOnly = MutableStateFlow(false)
    val inventoryFilterLowOnly: StateFlow<Boolean> = _inventoryFilterLowOnly.asStateFlow()

    private val _inventoryCategoryFilter = MutableStateFlow<PartCategory?>(null)
    val inventoryCategoryFilter: StateFlow<PartCategory?> = _inventoryCategoryFilter.asStateFlow()

    private val _debtsSegment = MutableStateFlow(DebtsSegment.SUPPLIERS)
    val debtsSegment: StateFlow<DebtsSegment> = _debtsSegment.asStateFlow()

    private val _historyTypeFilter = MutableStateFlow(SupplierHistoryType.ALL)
    val historyTypeFilter: StateFlow<SupplierHistoryType> = _historyTypeFilter.asStateFlow()

    private val _historySupplierFilter = MutableStateFlow<String?>(null)
    val historySupplierFilter: StateFlow<String?> = _historySupplierFilter.asStateFlow()

    private val _historyPartFilter = MutableStateFlow<String?>(null)
    val historyPartFilter: StateFlow<String?> = _historyPartFilter.asStateFlow()

    private val _clientPaymentFilter = MutableStateFlow<String?>(null)
    val clientPaymentFilter: StateFlow<String?> = _clientPaymentFilter.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        ensureSeededOnce()
    }

    fun ensureSeededOnce() {
        viewModelScope.launch {
            val result = repository.ensureSeeded(currentUserId)
            result.onFailure { _messages.tryEmit(userFriendlyFirestoreError(it)) }
        }
    }

    fun showMessage(message: String) {
        _messages.tryEmit(message)
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun openLowStockInventory() {
        _inventoryFilterLowOnly.value = true
        _inventoryCategoryFilter.value = null
        _inventorySearch.value = ""
        _selectedTab.value = MainTab.INVENTORY
    }

    fun setServiceSearch(query: String) {
        _serviceSearch.value = query
    }

    fun setServiceFilter(category: ServiceCategory?) {
        _selectedServiceFilter.value = category
    }

    fun setReportPeriod(period: ReportPeriod) {
        _reportPeriod.value = period
    }

    fun setInventorySearch(query: String) {
        _inventorySearch.value = query
    }

    fun selectInventoryAll() {
        _inventoryFilterLowOnly.value = false
        _inventoryCategoryFilter.value = null
    }

    fun selectInventoryLowOnly() {
        _inventoryFilterLowOnly.value = true
        _inventoryCategoryFilter.value = null
    }

    fun selectInventoryCategory(category: PartCategory) {
        _inventoryFilterLowOnly.value = false
        _inventoryCategoryFilter.value = category
    }

    fun selectDebtsSegment(segment: DebtsSegment) {
        _debtsSegment.value = segment
    }

    fun selectHistoryType(type: SupplierHistoryType) {
        _historyTypeFilter.value = type
    }

    fun selectHistorySupplier(supplierId: String?) {
        _historySupplierFilter.value = supplierId
    }

    fun selectHistoryPart(partName: String?) {
        _historyPartFilter.value = partName
    }

    fun clearHistoryFilters() {
        _historyTypeFilter.value = SupplierHistoryType.ALL
        _historySupplierFilter.value = null
        _historyPartFilter.value = null
    }

    fun selectClientPaymentFilter(clientId: String?) {
        _clientPaymentFilter.value = clientId
    }

    private fun runMutation(
        successMessage: String,
        action: suspend () -> Result<Unit>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = action()
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit(successMessage)
            }.onFailure { error ->
                _messages.tryEmit(userFriendlyFirestoreError(error))
            }
        }
    }

    fun registerService(
        plate: String,
        ownerName: String,
        vehicleModel: String,
        vin: String,
        category: ServiceCategory,
        servicesText: String,
        amountLek: Long,
        paid: Boolean,
        existingClients: List<Client>,
        mileageKm: Long,
        nextServiceKm: Long,
        nextServiceDate: String,
        consumedParts: List<ConsumedPartSelection>,
        orderSupplier: Supplier? = null
    ) = runMutation(
        run {
            val shortageCount = consumedParts.count { it.orderShortageQty > 0L }
            val stockCount = consumedParts.count { it.deductFromStockQty > 0L }
            when {
                shortageCount > 0 && orderSupplier != null ->
                    "Shërbimi u ruajt · $shortageCount pjesë pa stok shkuan te porositë (${orderSupplier.name})."
                shortageCount > 0 ->
                    "Shërbimi u ruajt · $shortageCount pjesë janë pa stok (shtoni furnitor te Detyrime)."
                stockCount > 0 ->
                    "Shërbimi u ruajt · $stockCount pjesë u zbritën nga stoku."
                else -> "Shërbimi u regjistrua me sukses."
            }
        }
    ) {
        repository.registerService(
            userId = currentUserId,
            plate = plate,
            ownerName = ownerName,
            vehicleModel = vehicleModel,
            vin = vin,
            category = category,
            servicesText = servicesText,
            amountLek = amountLek,
            paid = paid,
            existingClients = existingClients,
            mileageKm = mileageKm,
            nextServiceKm = nextServiceKm,
            nextServiceDate = nextServiceDate,
            consumedParts = consumedParts,
            orderSupplier = orderSupplier
        )
    }

    fun updateService(
        service: ServiceRecord,
        plate: String,
        ownerName: String,
        vehicleModel: String,
        vin: String,
        category: ServiceCategory,
        servicesText: String,
        amountLek: Long,
        paid: Boolean,
        mileageKm: Long,
        nextServiceKm: Long,
        nextServiceDate: String,
        additionalConsumedParts: List<ConsumedPartSelection>,
        orderSupplier: Supplier? = null
    ) = runMutation(
        run {
            val shortageCount = additionalConsumedParts.count { it.orderShortageQty > 0L }
            val stockCount = additionalConsumedParts.count { it.deductFromStockQty > 0L }
            when {
                shortageCount > 0 && orderSupplier != null ->
                    "Shërbimi u përditësua · $shortageCount pjesë pa stok shkuan te porositë (${orderSupplier.name})."
                shortageCount > 0 ->
                    "Shërbimi u përditësua · $shortageCount pjesë janë pa stok (shtoni furnitor te Detyrime)."
                stockCount > 0 ->
                    "Shërbimi u përditësua · $stockCount pjesë u zbritën nga stoku."
                else -> "Shërbimi u përditësua me sukses."
            }
        }
    ) {
        repository.updateService(
            userId = currentUserId,
            service = service,
            plate = plate,
            ownerName = ownerName,
            vehicleModel = vehicleModel,
            vin = vin,
            category = category,
            servicesText = servicesText,
            amountLek = amountLek,
            paid = paid,
            mileageKm = mileageKm,
            nextServiceKm = nextServiceKm,
            nextServiceDate = nextServiceDate,
            additionalConsumedParts = additionalConsumedParts,
            orderSupplier = orderSupplier
        )
    }

    fun markServicePaid(service: ServiceRecord, clients: List<Client>) =
        runMutation("Shërbimi u shënua si i paguar.") {
            val matched = clients.firstOrNull { it.id == service.clientId }
                ?: clients.firstOrNull { it.name.equals(service.ownerName, ignoreCase = true) }
            repository.markServicePaid(currentUserId, service, matched)
        }

    fun deleteService(serviceId: String) =
        runMutation("Regjistrimi u fshi.") {
            repository.deleteService(currentUserId, serviceId)
        }

    fun savePart(
        existingPartId: String?,
        name: String,
        description: String,
        oemCode: String,
        category: PartCategory,
        unitLabel: String,
        quantity: Long,
        minQuantity: Long,
        unitPriceLek: Long
    ) = runMutation(
        if (existingPartId.isNullOrBlank()) "Pjesa u shtua në inventar." else "Pjesa u përditësua."
    ) {
        repository.upsertPart(
            userId = currentUserId,
            existingPartId = existingPartId,
            name = name,
            description = description,
            oemCode = oemCode,
            category = category,
            unitLabel = unitLabel,
            quantity = quantity,
            minQuantity = minQuantity,
            unitPriceLek = unitPriceLek
        )
    }

    fun deletePart(partId: String) =
        runMutation("Pjesa u fshi nga inventari.") {
            repository.deletePart(currentUserId, partId)
        }

    fun createPurchaseOrder(
        items: List<OrderItemDraft>,
        supplier: Supplier,
        existingInventory: List<InventoryPart>,
        vin: String = "",
        vinPhotoBase64: String = ""
    ) = runMutation(
        if (items.size > 1) "Porosia me ${items.size} pjesë u krijua te ${supplier.name}."
        else "Porosia u krijua te ${supplier.name}."
    ) {
        repository.createPurchaseOrder(currentUserId, items, supplier, existingInventory, vin, vinPhotoBase64)
    }

    fun receiveOrder(
        order: PurchaseOrder,
        parts: List<InventoryPart>,
        suppliers: List<Supplier>
    ) = runMutation("Porosia u pranua në inventar.") {
        val supplier = suppliers.firstOrNull { it.id == order.supplierId }
        repository.receivePurchaseOrder(currentUserId, order, parts, supplier)
    }

    fun updatePurchaseOrderVin(
        orderId: String,
        vin: String,
        vinPhotoBase64: String,
        showToast: Boolean = true
    ) = viewModelScope.launch {
        _isBusy.value = true
        val result = repository.updatePurchaseOrderVin(currentUserId, orderId, vin, vinPhotoBase64)
        _isBusy.value = false
        result.onSuccess {
            if (showToast) {
                _messages.tryEmit(
                    if (vinPhotoBase64.isNotBlank()) "VIN dhe fotoja u ruajtën te porosia."
                    else "Numri VIN u ruajt te porosia."
                )
            }
        }.onFailure { error ->
            _messages.tryEmit(userFriendlyFirestoreError(error))
        }
    }

    fun deleteOrder(orderId: String) =
        runMutation("Porosia u fshi.") {
            repository.deletePurchaseOrder(currentUserId, orderId)
        }

    fun paySupplier(
        supplier: Supplier,
        amountLek: Long,
        relatedPartName: String = "",
        relatedOrderId: String = "",
        note: String = "",
        receiptBase64: String = ""
    ) = runMutation("Pagesa ndaj ${supplier.name} u ruajt në historik.") {
        repository.recordSupplierPayment(
            userId = currentUserId,
            supplier = supplier,
            amountLek = amountLek,
            relatedPartName = relatedPartName,
            relatedOrderId = relatedOrderId,
            note = note,
            receiptBase64 = receiptBase64
        )
    }

    fun updateSupplierPaymentReceipt(
        paymentId: String,
        note: String,
        receiptBase64: String,
        relatedPartName: String
    ) = runMutation("Mandati u përditësua.") {
        repository.updateSupplierPaymentReceipt(
            userId = currentUserId,
            paymentId = paymentId,
            note = note,
            receiptBase64 = receiptBase64,
            relatedPartName = relatedPartName
        )
    }

    fun deleteSupplierPayment(paymentId: String) =
        runMutation("Regjistrimi i pagesës u fshi.") {
            repository.deleteSupplierPayment(currentUserId, paymentId)
        }

    fun addSupplier(name: String, phone: String, city: String, initialDebtLek: Long) =
        runMutation("Furnitori u shtua.") {
            repository.addSupplier(currentUserId, name, phone, city, initialDebtLek)
        }

    fun deleteSupplier(supplierId: String) =
        runMutation("Furnitori u fshi.") {
            repository.deleteSupplier(currentUserId, supplierId)
        }

    fun collectClientPayment(client: Client, amountLek: Long, note: String = "") =
        runMutation("Pagesa nga ${client.name} u ruajt në historik.") {
            repository.recordClientPayment(currentUserId, client, amountLek, note)
        }

    fun deleteClientPayment(paymentId: String) =
        runMutation("Regjistrimi i arkëtimit u fshi.") {
            repository.deleteClientPayment(currentUserId, paymentId)
        }

    fun addClient(name: String, vehicleInfo: String, initialDebtLek: Long) =
        runMutation("Klienti u shtua.") {
            repository.addClient(currentUserId, name, vehicleInfo, initialDebtLek)
        }

    fun deleteClient(clientId: String) =
        runMutation("Klienti u fshi.") {
            repository.deleteClient(currentUserId, clientId)
        }

    fun saveWorkshopSettings(
        workshopName: String,
        dailyGoalLek: Long,
        usingSampleData: Boolean
    ) = runMutation("Cilësimet u ruajtën.") {
        repository.updateWorkshopSettings(
            userId = currentUserId,
            workshopName = workshopName,
            dailyGoalLek = dailyGoalLek,
            usingSampleData = usingSampleData
        )
    }

    fun resetSampleData() =
        runMutation("Të dhënat shembull u rikthyen.") {
            repository.resetSampleData(currentUserId)
        }

    private companion object {
        const val TAG = "WorkshopVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
