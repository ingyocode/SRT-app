package com.example.srtapp.data.model

import org.json.JSONObject

// ─── SRT Reservation ───

data class SRTReservation(
    val reservationNumber: String,
    val totalCost: Int,
    val seatCount: Int,
    val trainCode: String,
    val trainName: String,
    val trainNumber: String,
    val depDate: String,
    val depTime: String,
    val depStationCode: String,
    val depStationName: String,
    val arrTime: String,
    val arrStationCode: String,
    val arrStationName: String,
    val paymentDate: String,
    val paymentTime: String,
    val paid: Boolean,
    val isRunning: Boolean,
    val isWaiting: Boolean,
    val tickets: List<SRTTicket>,
) {
    fun display(): String {
        var base = "[$trainName] " +
                "${depDate.substring(4, 6)}월 ${depDate.substring(6, 8)}일, " +
                "$depStationName~$arrStationName" +
                "(${depTime.substring(0, 2)}:${depTime.substring(2, 4)}~${arrTime.substring(0, 2)}:${arrTime.substring(2, 4)}) " +
                "${totalCost}원(${seatCount}석)"

        if (!paid) {
            if (!isWaiting) {
                base += ", 구입기한 ${paymentDate.substring(4, 6)}월 ${paymentDate.substring(6, 8)}일 " +
                        "${paymentTime.substring(0, 2)}:${paymentTime.substring(2, 4)}"
            } else if (!isRunning) {
                base += ", 예약대기"
            }
        }
        if (isRunning) base += " (운행중)"
        return base
    }

    companion object {
        fun fromJson(train: JSONObject, pay: JSONObject, tickets: List<SRTTicket>): SRTReservation {
            val stationName = SrtStations.STATION_NAME
            val trainCode = pay.getString("stlbTrnClsfCd")
            val depCode = pay.getString("dptRsStnCd")
            val arrCode = pay.getString("arvRsStnCd")
            val payDate = pay.optString("iseLmtDt", "")
            val payTime = pay.optString("iseLmtTm", "")
            val paid = pay.optString("stlFlg", "N") == "Y"
            val seatCount = if (train.has("tkSpecNum")) {
                train.optString("tkSpecNum", "0")
            } else {
                train.optString("seatNum", "0")
            }

            return SRTReservation(
                reservationNumber = train.getString("pnrNo"),
                totalCost = train.optString("rcvdAmt", "0").toInt(),
                seatCount = seatCount.toIntOrNull() ?: 0,
                trainCode = trainCode,
                trainName = TRAIN_NAME[trainCode] ?: trainCode,
                trainNumber = pay.getString("trnNo"),
                depDate = pay.getString("dptDt"),
                depTime = pay.getString("dptTm"),
                depStationCode = depCode,
                depStationName = stationName[depCode] ?: depCode,
                arrTime = pay.getString("arvTm"),
                arrStationCode = arrCode,
                arrStationName = stationName[arrCode] ?: arrCode,
                paymentDate = payDate,
                paymentTime = payTime,
                paid = paid,
                isRunning = !train.has("tkSpecNum"),
                isWaiting = !(paid || payDate.isNotEmpty() || payTime.isNotEmpty()),
                tickets = tickets,
            )
        }
    }
}

// ─── KTX Reservation ───

data class KorailReservation(
    val rsvId: String,
    val trainTypeName: String,
    val trainNo: String,
    val depName: String,
    val depCode: String,
    val depDate: String,
    val depTime: String,
    val arrName: String,
    val arrCode: String,
    val arrTime: String,
    val seatNoCount: Int,
    val buyLimitDate: String,
    val buyLimitTime: String,
    val price: Int,
    val journeyNo: String,
    val journeyCnt: String,
    val rsvChgNo: String,
    val isWaiting: Boolean,
    val wctNo: String,
    val tickets: List<KorailSeat>,
) {
    fun display(): String {
        val depH = depTime.substring(0, 2)
        val depM = depTime.substring(2, 4)
        val arrH = arrTime.substring(0, 2)
        val arrM = arrTime.substring(2, 4)
        val depDateStr = "${depDate.substring(4, 6).toInt().toString().padStart(2, '0')}/${depDate.substring(6).toInt().toString().padStart(2, '0')}"
        val name = trainTypeName.take(3)

        var msg = "[$name $trainNo] $depDateStr $depH:$depM~$arrH:$arrM  $depName~$arrName, ${price}원(${seatNoCount}석)"

        if (isWaiting) {
            msg += ", 예약대기"
        } else {
            val limitTime = "${buyLimitTime.substring(0, 2)}:${buyLimitTime.substring(2, 4)}"
            val limitDate = "${buyLimitDate.substring(4, 6).toInt()}월 ${buyLimitDate.substring(6).toInt()}일"
            msg += ", 구입기한 $limitDate $limitTime"
        }
        return msg
    }

    companion object {
        fun fromJson(data: JSONObject, tickets: List<KorailSeat>, wctNo: String): KorailReservation {
            val buyLimitDate = data.optString("h_ntisu_lmt_dt", "00000000")
            val buyLimitTime = data.optString("h_ntisu_lmt_tm", "235959")
            return KorailReservation(
                rsvId = data.optString("h_pnr_no", ""),
                trainTypeName = data.optString("h_trn_clsf_nm", ""),
                trainNo = data.optString("h_trn_no", ""),
                depName = data.optString("h_dpt_rs_stn_nm", ""),
                depCode = data.optString("h_dpt_rs_stn_cd", ""),
                depDate = data.optString("h_run_dt", ""),
                depTime = data.optString("h_dpt_tm", ""),
                arrName = data.optString("h_arv_rs_stn_nm", ""),
                arrCode = data.optString("h_arv_rs_stn_cd", ""),
                arrTime = data.optString("h_arv_tm", ""),
                seatNoCount = data.optString("h_tot_seat_cnt", "0").toIntOrNull() ?: 0,
                buyLimitDate = buyLimitDate,
                buyLimitTime = buyLimitTime,
                price = data.optString("h_rsv_amt", "0").toIntOrNull() ?: 0,
                journeyNo = data.optString("txtJrnySqno", "001"),
                journeyCnt = data.optString("txtJrnyCnt", "01"),
                rsvChgNo = data.optString("hidRsvChgNo", "00000"),
                isWaiting = buyLimitDate == "00000000" || buyLimitTime == "235959",
                wctNo = wctNo,
                tickets = tickets,
            )
        }
    }
}
