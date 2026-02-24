package com.example.srtapp.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

// ─── SRT NetFunnel ───

class SrtNetFunnelHelper(private val debug: Boolean = false) {
    companion object {
        private const val WAIT_STATUS_PASS = "200"
        private const val WAIT_STATUS_FAIL = "201"
        private const val ALREADY_COMPLETED = "502"

        private val OP_CODE = mapOf(
            "getTidchkEnter" to "5101",
            "chkEnter" to "5002",
            "setComplete" to "5004",
        )

        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; SM-S912N Build/AP3A.240905.015.A2; wv) AppleWebKit/537.36" +
                    "(KHTML, like Gecko) Version/4.0 Chrome/136.0.7103.125 Mobile Safari/537.36SRT-APP-Android V.2.0.38"
    }

    private val client: OkHttpClient = createUnsafeClient()
    private var cachedKey: String? = null
    private var lastFetchTime: Long = 0
    private val cacheTtl: Long = 48_000 // 48 seconds in ms

    suspend fun run(): String = withContext(Dispatchers.IO) {
        val currentTime = System.currentTimeMillis()
        if (isCacheValid(currentTime)) {
            return@withContext cachedKey!!
        }

        try {
            var (status, key, nwait, ip) = start()
            cachedKey = key
            lastFetchTime = currentTime

            while (status == WAIT_STATUS_FAIL) {
                delay(1000)
                val result = check(ip)
                status = result.status
                cachedKey = result.key
                nwait = result.nwait
                ip = result.ip
            }

            val completeResult = complete(ip)
            if (completeResult.status == WAIT_STATUS_PASS || completeResult.status == ALREADY_COMPLETED) {
                return@withContext cachedKey!!
            }

            clear()
            throw SrtNetFunnelError("Failed to complete NetFunnel")
        } catch (ex: SrtNetFunnelError) {
            clear()
            throw ex
        } catch (ex: Exception) {
            clear()
            throw SrtNetFunnelError(ex.message ?: "Unknown error")
        }
    }

    fun clear() {
        cachedKey = null
        lastFetchTime = 0
    }

    private fun start(): NetFunnelResult = makeRequest("getTidchkEnter")
    private fun check(ip: String?): NetFunnelResult = makeRequest("chkEnter", ip)
    private fun complete(ip: String?): NetFunnelResult = makeRequest("setComplete", ip)

    private fun makeRequest(opcode: String, ip: String? = null): NetFunnelResult {
        val host = ip ?: "nf.letskorail.com"
        val urlBuilder = "https://$host/ts.wseq".toHttpUrl().newBuilder()

        val params = buildParams(OP_CODE[opcode]!!)
        params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("Host", "nf.letskorail.com")
            .header("Connection", "keep-alive")
            .header("User-Agent", USER_AGENT)
            .header("Accept", "*/*")
            .header("X-Requested-With", "kr.co.srail.newapp")
            .header("Referer", "https://app.srail.or.kr/")
            .get()
            .build()

        val response = client.newCall(request).execute()
        val body = response.body?.string() ?: throw SrtNetFunnelError("Empty response")
        if (debug) println(body)

        val parsed = parse(body)
        return NetFunnelResult(
            status = parsed["status"] ?: "",
            key = parsed["key"],
            nwait = parsed["nwait"],
            ip = parsed["ip"],
        )
    }

    private fun buildParams(opcode: String): Map<String, String> {
        val params = mutableMapOf(
            "opcode" to opcode,
            "nfid" to "0",
            "prefix" to "NetFunnel.gRtype=$opcode;",
            "js" to "true",
            System.currentTimeMillis().toString() to "",
        )

        when {
            opcode == OP_CODE["getTidchkEnter"] || opcode == OP_CODE["chkEnter"] -> {
                params["sid"] = "service_1"
                params["aid"] = "act_10"
                if (opcode == OP_CODE["chkEnter"]) {
                    params["key"] = cachedKey ?: ""
                    params["ttl"] = "1"
                }
            }
            opcode == OP_CODE["setComplete"] -> {
                params["key"] = cachedKey ?: ""
            }
        }
        return params
    }

    private fun parse(response: String): Map<String, String> {
        val regex = Regex("NetFunnel\\.gControl\\.result='([^']+)'")
        val match = regex.find(response) ?: throw SrtNetFunnelError("Failed to parse NetFunnel response")

        val parts = match.groupValues[1].split(":", limit = 3)
        if (parts.size < 3) throw SrtNetFunnelError("Failed to parse NetFunnel response")

        val paramsStr = parts[2]
        val params = mutableMapOf<String, String>()
        paramsStr.split("&").forEach { param ->
            val kv = param.split("=", limit = 2)
            if (kv.size == 2) params[kv[0]] = kv[1]
        }
        params["code"] = parts[0]
        params["status"] = parts[1]
        return params
    }

    private fun isCacheValid(currentTime: Long): Boolean {
        return cachedKey != null && (currentTime - lastFetchTime) < cacheTtl
    }
}

