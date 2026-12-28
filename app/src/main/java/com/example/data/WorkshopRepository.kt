package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class WorkshopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : WorkshopDataSource {
    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Përdoruesi duhet të jetë i kyçur me Google.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Llogaria ndryshoi; veprimi u anulua.")
        }
        return uid
    }

    private fun userDoc(uid: String): DocumentReference = db.collection("users").document(uid)
    private fun settingsDoc(uid: String): DocumentReference =
        userDoc(uid).collection("settings").document("workshop")
    private fun servicesCol(uid: String): CollectionReference =
        userDoc(uid).collection("services")
    private fun inventoryCol(uid: String): CollectionReference =
        userDoc(uid).collection("inventory")
    private fun suppliersCol(uid: String): CollectionReference =
        userDoc(uid).collection("suppliers")
    private fun clientsCol(uid: String): CollectionReference =
        userDoc(uid).collection("clients")
    private fun ordersCol(uid: String): CollectionReference =
        userDoc(uid).collection("purchaseOrders")
    private fun supplierPaymentsCol(uid: String): CollectionReference =
        userDoc(uid).collection("supplierPayments")
    private fun clientPaymentsCol(uid: String): CollectionReference =
        userDoc(uid).collection("clientPayments")

    override fun observeWorkshop(userId: String): Flow<WorkshopSnapshot> = flow {
        val uid = requireUserId(userId)
        val settingsFlow = settingsDoc(uid).snapshots()
            .map { snap ->
                snap.toObject(WorkshopSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: WorkshopSettings()
            }
            .catch { error ->
                logIfActiveFirestoreError(uid, error, OperationType.GET, "users/$uid/settings/workshop")
                throw error
            }

        val servicesFlow = servicesCol(uid).snapshots()
            .map { snap ->
                snap.toObjects(ServiceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<ServiceRecord> { it.dateBucket }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
            }
            .catch { error ->
                logIfActiveFirestoreError(uid, error, OperationType.LIST, "users/$uid/services")
                throw error
            }

        val inventoryFlow = inventoryCol(uid).snapshots()
            .map { snap ->
                snap.toObjects(InventoryPart::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<InventoryPart> { it.belowMinimum }
                            .thenBy { it.name.lowercase() }
                    )
            }
            .catch { error ->
                logIfActiveFirestoreError(uid, error, OperationType.LIST, "users/$uid/inventory")
                throw error
            }

        val suppliersFlow = suppliersCol(uid).snapshots()
            .map { snap ->
                snap.toObjects(Supplier::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.debtLek }
            }
            .catch { error ->
                logIfActiveFirestoreError(uid, error, OperationType.LIST, "users/$uid/suppliers")
                throw error
            }

        val clientsFlow = clientsCol(uid).snapshots()
            .map { snap ->
                snap.toObjects(Client::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<Client> { it.debtLek }
                            .thenBy { it.name.lowercase() }
                    )
            }
            .catch { error ->
                logIfActiveFirestoreError(uid, error, OperationType.LIST, "users/$uid/clients")
                throw error
            }

        val ordersFlow = ordersCol(uid).snapshots()
            .map { snap ->
                snap.toObjects(PurchaseOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfActiveFirestoreError(uid, error, OperationType.LIST, "users/$uid/purchaseOrders")
                throw error
            }

        val supplierPaymentsFlow = supplierPaymentsCol(uid).snapshots()
            .map { snap ->
                snap.toObjects(SupplierPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<SupplierPayment> { it.dateBucket }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
            }
            .catch { error ->
                logIfActiveFirestoreError(uid, error, OperationType.LIST, "users/$uid/supplierPayments")
                throw error
            }

        val clientPaymentsFlow = clientPaymentsCol(uid).snapshots()
            .map { snap ->
                snap.toObjects(ClientPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<ClientPayment> { it.dateBucket }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
            }
            .catch { error ->
                logIfActiveFirestoreError(uid, error, OperationType.LIST, "users/$uid/clientPayments")
                throw error
            }

        val combined = combine(
            combine(settingsFlow, servicesFlow, inventoryFlow) { settings, services, inventory ->
                Triple(settings, services, inventory)
            },
            combine(suppliersFlow, clientsFlow, ordersFlow) { suppliers, clients, orders ->
                Triple(suppliers, clients, orders)
            },
            combine(supplierPaymentsFlow, clientPaymentsFlow) { sp, cp ->
                Pair(sp, cp)
            }
        ) { left, right, paymentsPair ->
            WorkshopSnapshot(
                settings = left.first,
                services = left.second,
                inventory = left.third,
                suppliers = right.first,
                clients = right.second,
                purchaseOrders = right.third,
                supplierPayments = paymentsPair.first,
                clientPayments = paymentsPair.second
            )
        }
        emitAll(combined)
    }

    private fun logIfActiveFirestoreError(
        uid: String,
        error: Throwable,
        op: OperationType,
        path: String
    ) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) return
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(fsError ?: error, op, path)
        }
    }

    override suspend fun ensureSeeded(userId: String): Result<Unit> {
        val path = "users/$userId/settings/workshop"
        return try {
            val uid = requireUserId(userId)
            val snap = settingsDoc(uid).get().await()
            if (snap.exists()) return Result.success(Unit)
            writeSampleBatch(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun resetSampleData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val collections = listOf(
                servicesCol(uid),
                inventoryCol(uid),
                suppliersCol(uid),
                clientsCol(uid),
                ordersCol(uid),
                supplierPaymentsCol(uid),
                clientPaymentsCol(uid)
            )
            val deleteBatch = db.batch()
            var ops = 0
            for (col in collections) {
                val docs = col.get().await().documents
                for (doc in docs) {
                    if (ops < 450) {
                        deleteBatch.delete(doc.reference)
                        ops++
                    }
                }
            }
            val settingsRef = settingsDoc(uid)
            if (settingsRef.get().await().exists()) {
                deleteBatch.delete(settingsRef)
                ops++
            }
            if (ops > 0) deleteBatch.commit().await()
            writeSampleBatch(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun writeSampleBatch(uid: String) {
        val batch = db.batch()
        val now = FieldValue.serverTimestamp()

        batch.set(
            settingsDoc(uid),
            mapOf(
                "workshopName" to "Auto Servis Kopaci",
                "dailyGoalLek" to 80_000L,
                "seeded" to true,
                "usingSampleData" to true,
                "createdAt" to now,
                "updatedAt" to now
            )
        )

        for (p in SampleData.parts) {
            batch.set(
                inventoryCol(uid).document(p.id),
                mapOf(
                    "name" to p.name,
                    "description" to p.description,
                    "oemCode" to p.oemCode,
                    "category" to p.category.name,
                    "unitLabel" to p.unitLabel,
                    "quantity" to p.quantity,
                    "minQuantity" to p.minQuantity,
                    "unitPriceLek" to p.unitPriceLek,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )
        }

        for (s in SampleData.suppliers) {
            batch.set(
                suppliersCol(uid).document(s.id),
                mapOf(
                    "name" to s.name,
                    "phone" to s.phone,
                    "city" to s.city,
                    "debtLek" to s.debtLek,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )
        }

        for (c in SampleData.clients) {
            batch.set(
                clientsCol(uid).document(c.id),
                mapOf(
                    "name" to c.name,
                    "vehicleInfo" to c.vehicleInfo,
                    "debtLek" to c.debtLek,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )
        }

        SampleData.services.forEachIndexed { idx, svc ->
            val ts = if (svc.daysAgo > 0) timestampForDaysAgo(svc.daysAgo, (9 + idx * 2).coerceAtMost(18), (idx * 15) % 60) else now
            batch.set(
                servicesCol(uid).document(svc.id),
                mapOf(
                    "plate" to svc.plate,
                    "ownerName" to svc.ownerName,
                    "vehicleModel" to svc.vehicleModel,
                    "vin" to svc.vin,
                    "category" to svc.category.name,
                    "servicesText" to svc.servicesText,
                    "amountLek" to svc.amountLek,
                    "paid" to svc.paid,
                    "clientId" to svc.clientId,
                    "dateBucket" to dateBucketForDaysAgo(svc.daysAgo),
                    "mileageKm" to svc.mileageKm,
                    "nextServiceKm" to svc.nextServiceKm,
                    "nextServiceDate" to svc.nextServiceDate,
                    "consumedPartsSummary" to svc.consumedPartsSummary,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )
        }

        SampleData.purchaseOrders.forEachIndexed { idx, po ->
            val ts = timestampForDaysAgo(idx + 1, 11, 20)
            batch.set(
                ordersCol(uid).document(po.id),
                mapOf(
                    "poCode" to po.poCode,
                    "partId" to po.partId,
                    "partName" to po.partName,
                    "quantity" to po.quantity,
                    "unitLabel" to po.unitLabel,
                    "supplierId" to po.supplierId,
                    "supplierName" to po.supplierName,
                    "totalCostLek" to po.totalCostLek,
                    "status" to OrderStatus.PENDING.name,
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )
        }

        SampleData.supplierPayments.forEachIndexed { idx, pay ->
            val ts = if (pay.daysAgo > 0) timestampForDaysAgo(pay.daysAgo, 14, (idx * 20) % 60) else now
            batch.set(
                supplierPaymentsCol(uid).document(pay.id),
                mapOf(
                    "supplierId" to pay.supplierId,
                    "supplierName" to pay.supplierName,
                    "relatedPartName" to pay.relatedPartName,
                    "relatedOrderId" to "",
                    "amountLek" to pay.amountLek,
                    "note" to pay.note,
                    "receiptBase64" to "",
                    "dateBucket" to dateBucketForDaysAgo(pay.daysAgo),
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )
        }

        SampleData.clientPayments.forEachIndexed { idx, cp ->
            val ts = if (cp.daysAgo > 0) timestampForDaysAgo(cp.daysAgo, 13, (idx * 15) % 60) else now
            batch.set(
                clientPaymentsCol(uid).document(cp.id),
                mapOf(
                    "clientId" to cp.clientId,
                    "clientName" to cp.clientName,
                    "amountLek" to cp.amountLek,
                    "note" to cp.note,
                    "dateBucket" to dateBucketForDaysAgo(cp.daysAgo),
                    "createdAt" to ts,
                    "updatedAt" to ts
                )
            )
        }

        batch.commit().await()
    }

    override suspend fun updateWorkshopSettings(
        userId: String,
        workshopName: String,
        dailyGoalLek: Long,
        usingSampleData: Boolean
    ): Result<Unit> {
        val path = "users/$userId/settings/workshop"
        return try {
            val uid = requireUserId(userId)
            val cleanName = workshopName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Emri i servisit nuk mund të jetë bosh." }
            require(dailyGoalLek in 1L..100_000_000L) { "Synimi ditor duhet të jetë pozitiv." }
            val ref = settingsDoc(uid)
            if (ref.get().await().exists()) {
                ref.update(
                    mapOf(
                        "workshopName" to cleanName,
                        "dailyGoalLek" to dailyGoalLek,
                        "usingSampleData" to usingSampleData,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "workshopName" to cleanName,
                        "dailyGoalLek" to dailyGoalLek,
                        "seeded" to true,
                        "usingSampleData" to usingSampleData,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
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
    ): Result<Unit> {
        val path = "users/$userId/services"
        return try {
            val uid = requireUserId(userId)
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
            require(mileageKm in 0L..5_000_000L) { "Kilometrazhi nuk është i vlefshëm." }
            require(nextServiceKm in 0L..5_000_000L) { "Kilometrazhi i radhës nuk është i vlefshëm." }

            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            val matchedClient = existingClients.firstOrNull {
                it.name.equals(cleanOwner, ignoreCase = true)
            }
            val clientRef = if (matchedClient != null) {
                clientsCol(uid).document(matchedClient.id)
            } else {
                clientsCol(uid).document()
            }

            if (matchedClient != null) {
                if (!paid && amountLek > 0L) {
                    val newDebt = (matchedClient.debtLek + amountLek).coerceAtMost(100_000_000L)
                    batch.update(
                        clientRef,
                        mapOf(
                            "debtLek" to newDebt,
                            "updatedAt" to now
                        )
                    )
                }
            } else {
                batch.set(
                    clientRef,
                    mapOf(
                        "name" to cleanOwner.take(100),
                        "vehicleInfo" to "$cleanModel · $cleanPlate".take(120),
                        "debtLek" to if (paid) 0L else amountLek.coerceAtMost(100_000_000L),
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                )
            }

            val clientCode = generateClientCode()
            val svcRef = servicesCol(uid).document()
            batch.set(
                svcRef,
                mapOf(
                    "plate" to cleanPlate,
                    "ownerName" to cleanOwner,
                    "vehicleModel" to cleanModel,
                    "vin" to cleanVin,
                    "category" to category.name,
                    "servicesText" to cleanDesc,
                    "amountLek" to amountLek,
                    "paid" to paid,
                    "clientId" to clientRef.id,
                    "dateBucket" to dateBucketForDaysAgo(0),
                    "mileageKm" to mileageKm,
                    "nextServiceKm" to nextServiceKm,
                    "nextServiceDate" to cleanNextDate,
                    "consumedPartsSummary" to partsSummary,
                    "clientCode" to clientCode,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )

            // Deduct ONLY available in-stock quantities from inventory
            val stockDeductions = safeParts
                .filter { it.part != null && it.part.id.isNotBlank() && it.deductFromStockQty > 0L }
                .groupBy { it.part!!.id }
            stockDeductions.forEach { (partId, list) ->
                val basePart = list.first().part!!
                val totalDeduct = list.sumOf { it.deductFromStockQty }
                val newQty = (basePart.quantity - totalDeduct).coerceAtLeast(0L)
                batch.update(
                    inventoryCol(uid).document(partId),
                    mapOf("quantity" to newQty, "updatedAt" to now)
                )
            }

            // Consolidate ONLY out-of-stock / shortage quantities into one linked PurchaseOrder
            val nowMs = System.currentTimeMillis()
            val shortageItems = safeParts.filter { it.orderShortageQty > 0L }.mapIndexed { idx, sel ->
                val resolvedId = sel.resolvedPartId.ifBlank { "custom_${nowMs}_$idx" }
                val unitLabel = sel.unitLabel.trim().take(20).ifEmpty { "copë" }
                val unitCost = sel.unitPriceLek.coerceIn(0L, 50_000_000L)
                mapOf(
                    "partId" to resolvedId,
                    "partName" to sel.partName.trim().take(100),
                    "quantity" to sel.orderShortageQty.coerceIn(1L, 100_000L),
                    "unitLabel" to unitLabel,
                    "unitCostLek" to unitCost
                ) to (sel.orderShortageQty * unitCost)
            }
            if (orderSupplier != null && orderSupplier.id.isNotBlank() && shortageItems.isNotEmpty()) {
                val itemMaps = shortageItems.map { it.first }
                val firstItem = itemMaps.first()
                val summaryPartName = if (itemMaps.size == 1) {
                    firstItem["partName"] as String
                } else {
                    itemMaps.joinToString(", ") { it["partName"] as String }.take(100)
                }
                val totalQty = itemMaps.sumOf { (it["quantity"] as Long) }.coerceIn(1L, 100_000L)
                val totalCost = shortageItems.sumOf { it.second }.coerceIn(0L, 100_000_000L)
                batch.set(
                    ordersCol(uid).document(),
                    mapOf(
                        "poCode" to generatePoCode().take(30),
                        "partId" to (firstItem["partId"] as String),
                        "partName" to summaryPartName,
                        "quantity" to totalQty,
                        "unitLabel" to (firstItem["unitLabel"] as String),
                        "supplierId" to orderSupplier.id,
                        "supplierName" to orderSupplier.name.trim().take(100),
                        "totalCostLek" to totalCost,
                        "status" to OrderStatus.PENDING.name,
                        "items" to itemMaps,
                        "vin" to cleanVin,
                        "serviceId" to svcRef.id,
                        "clientCode" to clientCode,
                        "clientName" to cleanOwner.take(100),
                        "vehiclePlate" to cleanPlate,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                )
            }

            if (paid && amountLek > 0L) {
                batch.set(
                    clientPaymentsCol(uid).document(),
                    mapOf(
                        "clientId" to clientRef.id,
                        "clientName" to cleanOwner.take(100),
                        "amountLek" to amountLek,
                        "note" to "$cleanPlate · $cleanDesc".take(200),
                        "dateBucket" to dateBucketForDaysAgo(0),
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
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
    ): Result<Unit> {
        val path = "users/$userId/services/${service.id}"
        return try {
            val uid = requireUserId(userId)
            require(service.id.isNotBlank())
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
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            batch.update(
                servicesCol(uid).document(service.id),
                mapOf(
                    "plate" to cleanPlate,
                    "ownerName" to cleanOwner,
                    "vehicleModel" to cleanModel,
                    "vin" to cleanVin,
                    "category" to category.name,
                    "servicesText" to cleanDesc,
                    "amountLek" to amountLek,
                    "paid" to paid,
                    "mileageKm" to mileageKm.coerceIn(0L, 5_000_000L),
                    "nextServiceKm" to nextServiceKm.coerceIn(0L, 5_000_000L),
                    "nextServiceDate" to cleanNextDate,
                    "consumedPartsSummary" to mergedSummary,
                    "clientCode" to clientCode,
                    "updatedAt" to now
                )
            )
            val stockDeductions = safeParts
                .filter { it.part != null && it.part.id.isNotBlank() && it.deductFromStockQty > 0L }
                .groupBy { it.part!!.id }
            stockDeductions.forEach { (partId, list) ->
                val basePart = list.first().part!!
                val totalDeduct = list.sumOf { it.deductFromStockQty }
                val newQty = (basePart.quantity - totalDeduct).coerceAtLeast(0L)
                batch.update(inventoryCol(uid).document(partId), mapOf("quantity" to newQty, "updatedAt" to now))
            }

            val nowMs = System.currentTimeMillis()
            val shortageItems = safeParts.filter { it.orderShortageQty > 0L }.mapIndexed { idx, sel ->
                val resolvedId = sel.resolvedPartId.ifBlank { "custom_${nowMs}_$idx" }
                val unitLabel = sel.unitLabel.trim().take(20).ifEmpty { "copë" }
                val unitCost = sel.unitPriceLek.coerceIn(0L, 50_000_000L)
                mapOf(
                    "partId" to resolvedId,
                    "partName" to sel.partName.trim().take(100),
                    "quantity" to sel.orderShortageQty.coerceIn(1L, 100_000L),
                    "unitLabel" to unitLabel,
                    "unitCostLek" to unitCost
                ) to (sel.orderShortageQty * unitCost)
            }
            if (orderSupplier != null && orderSupplier.id.isNotBlank() && shortageItems.isNotEmpty()) {
                val itemMaps = shortageItems.map { it.first }
                val firstItem = itemMaps.first()
                val summaryPartName = if (itemMaps.size == 1) {
                    firstItem["partName"] as String
                } else {
                    itemMaps.joinToString(", ") { it["partName"] as String }.take(100)
                }
                val totalQty = itemMaps.sumOf { (it["quantity"] as Long) }.coerceIn(1L, 100_000L)
                val totalCost = shortageItems.sumOf { it.second }.coerceIn(0L, 100_000_000L)
                batch.set(
                    ordersCol(uid).document(),
                    mapOf(
                        "poCode" to generatePoCode().take(30),
                        "partId" to (firstItem["partId"] as String),
                        "partName" to summaryPartName,
                        "quantity" to totalQty,
                        "unitLabel" to (firstItem["unitLabel"] as String),
                        "supplierId" to orderSupplier.id,
                        "supplierName" to orderSupplier.name.trim().take(100),
                        "totalCostLek" to totalCost,
                        "status" to OrderStatus.PENDING.name,
                        "items" to itemMaps,
                        "vin" to cleanVin,
                        "serviceId" to service.id,
                        "clientCode" to clientCode,
                        "clientName" to cleanOwner.take(100),
                        "vehiclePlate" to cleanPlate,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markServicePaid(
        userId: String,
        service: ServiceRecord,
        client: Client?
    ): Result<Unit> {
        val path = "users/$userId/services/${service.id}"
        return try {
            val uid = requireUserId(userId)
            require(service.id.isNotBlank())
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            batch.update(
                servicesCol(uid).document(service.id),
                mapOf("paid" to true, "updatedAt" to now)
            )
            if (client != null && client.id.isNotBlank() && client.debtLek > 0L) {
                val nextDebt = (client.debtLek - service.amountLek).coerceAtLeast(0L)
                batch.update(
                    clientsCol(uid).document(client.id),
                    mapOf("debtLek" to nextDebt, "updatedAt" to now)
                )
            }
            val payClientId = client?.id?.takeIf { it.isNotBlank() } ?: service.clientId
            if (payClientId.isNotBlank() && service.amountLek > 0L) {
                batch.set(
                    clientPaymentsCol(uid).document(),
                    mapOf(
                        "clientId" to payClientId,
                        "clientName" to service.ownerName.take(100),
                        "amountLek" to service.amountLek,
                        "note" to "Shlyerje: ${service.plate} · ${service.servicesText}".take(200),
                        "dateBucket" to dateBucketForDaysAgo(0),
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteService(userId: String, serviceId: String): Result<Unit> {
        val path = "users/$userId/services/$serviceId"
        return try {
            val uid = requireUserId(userId)
            require(serviceId.isNotBlank())
            servicesCol(uid).document(serviceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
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
    ): Result<Unit> {
        val path = "users/$userId/inventory"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(100)
            val cleanDesc = description.trim().take(160)
            val cleanOem = oemCode.trim().uppercase().take(40)
            val cleanUnit = unitLabel.trim().lowercase().take(20).ifEmpty { "copë" }

            require(cleanName.isNotEmpty()) { "Emri i pjesës është i detyrueshëm." }
            require(cleanOem.isNotEmpty()) { "Kodi OEM është i detyrueshëm." }
            require(quantity in 0L..1_000_000L) { "Sasia nuk është e vlefshme." }
            require(minQuantity in 0L..1_000_000L) { "Minimumi nuk është i vlefshëm." }
            require(unitPriceLek in 0L..50_000_000L) { "Çmimi nuk është i vlefshëm." }

            val now = FieldValue.serverTimestamp()
            if (existingPartId.isNullOrBlank()) {
                inventoryCol(uid).document().set(
                    mapOf(
                        "name" to cleanName,
                        "description" to cleanDesc,
                        "oemCode" to cleanOem,
                        "category" to category.name,
                        "unitLabel" to cleanUnit,
                        "quantity" to quantity,
                        "minQuantity" to minQuantity,
                        "unitPriceLek" to unitPriceLek,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                ).await()
            } else {
                inventoryCol(uid).document(existingPartId).update(
                    mapOf(
                        "name" to cleanName,
                        "description" to cleanDesc,
                        "oemCode" to cleanOem,
                        "category" to category.name,
                        "unitLabel" to cleanUnit,
                        "quantity" to quantity,
                        "minQuantity" to minQuantity,
                        "unitPriceLek" to unitPriceLek,
                        "updatedAt" to now
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deletePart(userId: String, partId: String): Result<Unit> {
        val path = "users/$userId/inventory/$partId"
        return try {
            val uid = requireUserId(userId)
            require(partId.isNotBlank())
            inventoryCol(uid).document(partId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun createPurchaseOrder(
        userId: String,
        items: List<OrderItemDraft>,
        supplier: Supplier,
        existingInventory: List<InventoryPart>,
        vin: String,
        vinPhotoBase64: String
    ): Result<Unit> {
        val path = "users/$userId/purchaseOrders"
        return try {
            val uid = requireUserId(userId)
            require(supplier.id.isNotBlank()) { "Zgjidhni një furnitor." }
            val validDrafts = items.filter { it.partName.trim().isNotEmpty() && it.quantity >= 1L }
            require(validDrafts.isNotEmpty()) { "Shtoni të paktën një pjesë në porosi." }
            require(validDrafts.size <= 50) { "Një porosi mund të ketë maksimumi 50 pjesë." }
            val cleanVin = vin.trim().uppercase().take(30)
            require(vinPhotoBase64.length <= 450_000) { "Fotoja e VIN është shumë e madhe." }

            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            val createdPartIdsByName = mutableMapOf<String, String>()
            val resolvedItems = mutableListOf<Map<String, Any>>()
            var totalCost = 0L
            var totalQty = 0L

            validDrafts.forEachIndexed { idx, draft ->
                val cleanName = draft.partName.trim().take(100)
                val cleanUnit = draft.unitLabel.trim().lowercase().take(20).ifEmpty { "copë" }
                val cleanQty = draft.quantity.coerceIn(1L, 100_000L)
                val cleanUnitCost = draft.unitCostLek.coerceIn(0L, 50_000_000L)
                val nameKey = cleanName.lowercase()

                val existingPart = draft.partId.takeIf { it.isNotBlank() }?.let { pid ->
                    existingInventory.firstOrNull { it.id == pid }
                } ?: existingInventory.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }

                val resolvedPartId = existingPart?.id
                    ?: createdPartIdsByName[nameKey]
                    ?: run {
                        val newPartRef = inventoryCol(uid).document()
                        val oemSuffix = ((System.currentTimeMillis() + idx) % 90_000L + 10_000L).toString()
                        batch.set(
                            newPartRef,
                            mapOf(
                                "name" to cleanName,
                                "description" to "Ruajtur nga porosia",
                                "oemCode" to "POR-$oemSuffix",
                                "category" to PartCategory.TJERA.name,
                                "unitLabel" to cleanUnit,
                                "quantity" to 0L,
                                "minQuantity" to 1L,
                                "unitPriceLek" to cleanUnitCost,
                                "createdAt" to now,
                                "updatedAt" to now
                            )
                        )
                        createdPartIdsByName[nameKey] = newPartRef.id
                        newPartRef.id
                    }

                resolvedItems.add(
                    mapOf(
                        "partId" to resolvedPartId,
                        "partName" to cleanName,
                        "quantity" to cleanQty,
                        "unitLabel" to cleanUnit,
                        "unitCostLek" to cleanUnitCost
                    )
                )
                totalQty += cleanQty
                totalCost += cleanQty * cleanUnitCost
            }

            val firstItem = resolvedItems.first()
            val summaryName = if (resolvedItems.size == 1) {
                firstItem["partName"] as String
            } else {
                resolvedItems.joinToString(", ") { it["partName"] as String }.take(100)
            }
            val summaryUnit = if (resolvedItems.size == 1) {
                firstItem["unitLabel"] as String
            } else {
                "copë"
            }

            val orderData = mutableMapOf<String, Any>(
                "poCode" to generatePoCode(),
                "partId" to (firstItem["partId"] as String),
                "partName" to summaryName,
                "quantity" to totalQty.coerceIn(1L, 100_000L),
                "unitLabel" to summaryUnit,
                "supplierId" to supplier.id,
                "supplierName" to supplier.name.take(100),
                "totalCostLek" to totalCost.coerceIn(0L, 100_000_000L),
                "status" to OrderStatus.PENDING.name,
                "items" to resolvedItems,
                "vin" to cleanVin,
                "vinPhotoBase64" to vinPhotoBase64,
                "createdAt" to now,
                "updatedAt" to now
            )

            batch.set(ordersCol(uid).document(), orderData)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun receivePurchaseOrder(
        userId: String,
        order: PurchaseOrder,
        allParts: List<InventoryPart>,
        supplier: Supplier?
    ): Result<Unit> {
        val path = "users/$userId/purchaseOrders/${order.id}"
        return try {
            val uid = requireUserId(userId)
            require(order.id.isNotBlank())
            require(order.statusEnum == OrderStatus.PENDING) { "Porosia është pranuar tashmë." }
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            batch.update(
                ordersCol(uid).document(order.id),
                mapOf(
                    "status" to OrderStatus.RECEIVED.name,
                    "updatedAt" to now
                )
            )

            val qtyIncrementByPartId = mutableMapOf<String, Long>()
            for (item in order.resolvedItems) {
                val matched = item.partId.takeIf { it.isNotBlank() }?.let { pid ->
                    allParts.firstOrNull { it.id == pid }
                } ?: allParts.firstOrNull { it.name.equals(item.partName, ignoreCase = true) }

                if (matched != null && matched.id.isNotBlank()) {
                    qtyIncrementByPartId[matched.id] = (qtyIncrementByPartId[matched.id] ?: 0L) + item.quantity
                }
            }

            qtyIncrementByPartId.forEach { (partId, delta) ->
                val current = allParts.firstOrNull { it.id == partId }?.quantity ?: 0L
                val nextQty = (current + delta).coerceAtMost(1_000_000L)
                batch.update(
                    inventoryCol(uid).document(partId),
                    mapOf("quantity" to nextQty, "updatedAt" to now)
                )
            }

            if (supplier != null && supplier.id.isNotBlank() && order.totalCostLek > 0L) {
                val nextDebt = (supplier.debtLek + order.totalCostLek).coerceAtMost(100_000_000L)
                batch.update(
                    suppliersCol(uid).document(supplier.id),
                    mapOf("debtLek" to nextDebt, "updatedAt" to now)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updatePurchaseOrderVin(
        userId: String,
        orderId: String,
        vin: String,
        vinPhotoBase64: String
    ): Result<Unit> {
        val path = "users/$userId/purchaseOrders/$orderId"
        return try {
            val uid = requireUserId(userId)
            require(orderId.isNotBlank())
            val cleanVin = vin.trim().uppercase().take(30)
            require(vinPhotoBase64.length <= 450_000) { "Fotoja e VIN është shumë e madhe." }
            ordersCol(uid).document(orderId).update(
                mapOf(
                    "vin" to cleanVin,
                    "vinPhotoBase64" to vinPhotoBase64,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deletePurchaseOrder(userId: String, orderId: String): Result<Unit> {
        val path = "users/$userId/purchaseOrders/$orderId"
        return try {
            val uid = requireUserId(userId)
            require(orderId.isNotBlank())
            ordersCol(uid).document(orderId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordSupplierPayment(
        userId: String,
        supplier: Supplier,
        amountLek: Long,
        relatedPartName: String,
        relatedOrderId: String,
        note: String,
        receiptBase64: String
    ): Result<Unit> {
        val path = "users/$userId/supplierPayments"
        return try {
            val uid = requireUserId(userId)
            require(supplier.id.isNotBlank())
            require(amountLek in 1L..supplier.debtLek) { "Shuma duhet të jetë midis 1 dhe borxhit aktual." }
            require(receiptBase64.length <= 450_000) { "Fotoja e mandatit është shumë e madhe." }
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            batch.update(
                suppliersCol(uid).document(supplier.id),
                mapOf(
                    "debtLek" to (supplier.debtLek - amountLek).coerceAtLeast(0L),
                    "updatedAt" to now
                )
            )
            batch.set(
                supplierPaymentsCol(uid).document(),
                mapOf(
                    "supplierId" to supplier.id,
                    "supplierName" to supplier.name.take(100),
                    "relatedPartName" to relatedPartName.trim().take(100),
                    "relatedOrderId" to relatedOrderId.trim().take(128),
                    "amountLek" to amountLek,
                    "note" to note.trim().take(200),
                    "receiptBase64" to receiptBase64,
                    "dateBucket" to dateBucketForDaysAgo(0),
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateSupplierPaymentReceipt(
        userId: String,
        paymentId: String,
        note: String,
        receiptBase64: String,
        relatedPartName: String
    ): Result<Unit> {
        val path = "users/$userId/supplierPayments/$paymentId"
        return try {
            val uid = requireUserId(userId)
            require(paymentId.isNotBlank())
            require(receiptBase64.length <= 450_000) { "Fotoja e mandatit është shumë e madhe." }
            supplierPaymentsCol(uid).document(paymentId).update(
                mapOf(
                    "note" to note.trim().take(200),
                    "receiptBase64" to receiptBase64,
                    "relatedPartName" to relatedPartName.trim().take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteSupplierPayment(
        userId: String,
        paymentId: String
    ): Result<Unit> {
        val path = "users/$userId/supplierPayments/$paymentId"
        return try {
            val uid = requireUserId(userId)
            require(paymentId.isNotBlank())
            supplierPaymentsCol(uid).document(paymentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addSupplier(
        userId: String,
        name: String,
        phone: String,
        city: String,
        initialDebtLek: Long
    ): Result<Unit> {
        val path = "users/$userId/suppliers"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Emri i furnitorit është i detyrueshëm." }
            require(initialDebtLek in 0L..100_000_000L)
            val now = FieldValue.serverTimestamp()
            suppliersCol(uid).document().set(
                mapOf(
                    "name" to cleanName,
                    "phone" to phone.trim().take(40),
                    "city" to city.trim().take(60),
                    "debtLek" to initialDebtLek,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteSupplier(
        userId: String,
        supplierId: String
    ): Result<Unit> {
        val path = "users/$userId/suppliers/$supplierId"
        return try {
            val uid = requireUserId(userId)
            require(supplierId.isNotBlank())
            suppliersCol(uid).document(supplierId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordClientPayment(
        userId: String,
        client: Client,
        amountLek: Long,
        note: String
    ): Result<Unit> {
        val path = "users/$userId/clientPayments"
        return try {
            val uid = requireUserId(userId)
            require(client.id.isNotBlank())
            require(amountLek in 1L..client.debtLek) { "Shuma duhet të jetë midis 1 dhe borxhit aktual." }
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            batch.update(
                clientsCol(uid).document(client.id),
                mapOf(
                    "debtLek" to (client.debtLek - amountLek).coerceAtLeast(0L),
                    "updatedAt" to now
                )
            )
            batch.set(
                clientPaymentsCol(uid).document(),
                mapOf(
                    "clientId" to client.id,
                    "clientName" to client.name.take(100),
                    "amountLek" to amountLek,
                    "note" to note.trim().take(200),
                    "dateBucket" to dateBucketForDaysAgo(0),
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteClientPayment(
        userId: String,
        paymentId: String
    ): Result<Unit> {
        val path = "users/$userId/clientPayments/$paymentId"
        return try {
            val uid = requireUserId(userId)
            require(paymentId.isNotBlank())
            clientPaymentsCol(uid).document(paymentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addClient(
        userId: String,
        name: String,
        vehicleInfo: String,
        initialDebtLek: Long
    ): Result<Unit> {
        val path = "users/$userId/clients"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Emri i klientit është i detyrueshëm." }
            require(initialDebtLek in 0L..100_000_000L)
            val now = FieldValue.serverTimestamp()
            clientsCol(uid).document().set(
                mapOf(
                    "name" to cleanName,
                    "vehicleInfo" to vehicleInfo.trim().take(120),
                    "debtLek" to initialDebtLek,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteClient(
        userId: String,
        clientId: String
    ): Result<Unit> {
        val path = "users/$userId/clients/$clientId"
        return try {
            val uid = requireUserId(userId)
            require(clientId.isNotBlank())
            clientsCol(uid).document(clientId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
