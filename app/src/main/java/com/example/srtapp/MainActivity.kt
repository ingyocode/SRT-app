package com.example.srtapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.srtapp.data.repository.AuthRepository
import com.example.srtapp.data.repository.SettingsRepository
import com.example.srtapp.data.repository.TrainRepository
import com.example.srtapp.ui.navigation.NavGraph
import com.example.srtapp.ui.theme.SrtAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val settingsRepository = SettingsRepository(applicationContext)
        val authRepository = AuthRepository(settingsRepository)
        val trainRepository = TrainRepository(authRepository, settingsRepository)

        setContent {
            SrtAppTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    NavGraph(
                        modifier = Modifier.padding(innerPadding),
                        settingsRepository = settingsRepository,
                        authRepository = authRepository,
                        trainRepository = trainRepository,
                    )
                }
            }
        }
    }
}