// ─── KTX NetFunnel ───

class KtxNetFunnelHelper {
    companion object {
        private const val NETFUNNEL_URL = "http://nf.letskorail.com/ts.wseq"
        private const val WAIT_STATUS_PASS = "200"
        private const val WAIT_STATUS_FAIL = "201"
        private const val ALREADY_COMPLETED = "502"

        private val OP_CODE = mapOf(
            "getTidchkEnter" to "5101",
            "chkEnter" to "5002",
            "setComplete" to "5004",
        )
    }

    private val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Host", "nf.letskorail.com")
                .header("Connection", "Keep-Alive")
                .header("User-Agent", "Apache-HttpClient/UNAVAILABLE (java 1.4)")
                .build()
            chain.proceed(request)
        }
        .build()

    private var cachedKey: String? = null
    private var lastFetchTime: Long = 0
    private val cacheTtl: Long = 50_000

    suspend fun run(): String = withContext(Dispatchers.IO) {
        val currentTime = System.currentTimeMillis()
        if (isCacheValid(currentTime)) {
            return@withContext cachedKey!!
        }

        try {
            var (status, key, nwait) = start()
            cachedKey = key
            lastFetchTime = currentTime

            while (status == WAIT_STATUS_FAIL) {
                delay(1000)
                val result = check()
                status = result.first
                cachedKey = result.second
                nwait = result.third
            }

            val (completeStatus, _, _) = complete()
            if (completeStatus == WAIT_STATUS_PASS || completeStatus == ALREADY_COMPLETED) {
                return@withContext cachedKey!!
            }

            clear()
            throw KtxNetFunnelError("Failed to complete NetFunnel")
        } catch (ex: KtxNetFunnelError) {
            clear()
            throw ex
        } catch (ex: Exception) {
            clear()
            throw KtxNetFunnelError(ex.message ?: "Unknown error")
        }
    }

    fun clear() {
        cachedKey = null
        lastFetchTime = 0
    }

    private fun start(): Triple<String, String?, String?> = makeRequest("getTidchkEnter")
    private fun check(): Triple<String, String?, String?> = makeRequest("chkEnter")
    private fun complete(): Triple<String, String?, String?> = makeRequest("setComplete")

    private fun makeRequest(opcode: String): Triple<String, String?, String?> {
        val urlBuilder = NETFUNNEL_URL.toHttpUrl().newBuilder()
        val params = buildParams(OP_CODE[opcode]!!)
        params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }

        val request = Request.Builder().url(urlBuilder.build()).get().build()
        val response = client.newCall(request).execute()
        val body = response.body?.string() ?: throw KtxNetFunnelError("Empty response")
        val parsed = parse(body)
        return Triple(parsed["status"] ?: "", parsed["key"], parsed["nwait"])
    }

    private fun buildParams(opcode: String): Map<String, String> {
        val params = mutableMapOf("opcode" to opcode)
        when {
            opcode == OP_CODE["getTidchkEnter"] || opcode == OP_CODE["chkEnter"] -> {
                params["sid"] = "service_1"
                params["aid"] = "act_8"
                if (opcode == OP_CODE["chkEnter"]) {
                    params["key"] = cachedKey ?: ""
                    params["ttl"] = "1"
                }
            }
            opcode == OP_CODE["setComplete"] -> {
                params["key"] = cachedKey ?: ""
            }
        }
        return params
    }

    private fun parse(response: String): Map<String, String> {
        val parts = response.split(":", limit = 2)
        if (parts.size < 2 || parts[1].isEmpty()) {
            throw KtxNetFunnelError("Failed to parse NetFunnel response")
        }
        val params = mutableMapOf<String, String>()
        parts[1].split("&").forEach { param ->
            val kv = param.split("=", limit = 2)
            if (kv.size == 2) params[kv[0]] = kv[1]
        }
        params["status"] = parts[0]
        return params
    }

    private fun isCacheValid(currentTime: Long): Boolean {
        return cachedKey != null && (currentTime - lastFetchTime) < cacheTtl
    }
}

// ─── Models & Errors ───

data class NetFunnelResult(
    val status: String,
    val key: String?,
    val nwait: String?,
    val ip: String?,
)

class SrtNetFunnelError(message: String) : Exception(message)
class KtxNetFunnelError(message: String) : Exception(message)

// ─── SSL helper (SRT uses verify=False) ───

fun createUnsafeClient(): OkHttpClient {
    val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
    })
    val sslContext = SSLContext.getInstance("SSL")
    sslContext.init(null, trustAllCerts, SecureRandom())
    return OkHttpClient.Builder()
        .sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
        .hostnameVerifier { _, _ -> true }
        .build()
}
