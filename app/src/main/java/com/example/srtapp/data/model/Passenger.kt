package com.example.srtapp.data.model

// ─── SRT Passengers ───

enum class SrtPassengerType(val typeCode: String, val displayName: String) {
    ADULT("1", "어른/청소년"),
    CHILD("5", "어린이"),
    SENIOR("4", "경로"),
    DISABILITY_1_3("2", "장애 1~3급"),
    DISABILITY_4_6("3", "장애 4~6급"),
}

data class SrtPassenger(val type: SrtPassengerType, val count: Int) {
    fun display(): String = "${type.displayName} ${count}명"
}

object SrtPassengerHelper {
    private val WINDOW_SEAT = mapOf<Boolean?, String>(null to "000", true to "012", false to "013")

    fun getPassengerDict(
        passengers: List<SrtPassenger>,
        specialSeat: Boolean = false,
        windowSeat: Boolean? = null,
    ): Map<String, String> {
        val combined = passengers.filter { it.count > 0 }
        val totalCount = combined.sumOf { it.count }

        val data = mutableMapOf(
            "totPrnb" to totalCount.toString(),
            "psgGridcnt" to combined.size.toString(),
            "locSeatAttCd1" to (WINDOW_SEAT[windowSeat] ?: "000"),
            "rqSeatAttCd1" to "015",
            "dirSeatAttCd1" to "009",
            "smkSeatAttCd1" to "000",
            "etcSeatAttCd1" to "000",
            "psrmClCd1" to if (specialSeat) "2" else "1",
        )

        combined.forEachIndexed { index, passenger ->
            val i = index + 1
            data["psgTpCd$i"] = passenger.type.typeCode
            data["psgInfoPerPrnb$i"] = passenger.count.toString()
        }

        return data
    }
}

// ─── KTX Passengers ───

enum class KtxPassengerType(
    val typeCode: String,
    val discountType: String,
    val displayName: String,
) {
    ADULT("1", "000", "어른/청소년"),
    CHILD("3", "000", "어린이"),
    SENIOR("1", "131", "경로우대"),
    DISABILITY_1_3("1", "111", "중증장애인"),
    DISABILITY_4_6("1", "112", "경증장애인"),
}

data class KtxPassenger(val type: KtxPassengerType, val count: Int) {
    fun display(): String = "${type.displayName} ${count}명"

    fun getDict(index: Int): Map<String, String> {
        val i = index.toString()
        return mapOf(
            "txtPsgTpCd$i" to type.typeCode,
            "txtDiscKndCd$i" to type.discountType,
            "txtCompaCnt$i" to count.toString(),
            "txtCardCode_$i" to "",
            "txtCardNo_$i" to "",
            "txtCardPw_$i" to "",
        )
    }
}

// ─── Seat Type Options ───

enum class SeatOption(val displayName: String) {
    GENERAL_FIRST("일반실 우선"),
    GENERAL_ONLY("일반실만"),
    SPECIAL_FIRST("특실 우선"),
    SPECIAL_ONLY("특실만"),
}

// ─── KTX Train Type ───

object KtxTrainType {
    const val KTX = "100"
    const val SAEMAEUL = "101"
    const val MUGUNGHWA = "102"
    const val ALL = "109"
}
