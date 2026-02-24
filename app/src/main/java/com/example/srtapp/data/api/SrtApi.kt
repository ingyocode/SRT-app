package com.example.srtapp.data.api

import com.example.srtapp.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class SrtApi(
    private val srtId: String,
    private val srtPw: String,
    private val verbose: Boolean = false,
) {
    companion object {
        private val EMAIL_REGEX = Regex("[^@]+@[^@]+\\.[^@]+")
        private val PHONE_REGEX = Regex("(\\d{3})-(\\d{3,4})-(\\d{4})")

        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; SM-S912N Build/AP3A.240905.015.A2; wv) AppleWebKit/537.36" +
                    "(KHTML, like Gecko) Version/4.0 Chrome/136.0.7103.125 Mobile Safari/537.36SRT-APP-Android V.2.0.38"

        private const val SRT_MOBILE = "https://app.srail.or.kr:443"

        private val API_ENDPOINTS = mapOf(
            "main" to "$SRT_MOBILE/main/main.do",
            "login" to "$SRT_MOBILE/apb/selectListApb01080_n.do",
            "logout" to "$SRT_MOBILE/login/loginOut.do",
            "search_schedule" to "$SRT_MOBILE/ara/selectListAra10007_n.do",
            "reserve" to "$SRT_MOBILE/arc/selectListArc05013_n.do",
            "tickets" to "$SRT_MOBILE/atc/selectListAtc14016_n.do",
            "ticket_info" to "$SRT_MOBILE/ard/selectListArd02019_n.do",
            "cancel" to "$SRT_MOBILE/ard/selectListArd02045_n.do",
            "standby_option" to "$SRT_MOBILE/ata/selectListAta01135_n.do",
            "payment" to "$SRT_MOBILE/ata/selectListAta09036_n.do",
            "reserve_info" to "$SRT_MOBILE/atc/getListAtc14087.do",
            "reserve_info_referer" to "$SRT_MOBILE/common/ATC/ATC0201L/view.do?pnrNo=",
            "refund" to "$SRT_MOBILE/atc/selectListAtc02063_n.do",
        )

        private val RESERVE_JOBID = mapOf(
            "PERSONAL" to "1101",
            "STANDBY" to "1102",
        )
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(InMemoryCookieJar())
        .build()

    private val netfunnel = SrtNetFunnelHelper(debug = verbose)

    var isLogin = false
        private set
    var membershipNumber: String? = null
        private set
    var membershipName: String? = null
        private set
    var phoneNumber: String? = null
        private set

    private fun log(msg: String) {
        if (verbose) println("[*] $msg")
    }

    private fun post(url: String, data: Map<String, String>, extraHeaders: Map<String, String> = emptyMap()): String {
        val formBody = FormBody.Builder()
        data.forEach { (k, v) -> formBody.add(k, v) }

        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .post(formBody.build())

        extraHeaders.forEach { (k, v) -> requestBuilder.header(k, v) }

        val response = client.newCall(requestBuilder.build()).execute()
        return response.body?.string() ?: throw SRTError("Empty response")
    }

    // ─── Login ───

    suspend fun login(): Boolean = withContext(Dispatchers.IO) {
        val loginType = when {
            EMAIL_REGEX.matches(srtId) -> "2"
            PHONE_REGEX.matches(srtId) -> "3"
            else -> "1"
        }
        val normalizedId = if (loginType == "3") srtId.replace("-", "") else srtId

        val data = mapOf(
            "auto" to "Y",
            "check" to "Y",
            "page" to "menu",
            "deviceKey" to "-",
            "customerYn" to "",
            "login_referer" to API_ENDPOINTS["main"]!!,
            "srchDvCd" to loginType,
            "srchDvNm" to normalizedId,
            "hmpgPwdCphd" to srtPw,
        )

        val text = post(API_ENDPOINTS["login"]!!, data)
        log(text)

        if ("존재하지않는 회원입니다" in text) throw SRTLoginError(JSONObject(text).optString("MSG", "Login failed"))
        if ("비밀번호 오류" in text) throw SRTLoginError(JSONObject(text).optString("MSG", "Login failed"))
        if ("Your IP Address Blocked" in text) throw SRTLoginError(text.trim())

        isLogin = true
        val userInfo = JSONObject(text).getJSONObject("userMap")
        membershipNumber = userInfo.getString("MB_CRD_NO")
        membershipName = userInfo.getString("CUST_NM")
        phoneNumber = userInfo.getString("MBL_PHONE")
        true
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        if (!isLogin) return@withContext
        post(API_ENDPOINTS["logout"]!!, emptyMap())
        isLogin = false
        membershipNumber = null
    }

    // ─── Search ───

    suspend fun searchTrain(
        dep: String,
        arr: String,
        date: String? = null,
        time: String? = null,
        timeLimit: String? = null,
        passengers: List<SrtPassenger>? = null,
        availableOnly: Boolean = true,
    ): List<SRTTrain> = withContext(Dispatchers.IO) {
        require(dep in SrtStations.STATION_CODE && arr in SrtStations.STATION_CODE) {
            "Invalid station: \"$dep\" or \"$arr\""
        }

        val now = Calendar.getInstance()
        val today = SimpleDateFormat("yyyyMMdd", Locale.KOREA).format(now.time)
        val resolvedDate = date ?: today

        require(resolvedDate >= today) { "Date cannot be before today" }

        val currentTime = SimpleDateFormat("HHmmss", Locale.KOREA).format(now.time)
        val resolvedTime = if (resolvedDate == today) {
            maxOf(time ?: "000000", currentTime)
        } else {
            time ?: "000000"
        }

        val pax = passengers ?: listOf(SrtPassenger(SrtPassengerType.ADULT, 1))
        val totalCount = pax.sumOf { it.count }

        val netfunnelKey = netfunnel.run()

        val data = mapOf(
            "chtnDvCd" to "1",
            "dptDt" to resolvedDate,
            "dptTm" to resolvedTime,
            "dptDt1" to resolvedDate,
            "dptTm1" to resolvedTime.substring(0, 2) + "0000",
            "dptRsStnCd" to SrtStations.STATION_CODE[dep]!!,
            "arvRsStnCd" to SrtStations.STATION_CODE[arr]!!,
            "stlbTrnClsfCd" to "05",
            "trnGpCd" to "109",
            "trnNo" to "",
            "psgNum" to totalCount.toString(),
            "seatAttCd" to "015",
            "arriveTime" to "N",
            "tkDptDt" to "",
            "tkDptTm" to "",
            "tkTrnNo" to "",
            "tkTripChgFlg" to "",
            "dlayTnumAplFlg" to "Y",
            "netfunnelKey" to netfunnelKey,
        )

        val text = post(API_ENDPOINTS["search_schedule"]!!, data)
        log(text)
        val parser = SRTResponseData(text)

        if (!parser.success()) throw SRTResponseError(parser.message())

        val allData = parser.getAll()
        val outDataSets = allData.getJSONObject("outDataSets")
        val dsOutput1 = outDataSets.getJSONArray("dsOutput1")

        val trains = mutableListOf<SRTTrain>()
        for (i in 0 until dsOutput1.length()) {
            val obj = dsOutput1.getJSONObject(i)
            if (obj.getString("stlbTrnClsfCd") == "17") {
                val train = SRTTrain.fromJson(obj)
                if ((!availableOnly || train.seatAvailable()) &&
                    (timeLimit == null || train.depTime <= timeLimit)
                ) {
                    trains.add(train)
                }
            }
        }
        trains
    }

    // ─── Reserve ───

    suspend fun reserve(
        train: SRTTrain,
        passengers: List<SrtPassenger>? = null,
        option: SeatOption = SeatOption.GENERAL_FIRST,
        windowSeat: Boolean? = null,
    ): SRTReservation = withContext(Dispatchers.IO) {
        if (!train.seatAvailable() && train.reserveWaitPossibleCode >= 0) {
            val reservation = reserveStandby(train, passengers, option)
            if (phoneNumber != null) {
                val agreeClassChange = option == SeatOption.SPECIAL_FIRST || option == SeatOption.GENERAL_FIRST
                reserveStandbyOptionSettings(reservation, isAgreeSMS = true, isAgreeClassChange = agreeClassChange, telNo = phoneNumber!!)
            }
            return@withContext reservation
        }
        reserveInternal(RESERVE_JOBID["PERSONAL"]!!, train, passengers, option, windowSeat = windowSeat)
    }

    suspend fun reserveStandby(
        train: SRTTrain,
        passengers: List<SrtPassenger>? = null,
        option: SeatOption = SeatOption.GENERAL_FIRST,
    ): SRTReservation = withContext(Dispatchers.IO) {
        val adjustedOption = when (option) {
            SeatOption.SPECIAL_FIRST -> SeatOption.SPECIAL_ONLY
            SeatOption.GENERAL_FIRST -> SeatOption.GENERAL_ONLY
            else -> option
        }
        reserveInternal(RESERVE_JOBID["STANDBY"]!!, train, passengers, adjustedOption, mblPhone = phoneNumber)
    }

    private fun reserveInternal(
        jobId: String,
        train: SRTTrain,
        passengers: List<SrtPassenger>? = null,
        option: SeatOption = SeatOption.GENERAL_FIRST,
        mblPhone: String? = null,
        windowSeat: Boolean? = null,
    ): SRTReservation {
        if (!isLogin) throw SRTNotLoggedInError()
        require(train.trainName == "SRT") { "Expected SRT train, got ${train.trainName}" }

        val pax = passengers ?: listOf(SrtPassenger(SrtPassengerType.ADULT, 1))

        val isSpecialSeat = when (option) {
            SeatOption.GENERAL_ONLY -> false
            SeatOption.SPECIAL_ONLY -> true
            SeatOption.GENERAL_FIRST -> !train.generalSeatAvailable()
            SeatOption.SPECIAL_FIRST -> train.specialSeatAvailable()
        }

        val data = mutableMapOf(
            "jobId" to jobId,
            "jrnyCnt" to "1",
            "jrnyTpCd" to "11",
            "jrnySqno1" to "001",
            "stndFlg" to "N",
            "trnGpCd1" to "300",
            "trnGpCd" to "109",
            "grpDv" to "0",
            "rtnDv" to "0",
            "stlbTrnClsfCd1" to train.trainCode,
            "dptRsStnCd1" to train.depStationCode,
            "dptRsStnCdNm1" to train.depStationName,
            "arvRsStnCd1" to train.arrStationCode,
            "arvRsStnCdNm1" to train.arrStationName,
            "dptDt1" to train.depDate,
            "dptTm1" to train.depTime,
            "arvTm1" to train.arrTime,
            "trnNo1" to String.format("%05d", train.trainNumber.toInt()),
            "runDt1" to train.depDate,
            "dptStnConsOrdr1" to train.depStationConstitutionOrder,
            "arvStnConsOrdr1" to train.arrStationConstitutionOrder,
            "dptStnRunOrdr1" to train.depStationRunOrder,
            "arvStnRunOrdr1" to train.arrStationRunOrder,
            "mblPhone" to (mblPhone ?: ""),
            "netfunnelKey" to netfunnel.run(),
        )

        if (jobId == RESERVE_JOBID["PERSONAL"]) {
            data["reserveType"] = "11"
        }

        data.putAll(SrtPassengerHelper.getPassengerDict(pax, specialSeat = isSpecialSeat, windowSeat = windowSeat))

        val text = post(API_ENDPOINTS["reserve"]!!, data)
        log(text)
        val parser = SRTResponseData(text)

        if (!parser.success()) throw SRTResponseError(parser.message())

        val reservationNumber = parser.getAll()
            .getJSONArray("reservListMap")
            .getJSONObject(0)
            .getString("pnrNo")

        val reservations = getReservationsSync()
        return reservations.find { it.reservationNumber == reservationNumber }
            ?: throw SRTError("Ticket not found: check reservation status")
    }

    // ─── Standby Options ───

    private fun reserveStandbyOptionSettings(
        reservation: SRTReservation,
        isAgreeSMS: Boolean,
        isAgreeClassChange: Boolean,
        telNo: String,
    ) {
        if (!isLogin) throw SRTNotLoggedInError()

        val data = mapOf(
            "pnrNo" to reservation.reservationNumber,
            "psrmClChgFlg" to if (isAgreeClassChange) "Y" else "N",
            "smsSndFlg" to if (isAgreeSMS) "Y" else "N",
            "telNo" to if (isAgreeSMS) telNo else "",
        )
        post(API_ENDPOINTS["standby_option"]!!, data)
    }

    // ─── Get Reservations ───

    suspend fun getReservations(paidOnly: Boolean = false): List<SRTReservation> = withContext(Dispatchers.IO) {
        getReservationsSync(paidOnly)
    }

    private fun getReservationsSync(paidOnly: Boolean = false): List<SRTReservation> {
        if (!isLogin) throw SRTNotLoggedInError()

        val text = post(API_ENDPOINTS["tickets"]!!, mapOf("pageNo" to "0"))
        log(text)
        val parser = SRTResponseData(text)

        if (!parser.success()) throw SRTResponseError(parser.message())

        val allData = parser.getAll()
        val trainList = allData.getJSONArray("trainListMap")
        val payList = allData.getJSONArray("payListMap")

        val reservations = mutableListOf<SRTReservation>()
        for (i in 0 until trainList.length()) {
            val train = trainList.getJSONObject(i)
            val pay = payList.getJSONObject(i)

            if (paidOnly && pay.optString("stlFlg", "N") == "N") continue

            val pnrNo = train.getString("pnrNo")
            val tickets = getTicketInfoSync(pnrNo)
            reservations.add(SRTReservation.fromJson(train, pay, tickets))
        }
        return reservations
    }

    // ─── Ticket Info ───

    suspend fun getTicketInfo(reservationNumber: String): List<SRTTicket> = withContext(Dispatchers.IO) {
        getTicketInfoSync(reservationNumber)
    }

    private fun getTicketInfoSync(reservationNumber: String): List<SRTTicket> {
        if (!isLogin) throw SRTNotLoggedInError()

        val text = post(API_ENDPOINTS["ticket_info"]!!, mapOf("pnrNo" to reservationNumber, "jrnySqno" to "1"))
        log(text)
        val parser = SRTResponseData(text)

        if (!parser.success()) throw SRTResponseError(parser.message())

        val trainList = parser.getAll().getJSONArray("trainListMap")
        return (0 until trainList.length()).map { SRTTicket.fromJson(trainList.getJSONObject(it)) }
    }

    // ─── Cancel ───

    suspend fun cancel(reservationNumber: String): Boolean = withContext(Dispatchers.IO) {
        if (!isLogin) throw SRTNotLoggedInError()

        val data = mapOf(
            "pnrNo" to reservationNumber,
            "jrnyCnt" to "1",
            "rsvChgTno" to "0",
        )

        val text = post(API_ENDPOINTS["cancel"]!!, data)
        log(text)
        val parser = SRTResponseData(text)

        if (!parser.success()) throw SRTResponseError(parser.message())
        true
    }

    // ─── Pay ───

    suspend fun payWithCard(
        reservation: SRTReservation,
        number: String,
        password: String,
        validationNumber: String,
        expireDate: String,
        installment: Int = 0,
        cardType: String = "J",
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isLogin) throw SRTNotLoggedInError()

        val data = mapOf(
            "stlDmnDt" to SimpleDateFormat("yyyyMMdd", Locale.KOREA).format(Date()),
            "mbCrdNo" to (membershipNumber ?: ""),
            "stlMnsSqno1" to "1",
            "ststlGridcnt" to "1",
            "totNewStlAmt" to reservation.totalCost.toString(),
            "athnDvCd1" to cardType,
            "vanPwd1" to password,
            "crdVlidTrm1" to expireDate,
            "stlMnsCd1" to "02",
            "rsvChgTno" to "0",
            "chgMcs" to "0",
            "ismtMnthNum1" to installment.toString(),
            "ctlDvCd" to "3102",
            "cgPsId" to "korail",
            "pnrNo" to reservation.reservationNumber,
            "totPrnb" to reservation.seatCount.toString(),
            "mnsStlAmt1" to reservation.totalCost.toString(),
            "crdInpWayCd1" to "@",
            "athnVal1" to validationNumber,
            "stlCrCrdNo1" to number,
            "jrnyCnt" to "1",
            "strJobId" to "3102",
            "inrecmnsGridcnt" to "1",
            "dptTm" to reservation.depTime,
            "arvTm" to reservation.arrTime,
            "dptStnConsOrdr2" to "000000",
            "arvStnConsOrdr2" to "000000",
            "trnGpCd" to "300",
            "pageNo" to "-",
            "rowCnt" to "-",
            "pageUrl" to "",
        )

        val text = post(API_ENDPOINTS["payment"]!!, data)
        log(text)
        val response = JSONObject(text)
        val dsOutput0 = response.getJSONObject("outDataSets").getJSONArray("dsOutput0").getJSONObject(0)

        if (dsOutput0.getString("strResult") == "FAIL") {
            throw SRTResponseError(dsOutput0.getString("msgTxt"))
        }
        true
    }

    // ─── Refund ───

    suspend fun refund(reservation: SRTReservation): Boolean = withContext(Dispatchers.IO) {
        val info = reserveInfo(reservation)

        val data = mapOf(
            "pnr_no" to info.optString("pnrNo"),
            "cnc_dmn_cont" to "승차권 환불로 취소",
            "saleDt" to info.optString("ogtkSaleDt"),
            "saleWctNo" to info.optString("ogtkSaleWctNo"),
            "saleSqno" to info.optString("ogtkSaleSqno"),
            "tkRetPwd" to info.optString("ogtkRetPwd"),
            "psgNm" to info.optString("buyPsNm"),
        )

        val text = post(API_ENDPOINTS["refund"]!!, data)
        log(text)
        val parser = SRTResponseData(text)

        if (!parser.success()) throw SRTResponseError(parser.message())
        true
    }

    private fun reserveInfo(reservation: SRTReservation): JSONObject {
        val referer = API_ENDPOINTS["reserve_info_referer"]!! + reservation.reservationNumber
        val text = post(API_ENDPOINTS["reserve_info"]!!, emptyMap(), mapOf("Referer" to referer))
        log(text)
        val response = JSONObject(text)
        if (response.optString("ErrorCode") == "0" && response.optString("ErrorMsg") == "") {
            return response.getJSONObject("outDataSets").getJSONArray("dsOutput1").getJSONObject(0)
        }
        throw SRTResponseError(response.optString("ErrorMsg", "Unknown error"))
    }

    fun clear() {
        log("Clearing the netfunnel key")
        netfunnel.clear()
    }
}

