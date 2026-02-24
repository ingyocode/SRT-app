package com.example.srtapp.data.api

import com.example.srtapp.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import java.util.*
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class KorailApi(
    private val korailId: String,
    private val korailPw: String,
    private val verbose: Boolean = false,
) {
    companion object {
        private val EMAIL_REGEX = Regex("[^@]+@[^@]+\\.[^@]+")
        private val PHONE_REGEX = Regex("(\\d{3})-(\\d{3,4})-(\\d{4})")

        private const val USER_AGENT = "Dalvik/2.1.0 (Linux; U; Android 14; SM-S912N Build/UP1A.231005.007)"

        private const val KORAIL_MOBILE = "https://smart.letskorail.com:443/classes/com.korail.mobile"

        private val API_ENDPOINTS = mapOf(
            "login" to "$KORAIL_MOBILE.login.Login",
            "logout" to "$KORAIL_MOBILE.common.logout",
            "search_schedule" to "$KORAIL_MOBILE.seatMovie.ScheduleView",
            "reserve" to "$KORAIL_MOBILE.certification.TicketReservation",
            "cancel" to "$KORAIL_MOBILE.reservationCancel.ReservationCancelChk",
            "myticketseat" to "$KORAIL_MOBILE.refunds.SelTicketInfo",
            "myticketlist" to "$KORAIL_MOBILE.myTicket.MyTicketList",
            "myreservationview" to "$KORAIL_MOBILE.reservation.ReservationView",
            "myreservationlist" to "$KORAIL_MOBILE.certification.ReservationList",
            "pay" to "$KORAIL_MOBILE.payment.ReservationPayment",
            "refund" to "$KORAIL_MOBILE.refunds.RefundsRequest",
            "code" to "$KORAIL_MOBILE.common.code.do",
        )

        private const val DEVICE = "AD"
        private const val VERSION = "240531001"
        private const val DEFAULT_KEY = "korail1234567890"
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(InMemoryCookieJar())
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .header("User-Agent", USER_AGENT)
                .header("Host", "smart.letskorail.com")
                .header("Connection", "Keep-Alive")
                .header("Accept-Encoding", "gzip")
                .build()
            chain.proceed(request)
        }
        .build()

    private var key: String = DEFAULT_KEY
    private var idx: String? = null

    var isLogin = false
        private set
    var membershipNumber: String? = null
        private set
    var name: String? = null
        private set
    var email: String? = null
        private set
    var phoneNumber: String? = null
        private set

    private fun log(msg: String) {
        if (verbose) println("[*] $msg")
    }

    private fun postForm(url: String, data: Map<String, String>): String {
        val formBody = FormBody.Builder()
        data.forEach { (k, v) -> formBody.add(k, v) }

        val request = Request.Builder()
            .url(url)
            .post(formBody.build())
            .build()

        val response = client.newCall(request).execute()
        return response.body?.string() ?: throw KorailError("Empty response")
    }

    private fun getUrl(url: String, params: Map<String, String>): String {
        val urlBuilder = url.toHttpUrl().newBuilder()
        params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .get()
            .build()

        val response = client.newCall(request).execute()
        return response.body?.string() ?: throw KorailError("Empty response")
    }

    // ─── AES Encryption ───

    private fun encPassword(password: String): String {
        val data = mapOf("code" to "app.login.cphd")
        val text = postForm(API_ENDPOINTS["code"]!!, data)
        val j = JSONObject(text)

        if (j.optString("strResult") == "SUCC" && j.has("app.login.cphd")) {
            val cphd = j.getJSONObject("app.login.cphd")
            idx = cphd.getString("idx")
            val keyStr = cphd.getString("key")
            val encryptKey = keyStr.toByteArray(Charsets.UTF_8)
            val iv = keyStr.substring(0, 16).toByteArray(Charsets.UTF_8)

            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(encryptKey, "AES"), IvParameterSpec(iv))
            val encrypted = cipher.doFinal(password.toByteArray(Charsets.UTF_8))

            val firstEncode = Base64.getEncoder().encodeToString(encrypted)
            return Base64.getEncoder().encodeToString(firstEncode.toByteArray(Charsets.UTF_8))
        }
        throw KorailError("Failed to get encryption key")
    }

    // ─── Login ───

    suspend fun login(): Boolean = withContext(Dispatchers.IO) {
        val txtInputFlg = when {
            EMAIL_REGEX.matches(korailId) -> "5"
            PHONE_REGEX.matches(korailId) -> "4"
            else -> "2"
        }

        val encPw = encPassword(korailPw)

        val data = mapOf(
            "Device" to DEVICE,
            "Version" to VERSION,
            "Key" to key,
            "txtMemberNo" to korailId,
            "txtPwd" to encPw,
            "txtInputFlg" to txtInputFlg,
            "idx" to (idx ?: ""),
        )

        val text = postForm(API_ENDPOINTS["login"]!!, data)
        log(text)
        val j = JSONObject(text)

        if (j.optString("strResult") == "SUCC" && j.has("strMbCrdNo")) {
            membershipNumber = j.getString("strMbCrdNo")
            name = j.getString("strCustNm")
            email = j.getString("strEmailAdr")
            phoneNumber = j.getString("strCpNo")
            isLogin = true
            return@withContext true
        }
        isLogin = false
        false
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        getUrl(API_ENDPOINTS["logout"]!!, emptyMap())
        isLogin = false
    }

    // ─── Result Check ───

    private fun resultCheck(j: JSONObject) {
        if (j.optString("strResult") == "FAIL") {
            val code = j.optString("h_msg_cd", "")
            val msg = j.optString("h_msg_txt", "")

            if (code in setOf("P058")) throw NeedToLoginError(code)
            if (code in setOf("P100", "WRG000000", "WRD000061", "WRT300005")) throw NoResultsError(code)
            if (code in setOf("IRT010110", "ERR211161")) throw SoldOutError(code)
            throw KorailError(msg, code)
        }
    }

    // ─── Search ───

    suspend fun searchTrain(
        dep: String,
        arr: String,
        date: String? = null,
        time: String? = null,
        trainType: String = KtxTrainType.ALL,
        passengers: List<KtxPassenger>? = null,
        includeNoSeats: Boolean = false,
        includeWaitingList: Boolean = false,
    ): List<KorailTrain> = withContext(Dispatchers.IO) {
        val now = Calendar.getInstance()
        val resolvedDate = date ?: String.format("%04d%02d%02d", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH))
        val resolvedTime = time ?: String.format("%02d%02d%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), now.get(Calendar.SECOND))

        val pax = passengers ?: listOf(KtxPassenger(KtxPassengerType.ADULT, 1))

        val counts = mapOf(
            "adult" to pax.filter { it.type == KtxPassengerType.ADULT }.sumOf { it.count },
            "child" to pax.filter { it.type == KtxPassengerType.CHILD }.sumOf { it.count },
            "senior" to pax.filter { it.type == KtxPassengerType.SENIOR }.sumOf { it.count },
            "disability1to3" to pax.filter { it.type == KtxPassengerType.DISABILITY_1_3 }.sumOf { it.count },
            "disability4to6" to pax.filter { it.type == KtxPassengerType.DISABILITY_4_6 }.sumOf { it.count },
        )

        val data = mapOf(
            "Device" to DEVICE,
            "Version" to VERSION,
            "Sid" to "",
            "txtMenuId" to "11",
            "radJobId" to "1",
            "selGoTrain" to trainType,
            "txtTrnGpCd" to trainType,
            "txtGoStart" to dep,
            "txtGoEnd" to arr,
            "txtGoAbrdDt" to resolvedDate,
            "txtGoHour" to resolvedTime,
            "txtPsgFlg_1" to counts["adult"].toString(),
            "txtPsgFlg_2" to counts["child"].toString(),
            "txtPsgFlg_3" to counts["senior"].toString(),
            "txtPsgFlg_4" to counts["disability1to3"].toString(),
            "txtPsgFlg_5" to counts["disability4to6"].toString(),
            "txtSeatAttCd_2" to "000",
            "txtSeatAttCd_3" to "000",
            "txtSeatAttCd_4" to "015",
            "ebizCrossCheck" to "N",
            "srtCheckYn" to "N",
            "rtYn" to "N",
            "adjStnScdlOfrFlg" to "N",
            "mbCrdNo" to (membershipNumber ?: ""),
        )

        val text = getUrl(API_ENDPOINTS["search_schedule"]!!, data)
        log(text)
        val j = JSONObject(text)
        resultCheck(j)

        val trnInfos = j.optJSONObject("trn_infos")?.optJSONArray("trn_info") ?: throw NoResultsError()

        val allTrains = (0 until trnInfos.length()).map { KorailTrain.fromJson(trnInfos.getJSONObject(it)) }

        val trains = allTrains.filter { train ->
            train.hasSeat() ||
                    (includeNoSeats && !train.hasSeat()) ||
                    (includeWaitingList && train.hasWaitingList())
        }

        if (trains.isEmpty()) throw NoResultsError()
        trains
    }

    // ─── Reserve ───

    suspend fun reserve(
        train: KorailTrain,
        passengers: List<KtxPassenger>? = null,
        option: SeatOption = SeatOption.GENERAL_FIRST,
    ): KorailReservation = withContext(Dispatchers.IO) {
        val reservingSeat = train.hasSeat() || train.waitReserveFlag < 0
        val isSpecialSeat = if (reservingSeat) {
            when (option) {
                SeatOption.GENERAL_ONLY -> false
                SeatOption.SPECIAL_ONLY -> true
                SeatOption.GENERAL_FIRST -> !train.hasGeneralSeat()
                SeatOption.SPECIAL_FIRST -> train.hasSpecialSeat()
            }
        } else {
            when (option) {
                SeatOption.GENERAL_ONLY, SeatOption.GENERAL_FIRST -> false
                SeatOption.SPECIAL_ONLY, SeatOption.SPECIAL_FIRST -> true
            }
        }

        val pax = passengers ?: listOf(KtxPassenger(KtxPassengerType.ADULT, 1))
        val cnt = pax.sumOf { it.count }

        val data = mutableMapOf(
            "Device" to DEVICE,
            "Version" to VERSION,
            "Key" to key,
            "txtMenuId" to "11",
            "txtJobId" to if (reservingSeat) "1101" else "1102",
            "txtGdNo" to "",
            "hidFreeFlg" to "N",
            "txtTotPsgCnt" to cnt.toString(),
            "txtSeatAttCd1" to "000",
            "txtSeatAttCd2" to "000",
            "txtSeatAttCd3" to "000",
            "txtSeatAttCd4" to "015",
            "txtSeatAttCd5" to "000",
            "txtStndFlg" to "N",
            "txtSrcarCnt" to "0",
            "txtJrnyCnt" to "1",
            "txtJrnySqno1" to "001",
            "txtJrnyTpCd1" to "11",
            "txtDptDt1" to train.depDate,
            "txtDptRsStnCd1" to train.depCode,
            "txtDptTm1" to train.depTime,
            "txtArvRsStnCd1" to train.arrCode,
            "txtTrnNo1" to train.trainNo,
            "txtRunDt1" to train.runDate,
            "txtTrnClsfCd1" to train.trainType,
            "txtTrnGpCd1" to train.trainGroup,
            "txtPsrmClCd1" to if (isSpecialSeat) "2" else "1",
            "txtChgFlg1" to "",
            "txtJrnySqno2" to "",
            "txtJrnyTpCd2" to "",
            "txtDptDt2" to "",
            "txtDptRsStnCd2" to "",
            "txtDptTm2" to "",
            "txtArvRsStnCd2" to "",
            "txtTrnNo2" to "",
            "txtRunDt2" to "",
            "txtTrnClsfCd2" to "",
            "txtPsrmClCd2" to "",
            "txtChgFlg2" to "",
        )

        pax.forEachIndexed { index, passenger ->
            data.putAll(passenger.getDict(index + 1))
        }

        val text = getUrl(API_ENDPOINTS["reserve"]!!, data)
        log(text)
        val j = JSONObject(text)
        resultCheck(j)

        val rsvId = j.optString("h_pnr_no")
        getReservationsSync(rsvId)
            ?: throw SoldOutError()
    }

    // ─── Reservations ───

    suspend fun getReservations(): List<KorailReservation> = withContext(Dispatchers.IO) {
        getReservationsListSync()
    }

    private fun getReservationsSync(rsvId: String): KorailReservation? {
        val data = mapOf("Device" to DEVICE, "Version" to VERSION, "Key" to key)
        val text = getUrl(API_ENDPOINTS["myreservationview"]!!, data)
        log(text)
        val j = JSONObject(text)

        return try {
            resultCheck(j)
            val jrnyInfos = j.optJSONObject("jrny_infos")?.optJSONArray("jrny_info") ?: return null

            for (i in 0 until jrnyInfos.length()) {
                val info = jrnyInfos.getJSONObject(i)
                val trainInfos = info.optJSONObject("train_infos")?.optJSONArray("train_info") ?: continue
                for (ti in 0 until trainInfos.length()) {
                    val tinfo = trainInfos.getJSONObject(ti)
                    val pnrNo = tinfo.optString("h_pnr_no", "")
                    val ticketResult = getTicketInfoSync(pnrNo)
                    if (pnrNo == rsvId) {
                        return KorailReservation.fromJson(tinfo, ticketResult.first, ticketResult.second)
                    }
                }
            }
            null
        } catch (_: NoResultsError) {
            null
        }
    }

    private fun getReservationsListSync(): List<KorailReservation> {
        val data = mapOf("Device" to DEVICE, "Version" to VERSION, "Key" to key)
        val text = getUrl(API_ENDPOINTS["myreservationview"]!!, data)
        log(text)
        val j = JSONObject(text)

        return try {
            resultCheck(j)
            val jrnyInfos = j.optJSONObject("jrny_infos")?.optJSONArray("jrny_info") ?: return emptyList()

            val reserves = mutableListOf<KorailReservation>()
            for (i in 0 until jrnyInfos.length()) {
                val info = jrnyInfos.getJSONObject(i)
                val trainInfos = info.optJSONObject("train_infos")?.optJSONArray("train_info") ?: continue
                for (ti in 0 until trainInfos.length()) {
                    val tinfo = trainInfos.getJSONObject(ti)
                    val pnrNo = tinfo.optString("h_pnr_no", "")
                    val ticketResult = getTicketInfoSync(pnrNo)
                    reserves.add(KorailReservation.fromJson(tinfo, ticketResult.first, ticketResult.second))
                }
            }
            reserves
        } catch (_: NoResultsError) {
            emptyList()
        }
    }

    // ─── Ticket Info ───

    private fun getTicketInfoSync(rsvId: String): Pair<List<KorailSeat>, String> {
        val data = mapOf(
            "Device" to DEVICE,
            "Version" to VERSION,
            "Key" to key,
            "hidPnrNo" to rsvId,
        )
        val text = getUrl(API_ENDPOINTS["myreservationlist"]!!, data)
        log(text)
        val j = JSONObject(text)

        return try {
            resultCheck(j)
            val wctNo = j.optString("h_wct_no", "")
            val jrnyInfos = j.optJSONObject("jrny_infos")?.optJSONArray("jrny_info")
            if (jrnyInfos != null && jrnyInfos.length() > 0) {
                val seatInfos = jrnyInfos.getJSONObject(0)
                    .optJSONObject("seat_infos")?.optJSONArray("seat_info")
                if (seatInfos != null) {
                    val seats = (0 until seatInfos.length()).map { KorailSeat.fromJson(seatInfos.getJSONObject(it)) }
                    return Pair(seats, wctNo)
                }
            }
            Pair(emptyList(), wctNo)
        } catch (_: NoResultsError) {
            Pair(emptyList(), "")
        }
    }

    // ─── Tickets (paid) ───

    suspend fun getTickets(): List<KorailTicket> = withContext(Dispatchers.IO) {
        val data = mapOf(
            "Device" to DEVICE,
            "Version" to VERSION,
            "Key" to key,
            "txtDeviceId" to "",
            "txtIndex" to "1",
            "h_page_no" to "1",
            "h_abrd_dt_from" to "",
            "h_abrd_dt_to" to "",
            "hiduserYn" to "Y",
        )

        val text = getUrl(API_ENDPOINTS["myticketlist"]!!, data)
        log(text)
        val j = JSONObject(text)

        try {
            resultCheck(j)
            val reservationList = j.optJSONArray("reservation_list") ?: return@withContext emptyList()
            (0 until reservationList.length()).map { KorailTicket.fromJson(reservationList.getJSONObject(it)) }
        } catch (_: NoResultsError) {
            emptyList()
        }
    }

    // ─── Pay ───

    suspend fun payWithCard(
        reservation: KorailReservation,
        cardNumber: String,
        cardPassword: String,
        birthday: String,
        cardExpire: String,
        installment: Int = 0,
        cardType: String = "J",
    ): Boolean = withContext(Dispatchers.IO) {
        val data = mapOf(
            "Device" to DEVICE,
            "Version" to VERSION,
            "Key" to key,
            "hidPnrNo" to reservation.rsvId,
            "hidWctNo" to reservation.wctNo,
            "hidTmpJobSqno1" to "000000",
            "hidTmpJobSqno2" to "000000",
            "hidRsvChgNo" to "000",
            "hidInrecmnsGridcnt" to "1",
            "hidStlMnsSqno1" to "1",
            "hidStlMnsCd1" to "02",
            "hidMnsStlAmt1" to reservation.price.toString(),
            "hidCrdInpWayCd1" to "@",
            "hidStlCrCrdNo1" to cardNumber,
            "hidVanPwd1" to cardPassword,
            "hidCrdVlidTrm1" to cardExpire,
            "hidIsmtMnthNum1" to installment.toString(),
            "hidAthnDvCd1" to cardType,
            "hidAthnVal1" to birthday,
            "hiduserYn" to "Y",
        )

        val text = postForm(API_ENDPOINTS["pay"]!!, data)
        log(text)
        val j = JSONObject(text)
        resultCheck(j)
        true
    }

    // ─── Cancel ───

    suspend fun cancel(reservation: KorailReservation): Boolean = withContext(Dispatchers.IO) {
        val data = mapOf(
            "Device" to DEVICE,
            "Version" to VERSION,
            "Key" to key,
            "txtPnrNo" to reservation.rsvId,
            "txtJrnySqno" to reservation.journeyNo,
            "txtJrnyCnt" to reservation.journeyCnt,
            "hidRsvChgNo" to reservation.rsvChgNo,
        )

        val text = postForm(API_ENDPOINTS["cancel"]!!, data)
        log(text)
        val j = JSONObject(text)
        resultCheck(j)
        true
    }

    // ─── Refund ───

    suspend fun refund(ticket: KorailTicket): Boolean = withContext(Dispatchers.IO) {
        val data = mapOf(
            "Device" to DEVICE,
            "Version" to VERSION,
            "Key" to key,
            "txtPrnNo" to ticket.pnrNo,
            "h_orgtk_sale_dt" to ticket.saleInfo2,
            "h_orgtk_sale_wct_no" to ticket.saleInfo1,
            "h_orgtk_sale_sqno" to ticket.saleInfo3,
            "h_orgtk_ret_pwd" to ticket.saleInfo4,
            "h_mlg_stl" to "N",
            "tk_ret_tms_dv_cd" to "21",
            "trnNo" to ticket.trainNo,
            "pbpAcepTgtFlg" to "N",
            "latitude" to "",
            "longitude" to "",
        )

        val text = postForm(API_ENDPOINTS["refund"]!!, data)
        log(text)
        val j = JSONObject(text)
        resultCheck(j)
        true
    }
}

// ─── Korail Errors ───

open class KorailError(val msg: String, val code: String? = null) : Exception("$msg ($code)")
class NeedToLoginError(code: String? = null) : KorailError("Need to Login", code)
class NoResultsError(code: String? = null) : KorailError("No Results", code)
class SoldOutError(code: String? = null) : KorailError("Sold out", code)
