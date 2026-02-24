package com.example.srtapp.ui.screens

import android.app.NotificationManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import com.example.srtapp.SrtApplication
import com.example.srtapp.data.api.*
import com.example.srtapp.data.model.*
import com.example.srtapp.data.repository.AuthRepository
import com.example.srtapp.data.repository.SettingsRepository
import com.example.srtapp.data.repository.TrainRepository
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.ln
import kotlin.math.pow
import kotlin.random.Random

// Gamma distribution using Marsaglia and Tsang's method
private fun gammaVariate(shape: Double, scale: Double): Double {
    if (shape < 1.0) {
        val u = Random.nextDouble()
        return gammaVariate(shape + 1.0, scale) * u.pow(1.0 / shape)
    }
    val d = shape - 1.0 / 3.0
    val c = 1.0 / Math.sqrt(9.0 * d)
    while (true) {
        var x: Double
        var v: Double
        do {
            x = Random.nextGaussian()
            v = 1.0 + c * x
        } while (v <= 0)
        v = v * v * v
        val u = Random.nextDouble()
        if (u < 1.0 - 0.0331 * (x * x) * (x * x)) return d * v * scale
        if (ln(u) < 0.5 * x * x + d * (1.0 - v + ln(v))) return d * v * scale
    }
}

private fun Random.nextGaussian(): Double {
    val u1 = nextDouble()
    val u2 = nextDouble()
    return Math.sqrt(-2.0 * ln(u1)) * Math.cos(2.0 * Math.PI * u2)
}

private const val RESERVE_INTERVAL_SHAPE = 4.0
private const val RESERVE_INTERVAL_SCALE = 0.25
private const val RESERVE_INTERVAL_MIN = 0.25

