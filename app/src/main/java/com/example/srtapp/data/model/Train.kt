package com.example.srtapp.data.model

import org.json.JSONObject

// ─── SRT Train ───

data class SRTTrain(
    val trainCode: String,
    val trainName: String,
    val trainNumber: String,
    val depDate: String,
    val depTime: String,
    val depStationCode: String,
    val depStationName: String,
    val depStationRunOrder: String,
    val depStationConstitutionOrder: String,
    val arrDate: String,
    val arrTime: String,
    val arrStationCode: String,
    val arrStationName: String,
    val arrStationRunOrder: String,
    val arrStationConstitutionOrder: String,
    val generalSeatState: String,
    val specialSeatState: String,
    val reserveWaitPossibleName: String,
    val reserveWaitPossibleCode: Int,
) {
    fun generalSeatAvailable(): Boolean = "예약가능" in generalSeatState
    fun specialSeatAvailable(): Boolean = "예약가능" in specialSeatState
    fun reserveStandbyAvailable(): Boolean = reserveWaitPossibleCode == 9
    fun seatAvailable(): Boolean = generalSeatAvailable() || specialSeatAvailable()

    fun display(): String {
        val depHour = depTime.substring(0, 2)
        val depMin = depTime.substring(2, 4)
        val arrHour = arrTime.substring(0, 2)
        val arrMin = arrTime.substring(2, 4)
        var duration = (arrHour.toInt() * 60 + arrMin.toInt()) - (depHour.toInt() * 60 + depMin.toInt())
        if (duration < 0) duration += 24 * 60
        val month = depDate.substring(4, 6)
        val day = depDate.substring(6, 8)

        var msg = "[$trainName $trainNumber] $month/$day $depHour:$depMin~$arrHour:$arrMin  " +
                "$depStationName~$arrStationName  특실 $specialSeatState, 일반실 $generalSeatState"
        if (reserveWaitPossibleCode >= 0) {
            msg += ", 예약대기 $reserveWaitPossibleName"
        }
        msg += " (${duration}분)"
        return msg
    }

    companion object {
        fun fromJson(data: JSONObject): SRTTrain {
            val stationName = SrtStations.STATION_NAME
            val depCode = data.getString("dptRsStnCd")
            val arrCode = data.getString("arvRsStnCd")
            val trainCode = data.getString("stlbTrnClsfCd")
            return SRTTrain(
                trainCode = trainCode,
                trainName = TRAIN_NAME[trainCode] ?: trainCode,
                trainNumber = data.getString("trnNo"),
                depDate = data.getString("dptDt"),
                depTime = data.getString("dptTm"),
                depStationCode = depCode,
                depStationName = stationName[depCode] ?: depCode,
                depStationRunOrder = data.getString("dptStnRunOrdr"),
                depStationConstitutionOrder = data.getString("dptStnConsOrdr"),
                arrDate = data.getString("arvDt"),
                arrTime = data.getString("arvTm"),
                arrStationCode = arrCode,
                arrStationName = stationName[arrCode] ?: arrCode,
                arrStationRunOrder = data.getString("arvStnRunOrdr"),
                arrStationConstitutionOrder = data.getString("arvStnConsOrdr"),
                generalSeatState = data.getString("gnrmRsvPsbStr"),
                specialSeatState = data.getString("sprmRsvPsbStr"),
                reserveWaitPossibleName = data.getString("rsvWaitPsbCdNm"),
                reserveWaitPossibleCode = data.getString("rsvWaitPsbCd").toInt(),
            )
        }
    }
}

// ─── KTX Train ───

data class KorailTrain(
    val trainType: String,
    val trainTypeName: String,
    val trainGroup: String,
    val trainNo: String,
    val delayTime: String,
    val depName: String,
    val depCode: String,
    val depDate: String,
    val depTime: String,
    val arrName: String,
    val arrCode: String,
    val arrDate: String,
    val arrTime: String,
    val runDate: String,
    val reservePossible: String,
    val reservePossibleName: String,
    val specialSeat: String,
    val generalSeat: String,
    val waitReserveFlag: Int,
) {
    fun hasSpecialSeat(): Boolean = specialSeat == "11"
    fun hasGeneralSeat(): Boolean = generalSeat == "11"
    fun hasSeat(): Boolean = hasGeneralSeat() || hasSpecialSeat()
    fun hasGeneralWaitingList(): Boolean = waitReserveFlag == 9
    fun hasWaitingList(): Boolean = hasGeneralWaitingList()

    fun display(): String {
        val depH = depTime.substring(0, 2)
        val depM = depTime.substring(2, 4)
        val arrH = arrTime.substring(0, 2)
        val arrM = arrTime.substring(2, 4)
        val depDateStr = "${depDate.substring(4, 6).toInt().toString().padStart(2, '0')}/${depDate.substring(6).toInt().toString().padStart(2, '0')}"
        var duration = (arrH.toInt() * 60 + arrM.toInt()) - (depH.toInt() * 60 + depM.toInt())
        if (duration < 0) duration += 24 * 60

        val name = trainTypeName.take(3)
        var msg = "[$name $trainNo] $depDateStr $depH:$depM~$arrH:$arrM  $depName~$arrName"
        if (reservePossibleName.isNotEmpty()) {
            msg += "  특실 ${if (hasSpecialSeat()) "가능" else "매진"}"
            msg += ", 일반실 ${if (hasGeneralSeat()) "가능" else "매진"}"
            if (waitReserveFlag >= 0) {
                msg += ", 예약대기 ${if (hasGeneralWaitingList()) "가능" else "매진"}"
            }
        }
        msg += " (${duration}분)"
        return msg
    }

    companion object {
        fun fromJson(data: JSONObject): KorailTrain {
            val wrf = data.optString("h_wait_rsv_flg", "")
            return KorailTrain(
                trainType = data.optString("h_trn_clsf_cd", ""),
                trainTypeName = data.optString("h_trn_clsf_nm", ""),
                trainGroup = data.optString("h_trn_gp_cd", ""),
                trainNo = data.optString("h_trn_no", ""),
                delayTime = data.optString("h_expct_dlay_hr", ""),
                depName = data.optString("h_dpt_rs_stn_nm", ""),
                depCode = data.optString("h_dpt_rs_stn_cd", ""),
                depDate = data.optString("h_dpt_dt", ""),
                depTime = data.optString("h_dpt_tm", ""),
                arrName = data.optString("h_arv_rs_stn_nm", ""),
                arrCode = data.optString("h_arv_rs_stn_cd", ""),
                arrDate = data.optString("h_arv_dt", ""),
                arrTime = data.optString("h_arv_tm", ""),
                runDate = data.optString("h_run_dt", ""),
                reservePossible = data.optString("h_rsv_psb_flg", ""),
                reservePossibleName = data.optString("h_rsv_psb_nm", ""),
                specialSeat = data.optString("h_spe_rsv_cd", ""),
                generalSeat = data.optString("h_gen_rsv_cd", ""),
                waitReserveFlag = if (wrf.isNotEmpty()) wrf.toIntOrNull() ?: -1 else -1,
            )
        }
    }
}