// ─── Response parser ───

class SRTResponseData(response: String) {
    private val json = JSONObject(response)
    private val status: JSONObject

    init {
        status = parse()
    }

    private fun parse(): JSONObject {
        if (json.has("resultMap")) {
            return json.getJSONArray("resultMap").getJSONObject(0)
        }
        if (json.has("ErrorCode") && json.has("ErrorMsg")) {
            throw SRTResponseError("[${json.getString("ErrorCode")}]: ${json.getString("ErrorMsg")}")
        }
        throw SRTError("Unexpected case [$json]")
    }

    fun success(): Boolean {
        val result = status.optString("strResult", "")
        return when (result) {
            "SUCC" -> true
            "FAIL" -> false
            "" -> throw SRTResponseError("Response status is not given")
            else -> throw SRTResponseError("Undefined result status \"$result\"")
        }
    }

    fun message(): String = status.optString("msgTxt", "")

    fun getAll(): JSONObject = json
}

// ─── SRT Errors ───

open class SRTError(val msg: String) : Exception(msg)
class SRTLoginError(msg: String) : SRTError(msg)
class SRTResponseError(msg: String) : SRTError(msg)
class SRTDuplicateError(msg: String) : SRTResponseError(msg)
class SRTNotLoggedInError : SRTError("Not logged in")

// ─── Cookie Jar ───

class InMemoryCookieJar : CookieJar {
    private val cookieStore = mutableMapOf<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<Cookie>) {
        cookieStore.getOrPut(url.host) { mutableListOf() }.apply {
            cookies.forEach { newCookie ->
                removeAll { it.name == newCookie.name }
                add(newCookie)
            }
        }
    }

    override fun loadForRequest(url: okhttp3.HttpUrl): List<Cookie> {
        return cookieStore[url.host] ?: emptyList()
    }
}
