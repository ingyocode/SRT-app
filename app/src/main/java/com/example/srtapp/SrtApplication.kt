package com.example.srtapp

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class SrtApplication : Application() {
    companion object {
        const val CHANNEL_ID = "srt_reservation"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "예매 알림",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "SRT/KTX 예매 성공/실패 알림"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }
}