private val WAITING_BAR = listOf("|", "/", "-", "\\")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReserveScreen(
    railType: String,
    settingsRepository: SettingsRepository,
    authRepository: AuthRepository,
    trainRepository: TrainRepository,
    onBack: () -> Unit,
) {
    val isSrt = railType == "SRT"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val trains = SearchState.trains
    val selectedIndices = SearchState.selectedTrainIndices
    val seatOption = SearchState.seatOption
    val payOnReserve = SearchState.payOnReserve
    val passengers = SearchState.passengers
    val searchParams = SearchState.searchParams

    var isRunning by remember { mutableStateOf(true) }
    var tryCount by remember { mutableIntStateOf(0) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var statusMessage by remember { mutableStateOf("예매 대기 중...") }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }

    // Polling job
    val reserveJob = remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(Unit) {
        reserveJob.value = scope.launch(Dispatchers.Default) {
            val startTime = System.currentTimeMillis()
            var currentTrains = trains

            while (isActive && isRunning) {
                try {
                    tryCount++
                    val elapsed = ((System.currentTimeMillis() - startTime) / 1000).toInt()
                    elapsedSeconds = elapsed
                    val hours = elapsed / 3600
                    val mins = (elapsed % 3600) / 60
                    val secs = elapsed % 60
                    statusMessage = "예매 대기 중... ${WAITING_BAR[tryCount % 4]} $tryCount (${String.format("%02d:%02d:%02d", hours, mins, secs)})"

                    // Search for trains
                    val options = settingsRepository.getOptions()
                    val totalPassengers = searchParams["totalPassengers"]?.toIntOrNull() ?: 1
                    val searchResult = trainRepository.searchTrains(
                        railType,
                        searchParams["dep"] ?: "",
                        searchParams["arr"] ?: "",
                        searchParams["date"] ?: "",
                        searchParams["time"] ?: "",
                        totalPassengers,
                        options,
                    )

                    searchResult.fold(
                        onSuccess = { newTrains ->
                            currentTrains = newTrains
                            for (i in selectedIndices) {
                                if (i >= currentTrains.size) continue
                                val train = currentTrains[i]
                                val available = isSeatAvailable(train, seatOption, railType)
                                if (available) {
                                    // Try to reserve
                                    val reserveResult = if (isSrt) {
                                        @Suppress("UNCHECKED_CAST")
                                        trainRepository.reserveSrt(
                                            train as SRTTrain,
                                            passengers as List<SrtPassenger>,
                                            seatOption,
                                        )
                                    } else {
                                        @Suppress("UNCHECKED_CAST")
                                        trainRepository.reserveKtx(
                                            train as KorailTrain,
                                            passengers as List<KtxPassenger>,
                                            seatOption,
                                        )
                                    }

                                    reserveResult.fold(
                                        onSuccess = { reservation ->
                                            val msg = when (reservation) {
                                                is SRTReservation -> {
                                                    var m = reservation.display()
                                                    reservation.tickets.forEach { m += "\n${it.display()}" }
                                                    m
                                                }
                                                is KorailReservation -> {
                                                    var m = reservation.display()
                                                    reservation.tickets.forEach { m += "\n${it.display()}" }
                                                    m
                                                }
                                                else -> reservation.toString()
                                            }

                                            // Pay if option is set
                                            var payMsg = ""
                                            if (payOnReserve && settingsRepository.isCardConfigured()) {
                                                val isWaiting = when (reservation) {
                                                    is SRTReservation -> reservation.isWaiting
                                                    is KorailReservation -> reservation.isWaiting
                                                    else -> false
                                                }
                                                if (!isWaiting) {
                                                    val payResult = if (isSrt) {
                                                        trainRepository.paySrt(reservation as SRTReservation)
                                                    } else {
                                                        trainRepository.payKtx(reservation as KorailReservation)
                                                    }
                                                    if (payResult.isSuccess) {
                                                        payMsg = "\n결제 완료"
                                                    }
                                                }
                                            }

                                            withContext(Dispatchers.Main) {
                                                resultMessage = "예매 성공!!!\n$msg$payMsg"
                                                isSuccess = true
                                                isRunning = false
                                                sendNotification(context, "예매 성공!", msg + payMsg)
                                            }
                                            return@launch
                                        },
                                        onFailure = { /* continue trying */ },
                                    )
                                }
                            }
                        },
                        onFailure = { ex ->
                            val msg = ex.message ?: ""
                            when {
                                ex is SrtNetFunnelError || "정상적인 경로로 접근" in msg -> {
                                    trainRepository.clearSrt()
                                }
                                "로그인 후 사용하십시오" in msg || ex is NeedToLoginError -> {
                                    authRepository.login(railType)
                                }
                                "잔여석없음" in msg || "Sold out" in msg ||
                                        "사용자가 많아" in msg || "예약대기 접수가 마감" in msg ||
                                        "예약대기자한도수초과" in msg || "No Results" in msg -> {
                                    // Expected errors, continue polling
                                }
                                else -> {
                                    withContext(Dispatchers.Main) {
                                        statusMessage = "오류: $msg"
                                    }
                                    authRepository.login(railType)
                                }
                            }
                        },
                    )

                    // Sleep with gamma distribution interval
                    val sleepTime = (gammaVariate(RESERVE_INTERVAL_SHAPE, RESERVE_INTERVAL_SCALE) + RESERVE_INTERVAL_MIN) * 1000
                    delay(sleepTime.toLong())

                } catch (_: CancellationException) {
                    break
                } catch (ex: Exception) {
                    withContext(Dispatchers.Main) {
                        statusMessage = "오류: ${ex.message}"
                    }
                    delay(2000)
                    try { authRepository.login(railType) } catch (_: Exception) {}
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            reserveJob.value?.cancel()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$railType 예매 진행") },
                navigationIcon = {
                    IconButton(onClick = {
                        isRunning = false
                        reserveJob.value?.cancel()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Search info
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("${searchParams["dep"]} → ${searchParams["arr"]}", fontWeight = FontWeight.Bold)
                    Text("날짜: ${searchParams["date"]}")
                    Text("선택 열차: ${selectedIndices.size}개")
                    Text("좌석: ${seatOption.displayName}")
                    if (payOnReserve) Text("자동 결제: 켜짐")
                }
            }

            if (!isSuccess) {
                Spacer(modifier = Modifier.height(32.dp))
                CircularProgressIndicator(modifier = Modifier.size(64.dp))
                Text(statusMessage, style = MaterialTheme.typography.bodyLarge)

                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(onClick = {
                    isRunning = false
                    reserveJob.value?.cancel()
                    onBack()
                }) {
                    Text("예매 취소")
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("예매 성공!!!", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(resultMessage ?: "")
                    }
                }

                Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                    Text("돌아가기")
                }
            }
        }
    }
}

private fun isSeatAvailable(train: Any, seatOption: SeatOption, railType: String): Boolean {
    if (railType == "SRT") {
        val t = train as SRTTrain
        if (!t.seatAvailable()) return t.reserveStandbyAvailable()
        return when (seatOption) {
            SeatOption.GENERAL_FIRST, SeatOption.SPECIAL_FIRST -> t.seatAvailable()
            SeatOption.GENERAL_ONLY -> t.generalSeatAvailable()
            SeatOption.SPECIAL_ONLY -> t.specialSeatAvailable()
        }
    } else {
        val t = train as KorailTrain
        if (!t.hasSeat()) return t.hasWaitingList()
        return when (seatOption) {
            SeatOption.GENERAL_FIRST, SeatOption.SPECIAL_FIRST -> t.hasSeat()
            SeatOption.GENERAL_ONLY -> t.hasGeneralSeat()
            SeatOption.SPECIAL_ONLY -> t.hasSpecialSeat()
        }
    }
}

private fun sendNotification(context: Context, title: String, message: String) {
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val notification = NotificationCompat.Builder(context, SrtApplication.CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(title)
        .setContentText(message.take(100))
        .setStyle(NotificationCompat.BigTextStyle().bigText(message))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .build()
    notificationManager.notify(System.currentTimeMillis().toInt(), notification)
}
