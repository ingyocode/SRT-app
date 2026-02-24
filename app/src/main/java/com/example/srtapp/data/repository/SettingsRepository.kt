package com.example.srtapp.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SettingsRepository(context: Context) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "srt_secure_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    // ─── Generic ───

    fun getString(key: String, default: String = ""): String = prefs.getString(key, default) ?: default
    fun setString(key: String, value: String) = prefs.edit().putString(key, value).apply()
    fun getBoolean(key: String, default: Boolean = false): Boolean = prefs.getBoolean(key, default)
    fun setBoolean(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()
    fun getInt(key: String, default: Int = 0): Int = prefs.getInt(key, default)
    fun setInt(key: String, value: Int) = prefs.edit().putInt(key, value).apply()

    // ─── Login ───

    fun getRailType(): String = getString("rail_type", "SRT")
    fun setRailType(railType: String) = setString("rail_type", railType)

    fun getLoginId(railType: String): String = getString("${railType}_id")
    fun setLoginId(railType: String, id: String) = setString("${railType}_id", id)

    fun getLoginPw(railType: String): String = getString("${railType}_pass")
    fun setLoginPw(railType: String, pw: String) = setString("${railType}_pass", pw)

    fun isLoginConfigured(railType: String): Boolean = getBoolean("${railType}_ok")
    fun setLoginConfigured(railType: String, configured: Boolean) = setBoolean("${railType}_ok", configured)

    // ─── Card ───

    fun getCardNumber(): String = getString("card_number")
    fun setCardNumber(value: String) = setString("card_number", value)

    fun getCardPassword(): String = getString("card_password")
    fun setCardPassword(value: String) = setString("card_password", value)

    fun getCardBirthday(): String = getString("card_birthday")
    fun setCardBirthday(value: String) = setString("card_birthday", value)

    fun getCardExpire(): String = getString("card_expire")
    fun setCardExpire(value: String) = setString("card_expire", value)

    fun isCardConfigured(): Boolean = getBoolean("card_ok")
    fun setCardConfigured(configured: Boolean) = setBoolean("card_ok", configured)

    // ─── Stations ───

    fun getStations(railType: String): List<String> {
        val stored = getString("${railType}_station")
        return if (stored.isNotEmpty()) stored.split(",") else emptyList()
    }

    fun setStations(railType: String, stations: List<String>) {
        setString("${railType}_station", stations.joinToString(","))
    }

    // ─── Options ───

    fun getOptions(): List<String> {
        val stored = getString("SRT_options")
        return if (stored.isNotEmpty()) stored.split(",") else emptyList()
    }

    fun setOptions(options: List<String>) {
        setString("SRT_options", options.joinToString(","))
    }

    // ─── Search preferences ───

    fun getDeparture(railType: String): String = getString("${railType}_departure")
    fun setDeparture(railType: String, value: String) = setString("${railType}_departure", value)

    fun getArrival(railType: String): String = getString("${railType}_arrival")
    fun setArrival(railType: String, value: String) = setString("${railType}_arrival", value)

    fun getDate(railType: String): String = getString("${railType}_date")
    fun setDate(railType: String, value: String) = setString("${railType}_date", value)

    fun getTime(railType: String): String = getString("${railType}_time")
    fun setTime(railType: String, value: String) = setString("${railType}_time", value)

    fun getAdultCount(railType: String): Int = getInt("${railType}_adult", 1)
    fun setAdultCount(railType: String, value: Int) = setInt("${railType}_adult", value)

    fun getPassengerCount(railType: String, type: String): Int = getInt("${railType}_$type", 0)
    fun setPassengerCount(railType: String, type: String, value: Int) = setInt("${railType}_$type", value)
}
