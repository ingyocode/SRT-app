package com.example.srtapp.data.repository

import com.example.srtapp.data.api.KorailApi
import com.example.srtapp.data.api.SrtApi

class AuthRepository(private val settings: SettingsRepository) {
    private var srtApi: SrtApi? = null
    private var korailApi: KorailApi? = null

    suspend fun login(railType: String, debug: Boolean = false): Result<String> {
        val id = settings.getLoginId(railType)
        val pw = settings.getLoginPw(railType)

        if (id.isEmpty() || pw.isEmpty()) {
            return Result.failure(Exception("로그인 정보가 설정되지 않았습니다"))
        }

        return try {
            if (railType == "SRT") {
                val api = SrtApi(id, pw, verbose = debug)
                api.login()
                srtApi = api
                Result.success("${api.membershipName} (멤버십: ${api.membershipNumber})")
            } else {
                val api = KorailApi(id, pw, verbose = debug)
                api.login()
                korailApi = api
                Result.success("${api.name} (멤버십: ${api.membershipNumber})")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun testLogin(railType: String, id: String, pw: String, debug: Boolean = false): Result<String> {
        return try {
            if (railType == "SRT") {
                val api = SrtApi(id, pw, verbose = debug)
                api.login()
                srtApi = api
                settings.setLoginId(railType, id)
                settings.setLoginPw(railType, pw)
                settings.setLoginConfigured(railType, true)
                Result.success("로그인 성공: ${api.membershipName} (멤버십번호: ${api.membershipNumber}, 전화번호: ${api.phoneNumber})")
            } else {
                val api = KorailApi(id, pw, verbose = debug)
                val success = api.login()
                if (success) {
                    korailApi = api
                    settings.setLoginId(railType, id)
                    settings.setLoginPw(railType, pw)
                    settings.setLoginConfigured(railType, true)
                    Result.success("로그인 성공: ${api.name} (멤버십번호: ${api.membershipNumber}, 전화번호: ${api.phoneNumber})")
                } else {
                    settings.setLoginConfigured(railType, false)
                    Result.failure(Exception("로그인 실패"))
                }
            }
        } catch (e: Exception) {
            settings.setLoginConfigured(railType, false)
            Result.failure(e)
        }
    }

    fun getSrtApi(): SrtApi? = srtApi
    fun getKorailApi(): KorailApi? = korailApi

    fun isLoggedIn(railType: String): Boolean {
        return if (railType == "SRT") srtApi?.isLogin == true else korailApi?.isLogin == true
    }
}
