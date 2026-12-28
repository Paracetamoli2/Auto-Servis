package com.example.data

object SampleData {
    data class SeedPart(
        val id: String,
        val name: String,
        val description: String,
        val oemCode: String,
        val category: PartCategory,
        val unitLabel: String,
        val quantity: Long,
        val minQuantity: Long,
        val unitPriceLek: Long
    )

    data class SeedSupplier(
        val id: String,
        val name: String,
        val phone: String,
        val city: String,
        val debtLek: Long
    )

    data class SeedClient(
        val id: String,
        val name: String,
        val vehicleInfo: String,
        val debtLek: Long
    )

    data class SeedService(
        val id: String,
        val plate: String,
        val ownerName: String,
        val vehicleModel: String,
        val vin: String,
        val category: ServiceCategory,
        val servicesText: String,
        val amountLek: Long,
        val paid: Boolean,
        val clientId: String,
        val daysAgo: Int,
        val mileageKm: Long = 0L,
        val nextServiceKm: Long = 0L,
        val nextServiceDate: String = "",
        val consumedPartsSummary: String = ""
    )

    data class SeedOrder(
        val id: String,
        val poCode: String,
        val partId: String,
        val partName: String,
        val quantity: Long,
        val unitLabel: String,
        val supplierId: String,
        val supplierName: String,
        val totalCostLek: Long
    )

    // Total units: 221 | Total value: 471,950 L | Below minimum: 3
    val parts = listOf(
        SeedPart("part_filter_oil", "Filtër vaji VW / Audi", "Për motorë 1.0–1.4 TSI", "04E115561H", PartCategory.FILTRA, "copë", 3L, 5L, 850L),
        SeedPart("part_oil_5w30", "Vaj motori 5W-30", "Castrol sintetik, me litër", "CST-5W30-LL", PartCategory.VAJRA, "litra", 42L, 20L, 1_250L),
        SeedPart("part_brake_pads", "Ferrota frenash para", "Set Brembo, VW Golf 7", "5Q0698151", PartCategory.FRENA, "sete", 8L, 10L, 3_800L),
        SeedPart("part_brake_disc", "Disk freni para", "I ventiluar, 312 mm", "5Q0615301F", PartCategory.FRENA, "copë", 14L, 6L, 5_900L),
        SeedPart("part_air_filter", "Filtër ajri Bosch", "Për VW / Audi / Skoda", "F026400142", PartCategory.FILTRA, "copë", 4L, 8L, 1_100L),
        SeedPart("part_atf_oil", "Vaj transmisioni ATF", "Sintetik DSG / automatik", "G052182A2", PartCategory.VAJRA, "litra", 24L, 10L, 2_100L),
        SeedPart("part_battery", "Bateri 74Ah Varta", "Blue Dynamic Start-Stop", "VRT-574012", PartCategory.ELEKTRIKE, "copë", 10L, 4L, 11_500L),
        SeedPart("part_spark_plugs", "Kandele iridium NGK", "Set performancë benzine", "NGK-BKR6EIX", PartCategory.ELEKTRIKE, "copë", 36L, 12L, 1_450L),
        SeedPart("part_cabin_filter", "Filtër kabine me karbon", "Antialergjik, VW / Audi", "CUK26009", PartCategory.FILTRA, "copë", 28L, 10L, 1_400L),
        SeedPart("part_brake_fluid", "Lëng frenash DOT 4", "ATE sintetik, bidon 1L", "ATE-039901", PartCategory.VAJRA, "litra", 22L, 8L, 850L),
        SeedPart("part_wipers", "Fshirëse xhami Aero", "Set Bosch Aerotwin 650/450", "A863S", PartCategory.TJERA, "sete", 30L, 6L, 800L)
    )

    // Total debt owed to suppliers: 145,000 L
    val suppliers = listOf(
        SeedSupplier("sup_autoparts_tirana", "AutoParts Tirana", "+355 69 123 4567", "Tiranë", 62_000L),
        SeedSupplier("sup_europjese_durres", "EuroPjesë Durrës", "+355 68 987 6543", "Durrës", 48_000L),
        SeedSupplier("sup_balkan_motor", "Balkan Motor Parts", "+355 67 555 0101", "Elbasan", 35_000L)
    )

