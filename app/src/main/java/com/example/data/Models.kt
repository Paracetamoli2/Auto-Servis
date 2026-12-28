package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ServiceCategory(val label: String) {
    VAJ_FILTRA("Vaj & Filtra"),
    FRENA("Frena"),
    MOTOR("Motor"),
    TJERA("Të tjera");

    companion object {
        fun fromRaw(raw: String?): ServiceCategory =
            entries.firstOrNull { it.name == raw } ?: TJERA
    }
}

enum class PartCategory(val label: String) {
    FILTRA("Filtra"),
    VAJRA("Vajra & Lëngje"),
    FRENA("Frena"),
    ELEKTRIKE("Elektrike"),
    TJERA("Të tjera");

    companion object {
        fun fromRaw(raw: String?): PartCategory =
            entries.firstOrNull { it.name == raw } ?: TJERA
    }
}

enum class OrderStatus(val label: String) {
    PENDING("Në pritje"),
    RECEIVED("Pranuar");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class WorkshopSettings(
    @DocumentId val id: String = "",
    val workshopName: String = "Auto Servis Kopaci",
    val dailyGoalLek: Long = 80_000L,
    val seeded: Boolean = false,
    val usingSampleData: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceRecord(
    @DocumentId val id: String = "",
    val plate: String = "",
    val ownerName: String = "",
    val vehicleModel: String = "",
    val vin: String = "",
    val category: String = ServiceCategory.VAJ_FILTRA.name,
    val servicesText: String = "",
    val amountLek: Long = 0L,
    val paid: Boolean = true,
    val clientId: String = "",
    val dateBucket: String = "",
    val mileageKm: Long = 0L,
    val nextServiceKm: Long = 0L,
    val nextServiceDate: String = "",
    val consumedPartsSummary: String = "",
    val clientCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ServiceCategory get() = ServiceCategory.fromRaw(category)
    val hasReminder: Boolean get() = nextServiceKm > 0L || nextServiceDate.isNotBlank()
}

data class ConsumedPartSelection(
    val part: InventoryPart?,
    val partName: String,
    val unitLabel: String = "copë",
    val unitPriceLek: Long = 0L,
    val quantity: Long,
    val inStockAvailable: Long = part?.quantity ?: 0L
) {
    val resolvedPartId: String get() = part?.id.orEmpty()
    val deductFromStockQty: Long get() = quantity.coerceAtMost(inStockAvailable.coerceAtLeast(0L))
    val orderShortageQty: Long get() = (quantity - deductFromStockQty).coerceAtLeast(0L)
    val isFullyInStock: Boolean get() = orderShortageQty == 0L && deductFromStockQty > 0L
    val isOutOfStock: Boolean get() = deductFromStockQty == 0L
}

@Keep
@IgnoreExtraProperties
data class InventoryPart(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val oemCode: String = "",
    val category: String = PartCategory.TJERA.name,
    val unitLabel: String = "copë",
    val quantity: Long = 0L,
    val minQuantity: Long = 0L,
    val unitPriceLek: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: PartCategory get() = PartCategory.fromRaw(category)
    val belowMinimum: Boolean get() = quantity < minQuantity
    val totalValueLek: Long get() = quantity * unitPriceLek
}

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val name: String = "",
    val phone: String = "",
    val city: String = "",
    val debtLek: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Client(
    @DocumentId val id: String = "",
    val name: String = "",
    val vehicleInfo: String = "",
    val debtLek: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PurchaseOrderItem(
    val partId: String = "",
    val partName: String = "",
    val quantity: Long = 1L,
    val unitLabel: String = "copë",
    val unitCostLek: Long = 0L
) {
    val subtotalLek: Long get() = quantity * unitCostLek
}

data class OrderItemDraft(
    val partId: String = "",
    val partName: String = "",
    val quantity: Long = 1L,
    val unitLabel: String = "copë",
    val unitCostLek: Long = 0L
) {
    val subtotalLek: Long get() = quantity * unitCostLek
}

@Keep
@IgnoreExtraProperties
data class PurchaseOrder(
    @DocumentId val id: String = "",
    val poCode: String = "",
    val partId: String = "",
    val partName: String = "",
    val quantity: Long = 1L,
    val unitLabel: String = "copë",
    val supplierId: String = "",
    val supplierName: String = "",
    val totalCostLek: Long = 0L,
    val status: String = OrderStatus.PENDING.name,
    val items: List<PurchaseOrderItem> = emptyList(),
    val vin: String = "",
    val vinPhotoBase64: String = "",
    val serviceId: String = "",
    val clientCode: String = "",
    val clientName: String = "",
    val vehiclePlate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: OrderStatus get() = OrderStatus.fromRaw(status)
    val hasVinPhoto: Boolean get() = vinPhotoBase64.isNotBlank()
    val hasServiceLink: Boolean get() = serviceId.isNotBlank() || clientCode.isNotBlank()

    val resolvedItems: List<PurchaseOrderItem>
        get() = if (items.isNotEmpty()) {
            items
        } else if (partName.isNotBlank()) {
            listOf(
                PurchaseOrderItem(
                    partId = partId,
                    partName = partName,
                    quantity = quantity.coerceAtLeast(1L),
                    unitLabel = unitLabel.ifBlank { "copë" },
                    unitCostLek = if (quantity > 0L) totalCostLek / quantity else totalCostLek
                )
            )
        } else {
            emptyList()
        }
}

@Keep
@IgnoreExtraProperties
data class SupplierPayment(
    @DocumentId val id: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val relatedPartName: String = "",
    val relatedOrderId: String = "",
    val amountLek: Long = 0L,
    val note: String = "",
    val receiptBase64: String = "",
    val dateBucket: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasReceipt: Boolean get() = receiptBase64.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class ClientPayment(
    @DocumentId val id: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val amountLek: Long = 0L,
    val note: String = "",
    val dateBucket: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class WorkshopSnapshot(
    val settings: WorkshopSettings = WorkshopSettings(),
    val services: List<ServiceRecord> = emptyList(),
    val inventory: List<InventoryPart> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val clients: List<Client> = emptyList(),
    val purchaseOrders: List<PurchaseOrder> = emptyList(),
    val supplierPayments: List<SupplierPayment> = emptyList(),
    val clientPayments: List<ClientPayment> = emptyList()
)

fun formatLek(amount: Long): String {
    val nf = NumberFormat.getNumberInstance(Locale.US)
    return "${nf.format(amount)} L"
}

fun formatNumber(value: Long): String =
    NumberFormat.getNumberInstance(Locale.US).format(value)

fun dateBucketForDaysAgo(daysAgo: Int = 0): String {
    val cal = Calendar.getInstance()
    if (daysAgo != 0) cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(cal.time)
}

fun relativeDateLabel(dateBucket: String): String {
    val today = dateBucketForDaysAgo(0)
    val yesterday = dateBucketForDaysAgo(1)
    return when (dateBucket) {
        today -> "Sot"
        yesterday -> "Dje"
        else -> {
            runCatching {
                val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val out = SimpleDateFormat("dd MMM", Locale.forLanguageTag("sq"))
                val date: Date? = parser.parse(dateBucket)
                if (date != null) out.format(date) else dateBucket
            }.getOrDefault(dateBucket)
        }
    }
}

fun generatePoCode(): String {
    val year = Calendar.getInstance().get(Calendar.YEAR)
    val suffix = (System.currentTimeMillis() % 9000 + 1000).toInt()
    return "PO-$year-$suffix"
}

fun generateClientCode(): String {
    val year = Calendar.getInstance().get(Calendar.YEAR)
    val suffix = ((System.currentTimeMillis() / 7L) % 9000L + 1000L).toInt()
    return "KL-$year-$suffix"
}

fun formatTimestampLabel(timestamp: Timestamp?, fallbackBucket: String = ""): String {
    if (timestamp != null) {
        val date = timestamp.toDate()
        val dayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
        val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(date)
        return "${relativeDateLabel(dayStr)} · $timeStr"
    }
    return if (fallbackBucket.isNotBlank()) relativeDateLabel(fallbackBucket) else "—"
}

fun timestampForDaysAgo(daysAgo: Int, hourOfDay: Int = 10, minute: Int = 0): Timestamp {
    val nowMs = System.currentTimeMillis()
    if (daysAgo <= 0) return Timestamp(Date(nowMs))
    val cal = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -daysAgo)
        set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(0, 23))
        set(Calendar.MINUTE, minute.coerceIn(0, 59))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val safeMs = cal.timeInMillis.coerceAtMost(nowMs)
    return Timestamp(Date(safeMs))
}

fun timestampFromDateBucket(dateBucket: String): Timestamp? {
    if (dateBucket.isBlank()) return null
    return runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val parsed = parser.parse(dateBucket) ?: return null
        val cal = Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        Timestamp(cal.time)
    }.getOrNull()
}

fun effectiveSortTimeMs(timestamp: Timestamp?, dateBucket: String = ""): Long =
    timestamp?.toDate()?.time ?: timestampFromDateBucket(dateBucket)?.toDate()?.time ?: 0L

