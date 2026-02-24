package com.example.srtapp.data.model

import org.json.JSONObject

// ─── SRT Ticket ───

data class SRTTicket(
    val car: String,
    val seat: String,
    val seatTypeCode: String,
    val seatType: String,
    val passengerTypeCode: String,
    val passengerType: String,
    val price: Int,
    val originalPrice: Int,
    val discount: Int,
    val isWaiting: Boolean,
) {
    fun display(): String {
        return if (isWaiting) {
            "예약대기 ($seatType) $passengerType[${price}원(${discount}원 할인)]"
        } else {
            "${car}호차 $seat ($seatType) $passengerType [${price}원(${discount}원 할인)]"
        }
    }

    companion object {
        private val SEAT_TYPE = mapOf("1" to "일반실", "2" to "특실")
        private val DISCOUNT_TYPE = mapOf(
            "000" to "어른/청소년", "101" to "탄력운임기준할인", "105" to "자유석 할인",
            "106" to "입석 할인", "107" to "역방향석 할인", "108" to "출입구석 할인",
            "109" to "가족석 일반전환 할인", "111" to "구간별 특정운임", "112" to "열차별 특정운임",
            "113" to "구간별 비율할인(기준)", "114" to "열차별 비율할인(기준)",
            "121" to "공항직결 수색연결운임", "131" to "구간별 특별할인(기준)",
            "132" to "열차별 특별할인(기준)", "133" to "기본 특별할인(기준)",
            "191" to "정차역 할인", "192" to "매체 할인", "201" to "어린이",
            "202" to "동반유아 할인", "204" to "경로", "205" to "1~3급 장애인", "206" to "4~6급 장애인",
        )

        fun fromJson(data: JSONObject): SRTTicket {
            val seatTypeCode = data.optString("psrmClCd", "1")
            val passengerTypeCode = data.optString("dcntKndCd", "000")
            val seatStr = data.optString("seatNo", "")
            return SRTTicket(
                car = data.optString("scarNo", ""),
                seat = seatStr,
                seatTypeCode = seatTypeCode,
                seatType = SEAT_TYPE[seatTypeCode] ?: "일반실",
                passengerTypeCode = passengerTypeCode,
                passengerType = DISCOUNT_TYPE[passengerTypeCode] ?: "기타 할인",
                price = data.optString("rcvdAmt", "0").toInt(),
                originalPrice = data.optString("stdrPrc", "0").toInt(),
                discount = data.optString("dcntPrc", "0").toInt(),
                isWaiting = seatStr.isEmpty(),
            )
        }
    }
}

// ─── KTX Seat ───

data class KorailSeat(
    val car: String,
    val seat: String,
    val seatType: String,
    val passengerType: String,
    val price: Int,
    val originalPrice: Int,
    val discount: Int,
    val isWaiting: Boolean,
) {
    fun display(): String {
        return if (isWaiting) {
            "예약대기 ($seatType) $passengerType[${price}원(${discount}원 할인)]"
        } else {
            "${car}호차 $seat ($seatType) $passengerType [${price}원(${discount}원 할인)]"
        }
    }

    companion object {
        fun fromJson(data: JSONObject): KorailSeat {
            val seatStr = data.optString("h_seat_no", "")
            return KorailSeat(
                car = data.optString("h_srcar_no", ""),
                seat = seatStr,
                seatType = data.optString("h_psrm_cl_nm", ""),
                passengerType = data.optString("h_psg_tp_dv_nm", ""),
                price = data.optString("h_rcvd_amt", "0").toIntOrNull() ?: 0,
                originalPrice = data.optString("h_seat_prc", "0").toIntOrNull() ?: 0,
                discount = data.optString("h_dcnt_amt", "0").toIntOrNull() ?: 0,
                isWaiting = seatStr.isEmpty(),
            )
        }
    }
}

// ─── KTX Ticket (paid) ───

data class KorailTicket(
    val trainTypeName: String,
    val trainNo: String,
    val depName: String,
    val depDate: String,
    val depTime: String,
    val arrName: String,
    val arrTime: String,
    val pnrNo: String,
    val saleInfo1: String,
    val saleInfo2: String,
    val saleInfo3: String,
    val saleInfo4: String,
    val price: Int,
    val carNo: String,
    val seatNo: String,
    val seatNoEnd: String?,
    val seatNoCount: Int,
) {
    fun display(): String {
        val depH = depTime.substring(0, 2)
        val depM = depTime.substring(2, 4)
        val arrH = arrTime.substring(0, 2)
        val arrM = arrTime.substring(2, 4)
        val depDateStr = "${depDate.substring(4, 6).toInt().toString().padStart(2, '0')}/${depDate.substring(6).toInt().toString().padStart(2, '0')}"
        val name = trainTypeName.take(3)

        var msg = "[$name $trainNo] $depDateStr $depH:$depM~$arrH:$arrM  $depName~$arrName => ${carNo}호"
        msg += if (seatNoCount != 1 && seatNoEnd != null) {
            " $seatNo~$seatNoEnd"
        } else {
            " $seatNo"
        }
        msg += ", ${price}원"
        return msg
    }

    fun getTicketNo(): String = "$saleInfo1-$saleInfo2-$saleInfo3-$saleInfo4"

    companion object {
        fun fromJson(data: JSONObject): KorailTicket {
            val ticketList = data.getJSONArray("ticket_list")
            val trainInfo = ticketList.getJSONObject(0).getJSONArray("train_info").getJSONObject(0)
            return KorailTicket(
                trainTypeName = trainInfo.optString("h_trn_clsf_nm", ""),
                trainNo = trainInfo.optString("h_trn_no", ""),
                depName = trainInfo.optString("h_dpt_rs_stn_nm", ""),
                depDate = trainInfo.optString("h_dpt_dt", ""),
                depTime = trainInfo.optString("h_dpt_tm", ""),
                arrName = trainInfo.optString("h_arv_rs_stn_nm", ""),
                arrTime = trainInfo.optString("h_arv_tm", ""),
                pnrNo = trainInfo.optString("h_pnr_no", ""),
                saleInfo1 = trainInfo.optString("h_orgtk_wct_no", ""),
                saleInfo2 = trainInfo.optString("h_orgtk_ret_sale_dt", ""),
                saleInfo3 = trainInfo.optString("h_orgtk_sale_sqno", ""),
                saleInfo4 = trainInfo.optString("h_orgtk_ret_pwd", ""),
                price = trainInfo.optString("h_rcvd_amt", "0").toIntOrNull() ?: 0,
                carNo = trainInfo.optString("h_srcar_no", ""),
                seatNo = trainInfo.optString("h_seat_no", ""),
                seatNoEnd = trainInfo.optString("h_seat_no_end", "").ifEmpty { null },
                seatNoCount = trainInfo.optString("h_seat_cnt", "1").toIntOrNull() ?: 1,
            )
        }
    }
}
