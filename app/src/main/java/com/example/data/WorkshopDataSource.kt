package com.example.data

import kotlinx.coroutines.flow.Flow

interface WorkshopDataSource {
    fun observeWorkshop(userId: String): Flow<WorkshopSnapshot>
    suspend fun ensureSeeded(userId: String): Result<Unit>
    suspend fun resetSampleData(userId: String): Result<Unit>

    suspend fun updateWorkshopSettings(
        userId: String,
        workshopName: String,
        dailyGoalLek: Long,
        usingSampleData: Boolean
    ): Result<Unit>

    suspend fun registerService(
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
        mileageKm: Long = 0L,
        nextServiceKm: Long = 0L,
        nextServiceDate: String = "",
        consumedParts: List<ConsumedPartSelection> = emptyList(),
        orderSupplier: Supplier? = null
    ): Result<Unit>

    suspend fun updateService(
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
        additionalConsumedParts: List<ConsumedPartSelection> = emptyList(),
        orderSupplier: Supplier? = null
    ): Result<Unit>

    suspend fun markServicePaid(
        userId: String,
        service: ServiceRecord,
        client: Client?
    ): Result<Unit>

    suspend fun deleteService(userId: String, serviceId: String): Result<Unit>

    suspend fun upsertPart(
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
    ): Result<Unit>

    suspend fun deletePart(userId: String, partId: String): Result<Unit>

    suspend fun createPurchaseOrder(
        userId: String,
        items: List<OrderItemDraft>,
        supplier: Supplier,
        existingInventory: List<InventoryPart>,
        vin: String = "",
        vinPhotoBase64: String = ""
    ): Result<Unit>

    suspend fun receivePurchaseOrder(
        userId: String,
        order: PurchaseOrder,
        allParts: List<InventoryPart>,
        supplier: Supplier?
    ): Result<Unit>

    suspend fun updatePurchaseOrderVin(
        userId: String,
        orderId: String,
        vin: String,
        vinPhotoBase64: String
    ): Result<Unit>

    suspend fun deletePurchaseOrder(userId: String, orderId: String): Result<Unit>

    suspend fun recordSupplierPayment(
        userId: String,
        supplier: Supplier,
        amountLek: Long,
        relatedPartName: String = "",
        relatedOrderId: String = "",
        note: String = "",
        receiptBase64: String = ""
    ): Result<Unit>

    suspend fun updateSupplierPaymentReceipt(
        userId: String,
        paymentId: String,
        note: String,
        receiptBase64: String,
        relatedPartName: String
    ): Result<Unit>

    suspend fun deleteSupplierPayment(
        userId: String,
        paymentId: String
    ): Result<Unit>

    suspend fun addSupplier(
        userId: String,
        name: String,
        phone: String,
        city: String,
        initialDebtLek: Long
    ): Result<Unit>

    suspend fun deleteSupplier(
        userId: String,
        supplierId: String
    ): Result<Unit>

    suspend fun recordClientPayment(
        userId: String,
        client: Client,
        amountLek: Long,
        note: String = ""
    ): Result<Unit>

    suspend fun deleteClientPayment(
        userId: String,
        paymentId: String
    ): Result<Unit>

    suspend fun addClient(
        userId: String,
        name: String,
        vehicleInfo: String,
        initialDebtLek: Long
    ): Result<Unit>

    suspend fun deleteClient(
        userId: String,
        clientId: String
    ): Result<Unit>
}