    // Total debt owed by clients: 155,000 L
    val clients = listOf(
        SeedClient("cli_flota_express", "Flota Tirana Express", "6 mjete · Ford Transit", 120_000L),
        SeedClient("cli_ardit_kola", "Ardit Kola", "VW Passat · AA 234 CC", 35_000L),
        SeedClient("cli_ermal_gashi", "Ermal Gashi", "Audi A4 · AB 456 CD", 0L),
        SeedClient("cli_ilir_hoxha", "Ilir Hoxha", "VW Golf 7 · AA 123 BB", 0L),
        SeedClient("cli_sokol_berisha", "Sokol Berisha", "Audi A6 · AA 777 DD", 0L),
        SeedClient("cli_gent_leka", "Gent Leka", "BMW X5 · AC 999 XY", 0L)
    )

    // Today's revenue: 25,900 + 12,600 + 10,000 = 48,500 L (3 shërbime · synimi 80,000 L)
    val services = listOf(
        SeedService("svc_ilir_golf", "AA 123 BB", "Ilir Hoxha", "VW Golf 7", "WVWZZZAUZHW123456", ServiceCategory.VAJ_FILTRA, "Vaj & Filtra + Frena", 25_900L, true, "cli_ilir_hoxha", 0, 148_200L, 158_200L, "", "Vaj 5W-30 x4, Filtër vaji x1"),
        SeedService("svc_ermal_a4", "AB 456 CD", "Ermal Gashi", "Audi A4", "WAUZZZ8K9DA018432", ServiceCategory.VAJ_FILTRA, "Vaj & Filtra", 12_600L, true, "cli_ermal_gashi", 0, 184_500L, 194_500L, "", "Vaj 5W-30 x5, Filtër ajri x1"),
        SeedService("svc_sokol_a6", "AA 777 DD", "Sokol Berisha", "Audi A6", "WAUZZZ4G7EN044112", ServiceCategory.FRENA, "Kontroll & Frena", 10_000L, true, "cli_sokol_berisha", 0, 212_000L, 232_000L, "", "Ferrota frenash para x1"),
        SeedService("svc_ardit_passat", "AA 234 CC", "Ardit Kola", "VW Passat", "WVWZZZ3CZGE091234", ServiceCategory.MOTOR, "Set distribuimi + Pompë uji", 35_000L, false, "cli_ardit_kola", 1, 165_800L, 225_800L, "", "Lëng frenash DOT 4 x1"),
        SeedService("svc_gent_x5", "AC 999 XY", "Gent Leka", "BMW X5", "WBAKS410900H78123", ServiceCategory.VAJ_FILTRA, "Vaj & Filtra + Diagnostikë", 18_400L, true, "cli_gent_leka", 2, 118_900L, 128_900L, "", "Vaj 5W-30 x6, Filtër kabine x1")
    )

    data class SeedSupplierPayment(
        val id: String,
        val supplierId: String,
        val supplierName: String,
        val relatedPartName: String,
        val amountLek: Long,
        val note: String,
        val daysAgo: Int
    )

    val purchaseOrders = listOf(
        SeedOrder(
            id = "po_2026_0148",
            poCode = "PO-2026-0148",
            partId = "part_filter_oil",
            partName = "Filtër vaji VW / Audi",
            quantity = 10L,
            unitLabel = "copë",
            supplierId = "sup_autoparts_tirana",
            supplierName = "AutoParts Tirana",
            totalCostLek = 6_000L
        )
    )

    val supplierPayments = listOf(
        SeedSupplierPayment(
            id = "pay_sample_1",
            supplierId = "sup_autoparts_tirana",
            supplierName = "AutoParts Tirana",
            relatedPartName = "Filtër vaji VW / Audi",
            amountLek = 15_000L,
            note = "Fatura #1042 · Transfer bankar",
            daysAgo = 1
        ),
        SeedSupplierPayment(
            id = "pay_sample_2",
            supplierId = "sup_europjese_durres",
            supplierName = "EuroPjesë Durrës",
            relatedPartName = "Disk freni para",
            amountLek = 22_000L,
            note = "Fatura #889 · Pagesë e pjesshme",
            daysAgo = 3
        )
    )

    data class SeedClientPayment(
        val id: String,
        val clientId: String,
        val clientName: String,
        val amountLek: Long,
        val note: String,
        val daysAgo: Int
    )

    val clientPayments = listOf(
        SeedClientPayment(
            id = "cpay_sample_1",
            clientId = "cli_flota_express",
            clientName = "Flota Tirana Express",
            amountLek = 30_000L,
            note = "Kësti i parë · Transfer bankar",
            daysAgo = 1
        ),
        SeedClientPayment(
            id = "cpay_sample_2",
            clientId = "cli_ilir_hoxha",
            clientName = "Ilir Hoxha",
            amountLek = 25_900L,
            note = "AA 123 BB · Pagesë cash",
            daysAgo = 0
        )
    )
}
