package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

class LocalGuestRepository(context: Context) : WorkshopDataSource {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutex = Mutex()

    private val state = MutableStateFlow(loadOrSeed())

    override fun observeWorkshop(userId: String): Flow<WorkshopSnapshot> = state.asStateFlow()

    override suspend fun ensureSeeded(userId: String): Result<Unit> = Result.success(Unit)

    override suspend fun resetSampleData(userId: String): Result<Unit> = mutate {
        buildSampleSnapshot()
    }

    override suspend fun updateWorkshopSettings(
        userId: String,
        workshopName: String,
        dailyGoalLek: Long,
        usingSampleData: Boolean
    ): Result<Unit> = mutate { snap ->
        val cleanName = workshopName.trim().take(80)
        require(cleanName.isNotEmpty()) { "Emri i servisit nuk mund të jetë bosh." }
        require(dailyGoalLek in 1L..100_000_000L) { "Synimi ditor duhet të jetë pozitiv." }
        snap.copy(
            settings = snap.settings.copy(
                workshopName = cleanName,
                dailyGoalLek = dailyGoalLek,
                usingSampleData = usingSampleData,
                updatedAt = Timestamp.now()
            )
        )
    }

    override suspend fun registerService(
        userId: String,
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
        orderSupplier: Supplier?
    ): Result<Unit> = mutate { snap ->
        val cleanPlate = plate.trim().uppercase().take(20)
        val cleanOwner = ownerName.trim().take(80)
        val cleanModel = vehicleModel.trim().take(80)
        val cleanVin = vin.trim().uppercase().take(30)
        val cleanDesc = servicesText.trim().take(160)
        val cleanNextDate = nextServiceDate.trim().take(10)
        val safeParts = consumedParts.filter { it.partName.trim().isNotEmpty() && it.quantity > 0L }
        val partsSummary = safeParts.joinToString(", ") { sel ->
            if (sel.orderShortageQty > 0L && sel.deductFromStockQty == 0L) {
                "${sel.partName.trim()} x${sel.quantity} (porosi)"
            } else if (sel.orderShortageQty > 0L) {
                "${sel.partName.trim()} x${sel.quantity} (${sel.orderShortageQty} porosi)"
            } else {
                "${sel.partName.trim()} x${sel.quantity}"
            }
        }.take(280)

        require(cleanPlate.length >= 2) { "Targa duhet të ketë të paktën 2 karaktere." }
        require(cleanOwner.isNotEmpty()) { "Emri i pronarit është i detyrueshëm." }
        require(cleanModel.isNotEmpty()) { "Modeli i mjetit është i detyrueshëm." }
        require(cleanDesc.isNotEmpty()) { "Përshkrimi i shërbimit është i detyrueshëm." }
        require(amountLek in 0L..50_000_000L) { "Shuma nuk është e vlefshme." }

        val now = Timestamp.now()
        val matched = snap.clients.firstOrNull { it.name.equals(cleanOwner, ignoreCase = true) }
        val clientId: String
        val nextClients: List<Client>

        if (matched != null) {
            clientId = matched.id
            nextClients = if (!paid && amountLek > 0L) {
                snap.clients.map {
                    if (it.id == matched.id) {
                        it.copy(
                            debtLek = (it.debtLek + amountLek).coerceAtMost(100_000_000L),
                            updatedAt = now
                        )
                    } else it
                }
            } else snap.clients
        } else {
            clientId = newId("cli")
            val newClient = Client(
                id = clientId,
                name = cleanOwner.take(100),
                vehicleInfo = "$cleanModel · $cleanPlate".take(120),
                debtLek = if (paid) 0L else amountLek.coerceAtMost(100_000_000L),
                createdAt = now,
                updatedAt = now
            )
            nextClients = (snap.clients + newClient)
                .sortedWith(compareByDescending<Client> { it.debtLek }.thenBy { it.name.lowercase() })
        }

        val clientCode = generateClientCode()
        val newService = ServiceRecord(
            id = newId("svc"),
            plate = cleanPlate,
            ownerName = cleanOwner,
            vehicleModel = cleanModel,
            vin = cleanVin,
            category = category.name,
            servicesText = cleanDesc,
            amountLek = amountLek,
            paid = paid,
            clientId = clientId,
            dateBucket = dateBucketForDaysAgo(0),
            mileageKm = mileageKm.coerceIn(0L, 5_000_000L),
            nextServiceKm = nextServiceKm.coerceIn(0L, 5_000_000L),
            nextServiceDate = cleanNextDate,
            consumedPartsSummary = partsSummary,
            clientCode = clientCode,
            createdAt = now,
            updatedAt = now
        )
        val nextServices = (listOf(newService) + snap.services).sortedServices()

        val decrementMap = safeParts
            .filter { it.part != null && it.part.id.isNotBlank() && it.deductFromStockQty > 0L }
            .groupBy { it.part!!.id }
            .mapValues { (_, list) -> list.sumOf { it.deductFromStockQty } }
        val nextInventory = if (decrementMap.isNotEmpty()) {
            snap.inventory.map { part ->
                val dec = decrementMap[part.id] ?: 0L
                if (dec > 0L) part.copy(quantity = (part.quantity - dec).coerceAtLeast(0L), updatedAt = now) else part
            }.sortedInventory()
        } else snap.inventory

        val nextClientPayments = if (paid && amountLek > 0L) {
            listOf(
                ClientPayment(
                    id = newId("cpay"),
                    clientId = clientId,
                    clientName = cleanOwner.take(100),
                    amountLek = amountLek,
                    note = "$cleanPlate · $cleanDesc".take(200),
                    dateBucket = dateBucketForDaysAgo(0),
                    createdAt = now,
                    updatedAt = now
                )
            ) + snap.clientPayments
        } else snap.clientPayments

        val nowMs = System.currentTimeMillis()
        val shortageItems = safeParts.filter { it.orderShortageQty > 0L }.mapIndexed { idx, sel ->
            PurchaseOrderItem(
                partId = sel.resolvedPartId.ifBlank { "custom_${nowMs}_$idx" },
                partName = sel.partName.trim().take(100),
                quantity = sel.orderShortageQty.coerceIn(1L, 100_000L),
                unitLabel = sel.unitLabel.trim().take(20).ifEmpty { "copë" },
                unitCostLek = sel.unitPriceLek.coerceIn(0L, 50_000_000L)
            )
        }
        val newOrders = if (orderSupplier != null && orderSupplier.id.isNotBlank() && shortageItems.isNotEmpty()) {
            val firstItem = shortageItems.first()
            val summaryPartName = if (shortageItems.size == 1) {
                firstItem.partName
            } else {
                shortageItems.joinToString(", ") { it.partName }.take(100)
            }
            listOf(
                PurchaseOrder(
                    id = newId("po"),
                    poCode = generatePoCode().take(30),
                    partId = firstItem.partId,
                    partName = summaryPartName,
                    quantity = shortageItems.sumOf { it.quantity }.coerceIn(1L, 100_000L),
                    unitLabel = firstItem.unitLabel,
                    supplierId = orderSupplier.id,
                    supplierName = orderSupplier.name.trim().take(100),
                    totalCostLek = shortageItems.sumOf { it.subtotalLek }.coerceIn(0L, 100_000_000L),
                    status = OrderStatus.PENDING.name,
                    items = shortageItems,
                    vin = cleanVin,
                    serviceId = newService.id,
                    clientCode = clientCode,
                    clientName = cleanOwner.take(100),
                    vehiclePlate = cleanPlate,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else emptyList()

        snap.copy(
            services = nextServices,
            clients = nextClients,
            inventory = nextInventory,
            purchaseOrders = newOrders + snap.purchaseOrders,
            clientPayments = nextClientPayments
        )
    }

    override suspend fun updateService(
        userId: String,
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
        orderSupplier: Supplier?
    ): Result<Unit> = mutate { snap ->
        val cleanPlate = plate.trim().uppercase().take(20)
        val cleanOwner = ownerName.trim().take(80)
        val cleanModel = vehicleModel.trim().take(80)
        val cleanVin = vin.trim().uppercase().take(30)
        val cleanDesc = servicesText.trim().take(160)
        val cleanNextDate = nextServiceDate.trim().take(10)
        val safeParts = additionalConsumedParts.filter { it.partName.trim().isNotEmpty() && it.quantity > 0L }
        val extraSummary = safeParts.joinToString(", ") { sel ->
            if (sel.orderShortageQty > 0L && sel.deductFromStockQty == 0L) {
                "${sel.partName.trim()} x${sel.quantity} (porosi)"
            } else if (sel.orderShortageQty > 0L) {
                "${sel.partName.trim()} x${sel.quantity} (${sel.orderShortageQty} porosi)"
            } else {
                "${sel.partName.trim()} x${sel.quantity}"
            }
        }
        val mergedSummary = listOf(service.consumedPartsSummary, extraSummary)
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .take(280)

        require(cleanPlate.length >= 2) { "Targa duhet të ketë të paktën 2 karaktere." }
        require(cleanOwner.isNotEmpty()) { "Emri i pronarit është i detyrueshëm." }
        require(cleanModel.isNotEmpty()) { "Modeli i mjetit është i detyrueshëm." }
        require(cleanDesc.isNotEmpty()) { "Përshkrimi i shërbimit është i detyrueshëm." }
        require(amountLek in 0L..50_000_000L) { "Shuma nuk është e vlefshme." }

        val clientCode = service.clientCode.ifBlank { generateClientCode() }
        val now = Timestamp.now()
        val nextServices = snap.services.map {
            if (it.id == service.id) {
                it.copy(
                    plate = cleanPlate,
                    ownerName = cleanOwner,
                    vehicleModel = cleanModel,
                    vin = cleanVin,
                    category = category.name,
                    servicesText = cleanDesc,
                    amountLek = amountLek,
                    paid = paid,
                    mileageKm = mileageKm.coerceIn(0L, 5_000_000L),
                    nextServiceKm = nextServiceKm.coerceIn(0L, 5_000_000L),
                    nextServiceDate = cleanNextDate,
                    consumedPartsSummary = mergedSummary,
                    clientCode = clientCode,
                    updatedAt = now
                )
            } else it
        }.sortedServices()

        val decrementMap = safeParts
            .filter { it.part != null && it.part.id.isNotBlank() && it.deductFromStockQty > 0L }
            .groupBy { it.part!!.id }
            .mapValues { (_, list) -> list.sumOf { it.deductFromStockQty } }
        val nextInventory = if (decrementMap.isNotEmpty()) {
            snap.inventory.map { part ->
                val dec = decrementMap[part.id] ?: 0L
                if (dec > 0L) part.copy(quantity = (part.quantity - dec).coerceAtLeast(0L), updatedAt = now) else part
            }.sortedInventory()
        } else snap.inventory

        val nowMs = System.currentTimeMillis()
        val shortageItems = safeParts.filter { it.orderShortageQty > 0L }.mapIndexed { idx, sel ->
            PurchaseOrderItem(
                partId = sel.resolvedPartId.ifBlank { "custom_${nowMs}_$idx" },
                partName = sel.partName.trim().take(100),
                quantity = sel.orderShortageQty.coerceIn(1L, 100_000L),
                unitLabel = sel.unitLabel.trim().take(20).ifEmpty { "copë" },
                unitCostLek = sel.unitPriceLek.coerceIn(0L, 50_000_000L)
            )
        }
        val newOrders = if (orderSupplier != null && orderSupplier.id.isNotBlank() && shortageItems.isNotEmpty()) {
            val firstItem = shortageItems.first()
            val summaryPartName = if (shortageItems.size == 1) {
                firstItem.partName
            } else {
                shortageItems.joinToString(", ") { it.partName }.take(100)
            }
            listOf(
                PurchaseOrder(
                    id = newId("po"),
                    poCode = generatePoCode().take(30),
                    partId = firstItem.partId,
                    partName = summaryPartName,
                    quantity = shortageItems.sumOf { it.quantity }.coerceIn(1L, 100_000L),
                    unitLabel = firstItem.unitLabel,
                    supplierId = orderSupplier.id,
                    supplierName = orderSupplier.name.trim().take(100),
                    totalCostLek = shortageItems.sumOf { it.subtotalLek }.coerceIn(0L, 100_000_000L),
                    status = OrderStatus.PENDING.name,
                    items = shortageItems,
                    vin = cleanVin,
                    serviceId = service.id,
                    clientCode = clientCode,
                    clientName = cleanOwner.take(100),
                    vehiclePlate = cleanPlate,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else emptyList()

        snap.copy(
            services = nextServices,
            inventory = nextInventory,
            purchaseOrders = newOrders + snap.purchaseOrders
        )
    }

    override suspend fun markServicePaid(
        userId: String,
        service: ServiceRecord,
        client: Client?
    ): Result<Unit> = mutate { snap ->
        val now = Timestamp.now()
        val nextServices = snap.services.map {
            if (it.id == service.id) it.copy(paid = true, updatedAt = now) else it
        }
        val targetClientId = client?.id ?: service.clientId
        val nextClients = snap.clients.map {
            if (it.id == targetClientId && it.debtLek > 0L) {
                it.copy(
                    debtLek = (it.debtLek - service.amountLek).coerceAtLeast(0L),
                    updatedAt = now
                )
            } else it
        }.sortedWith(compareByDescending<Client> { it.debtLek }.thenBy { it.name.lowercase() })

        val nextClientPayments = if (targetClientId.isNotBlank() && service.amountLek > 0L) {
            listOf(
                ClientPayment(
                    id = newId("cpay"),
                    clientId = targetClientId,
                    clientName = service.ownerName.take(100),
                    amountLek = service.amountLek,
                    note = "Shlyerje: ${service.plate} · ${service.servicesText}".take(200),
                    dateBucket = dateBucketForDaysAgo(0),
                    createdAt = now,
                    updatedAt = now
                )
            ) + snap.clientPayments
        } else snap.clientPayments

        snap.copy(services = nextServices, clients = nextClients, clientPayments = nextClientPayments)
    }

    override suspend fun deleteService(userId: String, serviceId: String): Result<Unit> = mutate { snap ->
        snap.copy(services = snap.services.filterNot { it.id == serviceId })
    }

    override suspend fun upsertPart(
        userId: String,
        existingPartId: String?,
        name: String,
        description: String,
        oemCode: String,
        category: PartCategory,
        unitLabel: String,
        quantity: Long,
        minQuantity: Long,
        unitPriceLek: Long
    ): Result<Unit> = mutate { snap ->
        val cleanName = name.trim().take(100)
        val cleanDesc = description.trim().take(160)
        val cleanOem = oemCode.trim().uppercase().take(40)
        val cleanUnit = unitLabel.trim().lowercase().take(20).ifEmpty { "copë" }

        require(cleanName.isNotEmpty()) { "Emri i pjesës është i detyrueshëm." }
        require(cleanOem.isNotEmpty()) { "Kodi OEM është i detyrueshëm." }
        require(quantity in 0L..1_000_000L) { "Sasia nuk është e vlefshme." }
        require(minQuantity in 0L..1_000_000L) { "Minimumi nuk është i vlefshëm." }
        require(unitPriceLek in 0L..50_000_000L) { "Çmimi nuk është i vlefshëm." }

        val now = Timestamp.now()
        val nextInventory = if (existingPartId.isNullOrBlank()) {
            val part = InventoryPart(
                id = newId("part"),
                name = cleanName,
                description = cleanDesc,
                oemCode = cleanOem,
                category = category.name,
                unitLabel = cleanUnit,
                quantity = quantity,
                minQuantity = minQuantity,
                unitPriceLek = unitPriceLek,
                createdAt = now,
                updatedAt = now
            )
            snap.inventory + part
        } else {
            snap.inventory.map {
                if (it.id == existingPartId) {
                    it.copy(
                        name = cleanName,
                        description = cleanDesc,
                        oemCode = cleanOem,
                        category = category.name,
                        unitLabel = cleanUnit,
                        quantity = quantity,
                        minQuantity = minQuantity,
                        unitPriceLek = unitPriceLek,
                        updatedAt = now
                    )
                } else it
            }
        }.sortedInventory()

        snap.copy(inventory = nextInventory)
    }

    override suspend fun deletePart(userId: String, partId: String): Result<Unit> = mutate { snap ->
        snap.copy(inventory = snap.inventory.filterNot { it.id == partId })
    }

    override suspend fun createPurchaseOrder(
        userId: String,
        items: List<OrderItemDraft>,
        supplier: Supplier,
        existingInventory: List<InventoryPart>,
        vin: String,
        vinPhotoBase64: String
    ): Result<Unit> = mutate { snap ->
        require(supplier.id.isNotBlank()) { "Zgjidhni një furnitor." }
        val validDrafts = items.filter { it.partName.trim().isNotEmpty() && it.quantity >= 1L }
        require(validDrafts.isNotEmpty()) { "Shtoni të paktën një pjesë në porosi." }
        require(validDrafts.size <= 50) { "Një porosi mund të ketë maksimumi 50 pjesë." }
        val cleanVin = vin.trim().uppercase().take(30)
        require(vinPhotoBase64.length <= 450_000) { "Fotoja e VIN është shumë e madhe." }

        val now = Timestamp.now()
        val workingInventory = snap.inventory.toMutableList()
        val resolvedItems = mutableListOf<PurchaseOrderItem>()

        validDrafts.forEachIndexed { idx, draft ->
            val cleanName = draft.partName.trim().take(100)
            val cleanUnit = draft.unitLabel.trim().lowercase().take(20).ifEmpty { "copë" }
            val cleanQty = draft.quantity.coerceIn(1L, 100_000L)
            val cleanUnitCost = draft.unitCostLek.coerceIn(0L, 50_000_000L)

            val matched = draft.partId.takeIf { it.isNotBlank() }?.let { pid ->
                workingInventory.firstOrNull { it.id == pid }
            } ?: workingInventory.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }

            val resolvedPart = matched ?: run {
                val oemSuffix = ((System.currentTimeMillis() + idx) % 90_000L + 10_000L).toString()
                val newPart = InventoryPart(
                    id = newId("part"),
                    name = cleanName,
                    description = "Ruajtur nga porosia",
                    oemCode = "POR-$oemSuffix",
                    category = PartCategory.TJERA.name,
                    unitLabel = cleanUnit,
                    quantity = 0L,
                    minQuantity = 1L,
                    unitPriceLek = cleanUnitCost,
                    createdAt = now,
                    updatedAt = now
                )
                workingInventory.add(newPart)
                newPart
            }

            resolvedItems.add(
                PurchaseOrderItem(
                    partId = resolvedPart.id,
                    partName = cleanName,
                    quantity = cleanQty,
                    unitLabel = cleanUnit,
                    unitCostLek = cleanUnitCost
                )
            )
        }

        val totalQty = resolvedItems.sumOf { it.quantity }.coerceIn(1L, 100_000L)
        val totalCost = resolvedItems.sumOf { it.quantity * it.unitCostLek }.coerceIn(0L, 100_000_000L)
        val firstItem = resolvedItems.first()
        val summaryName = if (resolvedItems.size == 1) {
            firstItem.partName
        } else {
            resolvedItems.joinToString(", ") { it.partName }.take(100)
        }
        val summaryUnit = if (resolvedItems.size == 1) firstItem.unitLabel else "copë"

        val order = PurchaseOrder(
            id = newId("po"),
            poCode = generatePoCode(),
            partId = firstItem.partId,
            partName = summaryName,
            quantity = totalQty,
            unitLabel = summaryUnit,
            supplierId = supplier.id,
            supplierName = supplier.name.take(100),
            totalCostLek = totalCost,
            status = OrderStatus.PENDING.name,
            items = resolvedItems,
            vin = cleanVin,
            vinPhotoBase64 = vinPhotoBase64,
            createdAt = now,
            updatedAt = now
        )
        snap.copy(
            inventory = workingInventory.sortedInventory(),
            purchaseOrders = listOf(order) + snap.purchaseOrders
        )
    }

    override suspend fun receivePurchaseOrder(
        userId: String,
        order: PurchaseOrder,
        allParts: List<InventoryPart>,
        supplier: Supplier?
    ): Result<Unit> = mutate { snap ->
        require(order.statusEnum == OrderStatus.PENDING) { "Porosia është pranuar tashmë." }
        val now = Timestamp.now()
        val nextOrders = snap.purchaseOrders.map {
            if (it.id == order.id) it.copy(status = OrderStatus.RECEIVED.name, updatedAt = now) else it
        }

        val deltaByPartId = mutableMapOf<String, Long>()
        for (item in order.resolvedItems) {
            val matched = item.partId.takeIf { it.isNotBlank() }?.let { pid ->
                snap.inventory.firstOrNull { it.id == pid }
            } ?: snap.inventory.firstOrNull { it.name.equals(item.partName, ignoreCase = true) }
            if (matched != null) {
                deltaByPartId[matched.id] = (deltaByPartId[matched.id] ?: 0L) + item.quantity
            }
        }

        val nextInventory = snap.inventory.map { part ->
            val delta = deltaByPartId[part.id] ?: 0L
            if (delta > 0L) {
                part.copy(
                    quantity = (part.quantity + delta).coerceAtMost(1_000_000L),
                    updatedAt = now
                )
            } else part
        }.sortedInventory()
        val nextSuppliers = snap.suppliers.map {
            if (it.id == order.supplierId && order.totalCostLek > 0L) {
                it.copy(
                    debtLek = (it.debtLek + order.totalCostLek).coerceAtMost(100_000_000L),
                    updatedAt = now
                )
            } else it
        }.sortedByDescending { it.debtLek }

        snap.copy(
            purchaseOrders = nextOrders,
            inventory = nextInventory,
            suppliers = nextSuppliers
        )
    }

    override suspend fun updatePurchaseOrderVin(
        userId: String,
        orderId: String,
        vin: String,
        vinPhotoBase64: String
    ): Result<Unit> = mutate { snap ->
        require(vinPhotoBase64.length <= 450_000) { "Fotoja e VIN është shumë e madhe." }
        val cleanVin = vin.trim().uppercase().take(30)
        val now = Timestamp.now()
        snap.copy(
            purchaseOrders = snap.purchaseOrders.map { order ->
                if (order.id == orderId && order.statusEnum == OrderStatus.PENDING) {
                    order.copy(
                        vin = cleanVin,
                        vinPhotoBase64 = vinPhotoBase64,
                        updatedAt = now
                    )
                } else order
            }
        )
    }

    override suspend fun deletePurchaseOrder(userId: String, orderId: String): Result<Unit> = mutate { snap ->
        snap.copy(purchaseOrders = snap.purchaseOrders.filterNot { it.id == orderId })
    }

    override suspend fun recordSupplierPayment(
        userId: String,
        supplier: Supplier,
        amountLek: Long,
        relatedPartName: String,
        relatedOrderId: String,
        note: String,
        receiptBase64: String
    ): Result<Unit> = mutate { snap ->
        require(amountLek in 1L..supplier.debtLek) { "Shuma duhet të jetë midis 1 dhe borxhit aktual." }
        require(receiptBase64.length <= 450_000) { "Fotoja e mandatit është shumë e madhe." }
        val now = Timestamp.now()
        val nextSuppliers = snap.suppliers.map {
            if (it.id == supplier.id) {
                it.copy(debtLek = (it.debtLek - amountLek).coerceAtLeast(0L), updatedAt = now)
            } else it
        }.sortedByDescending { it.debtLek }
        val payment = SupplierPayment(
            id = newId("pay"),
            supplierId = supplier.id,
            supplierName = supplier.name.take(100),
            relatedPartName = relatedPartName.trim().take(100),
            relatedOrderId = relatedOrderId.trim().take(128),
            amountLek = amountLek,
            note = note.trim().take(200),
            receiptBase64 = receiptBase64,
            dateBucket = dateBucketForDaysAgo(0),
            createdAt = now,
            updatedAt = now
        )
        snap.copy(
            suppliers = nextSuppliers,
            supplierPayments = (listOf(payment) + snap.supplierPayments)
        )
    }

    override suspend fun updateSupplierPaymentReceipt(
        userId: String,
        paymentId: String,
        note: String,
        receiptBase64: String,
        relatedPartName: String
    ): Result<Unit> = mutate { snap ->
        require(receiptBase64.length <= 450_000) { "Fotoja e mandatit është shumë e madhe." }
        val now = Timestamp.now()
        snap.copy(
            supplierPayments = snap.supplierPayments.map {
                if (it.id == paymentId) {
                    it.copy(
                        note = note.trim().take(200),
                        receiptBase64 = receiptBase64,
                        relatedPartName = relatedPartName.trim().take(100),
                        updatedAt = now
                    )
                } else it
            }
        )
    }

    override suspend fun deleteSupplierPayment(
        userId: String,
        paymentId: String
    ): Result<Unit> = mutate { snap ->
        snap.copy(supplierPayments = snap.supplierPayments.filterNot { it.id == paymentId })
    }

    override suspend fun addSupplier(
        userId: String,
        name: String,
        phone: String,
        city: String,
        initialDebtLek: Long
    ): Result<Unit> = mutate { snap ->
        val cleanName = name.trim().take(100)
        require(cleanName.isNotEmpty()) { "Emri i furnitorit është i detyrueshëm." }
        require(initialDebtLek in 0L..100_000_000L)
        val now = Timestamp.now()
        val supplier = Supplier(
            id = newId("sup"),
            name = cleanName,
            phone = phone.trim().take(40),
            city = city.trim().take(60),
            debtLek = initialDebtLek,
            createdAt = now,
            updatedAt = now
        )
        snap.copy(suppliers = (snap.suppliers + supplier).sortedByDescending { it.debtLek })
    }

    override suspend fun deleteSupplier(
        userId: String,
        supplierId: String
    ): Result<Unit> = mutate { snap ->
        snap.copy(suppliers = snap.suppliers.filterNot { it.id == supplierId })
    }

    override suspend fun recordClientPayment(
        userId: String,
        client: Client,
        amountLek: Long,
        note: String
    ): Result<Unit> = mutate { snap ->
        require(amountLek in 1L..client.debtLek) { "Shuma duhet të jetë midis 1 dhe borxhit aktual." }
        val now = Timestamp.now()
        val nextClients = snap.clients.map {
            if (it.id == client.id) {
                it.copy(debtLek = (it.debtLek - amountLek).coerceAtLeast(0L), updatedAt = now)
            } else it
        }.sortedWith(compareByDescending<Client> { it.debtLek }.thenBy { it.name.lowercase() })
        val payment = ClientPayment(
            id = newId("cpay"),
            clientId = client.id,
            clientName = client.name.take(100),
            amountLek = amountLek,
            note = note.trim().take(200),
            dateBucket = dateBucketForDaysAgo(0),
            createdAt = now,
            updatedAt = now
        )
        snap.copy(clients = nextClients, clientPayments = listOf(payment) + snap.clientPayments)
    }

    override suspend fun deleteClientPayment(
        userId: String,
        paymentId: String
    ): Result<Unit> = mutate { snap ->
        snap.copy(clientPayments = snap.clientPayments.filterNot { it.id == paymentId })
    }

    override suspend fun addClient(
        userId: String,
        name: String,
        vehicleInfo: String,
        initialDebtLek: Long
    ): Result<Unit> = mutate { snap ->
        val cleanName = name.trim().take(100)
        require(cleanName.isNotEmpty()) { "Emri i klientit është i detyrueshëm." }
        require(initialDebtLek in 0L..100_000_000L)
        val now = Timestamp.now()
        val client = Client(
            id = newId("cli"),
            name = cleanName,
            vehicleInfo = vehicleInfo.trim().take(120),
            debtLek = initialDebtLek,
            createdAt = now,
            updatedAt = now
        )
        val nextClients = (snap.clients + client)
            .sortedWith(compareByDescending<Client> { it.debtLek }.thenBy { it.name.lowercase() })
        snap.copy(clients = nextClients)
    }

    override suspend fun deleteClient(
        userId: String,
        clientId: String
    ): Result<Unit> = mutate { snap ->
        snap.copy(clients = snap.clients.filterNot { it.id == clientId })
    }

    private suspend fun mutate(transform: (WorkshopSnapshot) -> WorkshopSnapshot): Result<Unit> =
        try {
            mutex.withLock {
                val updated = transform(state.value)
                state.value = updated
                persist(updated)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(10)}"

    private fun List<ServiceRecord>.sortedServices() = sortedWith(
        compareByDescending<ServiceRecord> { it.dateBucket }
            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
    )

    private fun List<InventoryPart>.sortedInventory() = sortedWith(
        compareByDescending<InventoryPart> { it.belowMinimum }
            .thenBy { it.name.lowercase() }
    )

    private fun loadOrSeed(): WorkshopSnapshot {
        val raw = prefs.getString(KEY_SNAPSHOT, null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { decodeSnapshot(raw) }.getOrNull()
            if (decoded != null) return decoded
        }
        val seeded = buildSampleSnapshot()
        persist(seeded)
        return seeded
    }

    private fun buildSampleSnapshot(): WorkshopSnapshot {
        val now = Timestamp.now()
        val settings = WorkshopSettings(
            id = "workshop",
            workshopName = "Auto Servis Kopaci",
            dailyGoalLek = 80_000L,
            seeded = true,
            usingSampleData = true,
            createdAt = now,
            updatedAt = now
        )
        val parts = SampleData.parts.map {
            InventoryPart(
                id = it.id,
                name = it.name,
                description = it.description,
                oemCode = it.oemCode,
                category = it.category.name,
                unitLabel = it.unitLabel,
                quantity = it.quantity,
                minQuantity = it.minQuantity,
                unitPriceLek = it.unitPriceLek,
                createdAt = now,
                updatedAt = now
            )
        }.sortedInventory()
        val suppliers = SampleData.suppliers.map {
            Supplier(it.id, it.name, it.phone, it.city, it.debtLek, now, now)
        }.sortedByDescending { it.debtLek }
        val clients = SampleData.clients.map {
            Client(it.id, it.name, it.vehicleInfo, it.debtLek, now, now)
        }.sortedWith(compareByDescending<Client> { it.debtLek }.thenBy { it.name.lowercase() })
        val services = SampleData.services.mapIndexed { idx, it ->
            val ts = timestampForDaysAgo(it.daysAgo, hourOfDay = (9 + idx * 2).coerceAtMost(18), minute = (idx * 15) % 60)
            ServiceRecord(
                id = it.id,
                plate = it.plate,
                ownerName = it.ownerName,
                vehicleModel = it.vehicleModel,
                vin = it.vin,
                category = it.category.name,
                servicesText = it.servicesText,
                amountLek = it.amountLek,
                paid = it.paid,
                clientId = it.clientId,
                dateBucket = dateBucketForDaysAgo(it.daysAgo),
                mileageKm = it.mileageKm,
                nextServiceKm = it.nextServiceKm,
                nextServiceDate = it.nextServiceDate,
                consumedPartsSummary = it.consumedPartsSummary,
                createdAt = ts,
                updatedAt = ts
            )
        }.sortedServices()
        val orders = SampleData.purchaseOrders.mapIndexed { idx, it ->
            val ts = timestampForDaysAgo(idx + 1, hourOfDay = 11, minute = 20)
            PurchaseOrder(
                id = it.id,
                poCode = it.poCode,
                partId = it.partId,
                partName = it.partName,
                quantity = it.quantity,
                unitLabel = it.unitLabel,
                supplierId = it.supplierId,
                supplierName = it.supplierName,
                totalCostLek = it.totalCostLek,
                status = OrderStatus.PENDING.name,
                createdAt = ts,
                updatedAt = ts
            )
        }
        val supplierPayments = SampleData.supplierPayments.mapIndexed { idx, it ->
            val ts = timestampForDaysAgo(it.daysAgo, hourOfDay = 14, minute = (idx * 20) % 60)
            SupplierPayment(
                id = it.id,
                supplierId = it.supplierId,
                supplierName = it.supplierName,
                relatedPartName = it.relatedPartName,
                relatedOrderId = "",
                amountLek = it.amountLek,
                note = it.note,
                receiptBase64 = "",
                dateBucket = dateBucketForDaysAgo(it.daysAgo),
                createdAt = ts,
                updatedAt = ts
            )
        }
        val clientPayments = SampleData.clientPayments.mapIndexed { idx, it ->
            val ts = timestampForDaysAgo(it.daysAgo, hourOfDay = 13, minute = (idx * 15) % 60)
            ClientPayment(
                id = it.id,
                clientId = it.clientId,
                clientName = it.clientName,
                amountLek = it.amountLek,
                note = it.note,
                dateBucket = dateBucketForDaysAgo(it.daysAgo),
                createdAt = ts,
                updatedAt = ts
            )
        }
        return WorkshopSnapshot(settings, services, parts, suppliers, clients, orders, supplierPayments, clientPayments)
    }

    private fun JSONObject.putTimestamp(key: String, ts: Timestamp?) {
        val ms = ts?.toDate()?.time ?: 0L
        if (ms > 0L) put(key, ms)
    }

    private fun JSONObject.optTimestamp(key: String, fallbackBucket: String = ""): Timestamp? {
        val ms = optLong(key, 0L)
        if (ms > 0L) return Timestamp(Date(ms))
        return timestampFromDateBucket(fallbackBucket)
    }

    private fun persist(snapshot: WorkshopSnapshot) {
        val root = JSONObject().apply {
            put("settings", JSONObject().apply {
                put("workshopName", snapshot.settings.workshopName)
                put("dailyGoalLek", snapshot.settings.dailyGoalLek)
                put("usingSampleData", snapshot.settings.usingSampleData)
                putTimestamp("createdAtMs", snapshot.settings.createdAt)
                putTimestamp("updatedAtMs", snapshot.settings.updatedAt)
            })
            put("services", JSONArray().apply {
                snapshot.services.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("plate", s.plate)
                        put("ownerName", s.ownerName)
                        put("vehicleModel", s.vehicleModel)
                        put("vin", s.vin)
                        put("category", s.category)
                        put("servicesText", s.servicesText)
                        put("amountLek", s.amountLek)
                        put("paid", s.paid)
                        put("clientId", s.clientId)
                        put("dateBucket", s.dateBucket)
                        put("mileageKm", s.mileageKm)
                        put("nextServiceKm", s.nextServiceKm)
                        put("nextServiceDate", s.nextServiceDate)
                        put("consumedPartsSummary", s.consumedPartsSummary)
                        put("clientCode", s.clientCode)
                        putTimestamp("createdAtMs", s.createdAt)
                        putTimestamp("updatedAtMs", s.updatedAt)
                    })
                }
            })
            put("inventory", JSONArray().apply {
                snapshot.inventory.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("description", p.description)
                        put("oemCode", p.oemCode)
                        put("category", p.category)
                        put("unitLabel", p.unitLabel)
                        put("quantity", p.quantity)
                        put("minQuantity", p.minQuantity)
                        put("unitPriceLek", p.unitPriceLek)
                        putTimestamp("createdAtMs", p.createdAt)
                        putTimestamp("updatedAtMs", p.updatedAt)
                    })
                }
            })
            put("suppliers", JSONArray().apply {
                snapshot.suppliers.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("phone", s.phone)
                        put("city", s.city)
                        put("debtLek", s.debtLek)
                        putTimestamp("createdAtMs", s.createdAt)
                        putTimestamp("updatedAtMs", s.updatedAt)
                    })
                }
            })
            put("clients", JSONArray().apply {
                snapshot.clients.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("vehicleInfo", c.vehicleInfo)
                        put("debtLek", c.debtLek)
                        putTimestamp("createdAtMs", c.createdAt)
                        putTimestamp("updatedAtMs", c.updatedAt)
                    })
                }
            })
            put("purchaseOrders", JSONArray().apply {
                snapshot.purchaseOrders.forEach { o ->
                    put(JSONObject().apply {
                        put("id", o.id)
                        put("poCode", o.poCode)
                        put("partId", o.partId)
                        put("partName", o.partName)
                        put("quantity", o.quantity)
                        put("unitLabel", o.unitLabel)
                        put("supplierId", o.supplierId)
                        put("supplierName", o.supplierName)
                        put("totalCostLek", o.totalCostLek)
                        put("status", o.status)
                        if (o.items.isNotEmpty()) {
                            put("items", JSONArray().apply {
                                o.items.forEach { item ->
                                    put(JSONObject().apply {
                                        put("partId", item.partId)
                                        put("partName", item.partName)
                                        put("quantity", item.quantity)
                                        put("unitLabel", item.unitLabel)
                                        put("unitCostLek", item.unitCostLek)
                                    })
                                }
                            })
                        }
                        put("vin", o.vin)
                        put("vinPhotoBase64", o.vinPhotoBase64)
                        put("serviceId", o.serviceId)
                        put("clientCode", o.clientCode)
                        put("clientName", o.clientName)
                        put("vehiclePlate", o.vehiclePlate)
                        putTimestamp("createdAtMs", o.createdAt)
                        putTimestamp("updatedAtMs", o.updatedAt)
                    })
                }
            })
            put("supplierPayments", JSONArray().apply {
                snapshot.supplierPayments.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("supplierId", p.supplierId)
                        put("supplierName", p.supplierName)
                        put("relatedPartName", p.relatedPartName)
                        put("relatedOrderId", p.relatedOrderId)
                        put("amountLek", p.amountLek)
                        put("note", p.note)
                        put("receiptBase64", p.receiptBase64)
                        put("dateBucket", p.dateBucket)
                        putTimestamp("createdAtMs", p.createdAt)
                        putTimestamp("updatedAtMs", p.updatedAt)
                    })
                }
            })
            put("clientPayments", JSONArray().apply {
                snapshot.clientPayments.forEach { cp ->
                    put(JSONObject().apply {
                        put("id", cp.id)
                        put("clientId", cp.clientId)
                        put("clientName", cp.clientName)
                        put("amountLek", cp.amountLek)
                        put("note", cp.note)
                        put("dateBucket", cp.dateBucket)
                        putTimestamp("createdAtMs", cp.createdAt)
                        putTimestamp("updatedAtMs", cp.updatedAt)
                    })
                }
            })
        }
        prefs.edit().putString(KEY_SNAPSHOT, root.toString()).apply()
    }

    private fun decodeSnapshot(raw: String): WorkshopSnapshot {
        val root = JSONObject(raw)
        val sObj = root.getJSONObject("settings")
        val settings = WorkshopSettings(
            id = "workshop",
            workshopName = sObj.optString("workshopName", "Auto Servis Kopaci"),
            dailyGoalLek = sObj.optLong("dailyGoalLek", 80_000L),
            seeded = true,
            usingSampleData = sObj.optBoolean("usingSampleData", true),
            createdAt = sObj.optTimestamp("createdAtMs"),
            updatedAt = sObj.optTimestamp("updatedAtMs") ?: sObj.optTimestamp("createdAtMs")
        )
        val services = buildList {
            val arr = root.getJSONArray("services")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val bucket = o.optString("dateBucket", dateBucketForDaysAgo(0))
                val created = o.optTimestamp("createdAtMs", bucket)
                val updated = o.optTimestamp("updatedAtMs", bucket) ?: created
                add(
                    ServiceRecord(
                        id = o.getString("id"),
                        plate = o.getString("plate"),
                        ownerName = o.getString("ownerName"),
                        vehicleModel = o.getString("vehicleModel"),
                        vin = o.optString("vin", ""),
                        category = o.optString("category", ServiceCategory.TJERA.name),
                        servicesText = o.getString("servicesText"),
                        amountLek = o.optLong("amountLek", 0L),
                        paid = o.optBoolean("paid", true),
                        clientId = o.optString("clientId", ""),
                        dateBucket = bucket,
                        mileageKm = o.optLong("mileageKm", 0L),
                        nextServiceKm = o.optLong("nextServiceKm", 0L),
                        nextServiceDate = o.optString("nextServiceDate", ""),
                        consumedPartsSummary = o.optString("consumedPartsSummary", ""),
                        clientCode = o.optString("clientCode", ""),
                        createdAt = created,
                        updatedAt = updated
                    )
                )
            }
        }.sortedServices()

        val inventory = buildList {
            val arr = root.getJSONArray("inventory")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val created = o.optTimestamp("createdAtMs")
                val updated = o.optTimestamp("updatedAtMs") ?: created
                add(
                    InventoryPart(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        description = o.optString("description", ""),
                        oemCode = o.getString("oemCode"),
                        category = o.optString("category", PartCategory.TJERA.name),
                        unitLabel = o.optString("unitLabel", "copë"),
                        quantity = o.optLong("quantity", 0L),
                        minQuantity = o.optLong("minQuantity", 0L),
                        unitPriceLek = o.optLong("unitPriceLek", 0L),
                        createdAt = created,
                        updatedAt = updated
                    )
                )
            }
        }.sortedInventory()

        val suppliers = buildList {
            val arr = root.getJSONArray("suppliers")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val created = o.optTimestamp("createdAtMs")
                val updated = o.optTimestamp("updatedAtMs") ?: created
                add(
                    Supplier(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        phone = o.optString("phone", ""),
                        city = o.optString("city", ""),
                        debtLek = o.optLong("debtLek", 0L),
                        createdAt = created,
                        updatedAt = updated
                    )
                )
            }
        }.sortedByDescending { it.debtLek }

        val clients = buildList {
            val arr = root.getJSONArray("clients")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val created = o.optTimestamp("createdAtMs")
                val updated = o.optTimestamp("updatedAtMs") ?: created
                add(
                    Client(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        vehicleInfo = o.optString("vehicleInfo", ""),
                        debtLek = o.optLong("debtLek", 0L),
                        createdAt = created,
                        updatedAt = updated
                    )
                )
            }
        }.sortedWith(compareByDescending<Client> { it.debtLek }.thenBy { it.name.lowercase() })

        val orders = buildList {
            val arr = root.getJSONArray("purchaseOrders")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val created = o.optTimestamp("createdAtMs")
                val updated = o.optTimestamp("updatedAtMs") ?: created
                val itemsArr = o.optJSONArray("items")
                val parsedItems = buildList {
                    if (itemsArr != null) {
                        for (j in 0 until itemsArr.length()) {
                            val io = itemsArr.getJSONObject(j)
                            add(
                                PurchaseOrderItem(
                                    partId = io.optString("partId", ""),
                                    partName = io.optString("partName", ""),
                                    quantity = io.optLong("quantity", 1L),
                                    unitLabel = io.optString("unitLabel", "copë"),
                                    unitCostLek = io.optLong("unitCostLek", 0L)
                                )
                            )
                        }
                    }
                }
                add(
                    PurchaseOrder(
                        id = o.getString("id"),
                        poCode = o.getString("poCode"),
                        partId = o.getString("partId"),
                        partName = o.getString("partName"),
                        quantity = o.optLong("quantity", 1L),
                        unitLabel = o.optString("unitLabel", "copë"),
                        supplierId = o.getString("supplierId"),
                        supplierName = o.getString("supplierName"),
                        totalCostLek = o.optLong("totalCostLek", 0L),
                        status = o.optString("status", OrderStatus.PENDING.name),
                        items = parsedItems,
                        vin = o.optString("vin", ""),
                        vinPhotoBase64 = o.optString("vinPhotoBase64", ""),
                        serviceId = o.optString("serviceId", ""),
                        clientCode = o.optString("clientCode", ""),
                        clientName = o.optString("clientName", ""),
                        vehiclePlate = o.optString("vehiclePlate", ""),
                        createdAt = created,
                        updatedAt = updated
                    )
                )
            }
        }
        val supplierPayments = buildList {
            val arr = root.optJSONArray("supplierPayments") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val bucket = o.optString("dateBucket", dateBucketForDaysAgo(0))
                val created = o.optTimestamp("createdAtMs", bucket)
                val updated = o.optTimestamp("updatedAtMs", bucket) ?: created
                add(
                    SupplierPayment(
                        id = o.getString("id"),
                        supplierId = o.getString("supplierId"),
                        supplierName = o.getString("supplierName"),
                        relatedPartName = o.optString("relatedPartName", ""),
                        relatedOrderId = o.optString("relatedOrderId", ""),
                        amountLek = o.optLong("amountLek", 0L),
                        note = o.optString("note", ""),
                        receiptBase64 = o.optString("receiptBase64", ""),
                        dateBucket = bucket,
                        createdAt = created,
                        updatedAt = updated
                    )
                )
            }
        }
        val clientPayments = buildList {
            val arr = root.optJSONArray("clientPayments") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val bucket = o.optString("dateBucket", dateBucketForDaysAgo(0))
                val created = o.optTimestamp("createdAtMs", bucket)
                val updated = o.optTimestamp("updatedAtMs", bucket) ?: created
                add(
                    ClientPayment(
                        id = o.getString("id"),
                        clientId = o.getString("clientId"),
                        clientName = o.getString("clientName"),
                        amountLek = o.optLong("amountLek", 0L),
                        note = o.optString("note", ""),
                        dateBucket = bucket,
                        createdAt = created,
                        updatedAt = updated
                    )
                )
            }
        }
        return WorkshopSnapshot(settings, services, inventory, suppliers, clients, orders, supplierPayments, clientPayments)
    }

    private companion object {
        const val PREFS_NAME = "auto_servis_kopaci_guest"
        const val KEY_SNAPSHOT = "workshop_snapshot_v1"
    }
}
