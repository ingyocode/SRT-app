package com.example.srtapp.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.srtapp.data.model.*
import com.example.srtapp.data.repository.AuthRepository
import com.example.srtapp.data.repository.SettingsRepository
import com.example.srtapp.data.repository.TrainRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// Shared state for passing data to ReserveScreen
object SearchState {
    var selectedTrainIndices: List<Int> = emptyList()
    var trains: List<Any> = emptyList()
    var seatOption: SeatOption = SeatOption.GENERAL_FIRST
    var payOnReserve: Boolean = false
    var passengers: List<Any> = emptyList() // SrtPassenger or KtxPassenger
    var searchParams: Map<String, String> = emptyMap()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    railType: String,
    settingsRepository: SettingsRepository,
    authRepository: AuthRepository,
    trainRepository: TrainRepository,
    onNavigateToReserve: () -> Unit,
    onBack: () -> Unit,
) {
    val isSrt = railType == "SRT"
    val scope = rememberCoroutineScope()

    val savedStations = settingsRepository.getStations(railType).ifEmpty {
        if (isSrt) SrtStations.DEFAULT_STATIONS else KtxStations.DEFAULT_STATIONS
    }

    val now = Calendar.getInstance()
    val today = SimpleDateFormat("yyyyMMdd", Locale.KOREA).format(now.time)

    // State
    var departure by remember { mutableStateOf(settingsRepository.getDeparture(railType).ifEmpty { savedStations.firstOrNull() ?: "" }) }
    var arrival by remember { mutableStateOf(settingsRepository.getArrival(railType).ifEmpty { if (savedStations.size > 2) savedStations[2] else "" }) }
    var selectedDate by remember { mutableStateOf(settingsRepository.getDate(railType).ifEmpty { today }) }
    var selectedHour by remember { mutableIntStateOf(settingsRepository.getTime(railType).take(2).toIntOrNull() ?: 12) }
    var adultCount by remember { mutableIntStateOf(settingsRepository.getAdultCount(railType).coerceAtLeast(1)) }
    val options = settingsRepository.getOptions()

    // Passenger option counts
    var childCount by remember { mutableIntStateOf(settingsRepository.getPassengerCount(railType, "child")) }
    var seniorCount by remember { mutableIntStateOf(settingsRepository.getPassengerCount(railType, "senior")) }
    var disability1to3Count by remember { mutableIntStateOf(settingsRepository.getPassengerCount(railType, "disability1to3")) }
    var disability4to6Count by remember { mutableIntStateOf(settingsRepository.getPassengerCount(railType, "disability4to6")) }

    // Train results
    var trains by remember { mutableStateOf<List<Any>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isLoggingIn by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showTrainList by remember { mutableStateOf(false) }
    val selectedIndices = remember { mutableStateListOf<Int>() }

    // Seat option
    var seatOption by remember { mutableStateOf(SeatOption.GENERAL_FIRST) }
    var payOnReserve by remember { mutableStateOf(false) }

    // Generate dates
    val maxDays = if (isSrt) { if (now.get(Calendar.HOUR_OF_DAY) >= 7) 30 else 29 } else { if (now.get(Calendar.HOUR_OF_DAY) >= 7) 31 else 30 }
    val dateChoices = (0..maxDays).map { i ->
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, i) }
        val dateStr = SimpleDateFormat("yyyyMMdd", Locale.KOREA).format(cal.time)
        val displayStr = SimpleDateFormat("yyyy/MM/dd EEE", Locale.KOREA).format(cal.time)
        dateStr to displayStr
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$railType 예매") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!showTrainList) {
                // ─── Search Form ───
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("출발역", style = MaterialTheme.typography.labelLarge)
                    DropdownSelector(savedStations, departure) { departure = it }
                }
                item {
                    Text("도착역", style = MaterialTheme.typography.labelLarge)
                    DropdownSelector(savedStations, arrival) { arrival = it }
                }
                item {
                    Text("출발 날짜", style = MaterialTheme.typography.labelLarge)
                    DropdownSelector(dateChoices.map { it.first }, selectedDate, dateChoices.associate { it.first to it.second }) { selectedDate = it }
                }
                item {
                    Text("출발 시각", style = MaterialTheme.typography.labelLarge)
                    DropdownSelector((0..23).map { String.format("%02d", it) }, String.format("%02d", selectedHour)) { selectedHour = it.toInt() }
                }
                item {
                    PassengerCounter("성인", adultCount) { adultCount = it.coerceIn(0, 9) }
                }
                if ("child" in options) {
                    item { PassengerCounter("어린이", childCount) { childCount = it.coerceIn(0, 9) } }
                }
                if ("senior" in options) {
                    item { PassengerCounter("경로우대", seniorCount) { seniorCount = it.coerceIn(0, 9) } }
                }
                if ("disability1to3" in options) {
                    item { PassengerCounter("1~3급 장애인", disability1to3Count) { disability1to3Count = it.coerceIn(0, 9) } }
                }
                if ("disability4to6" in options) {
                    item { PassengerCounter("4~6급 장애인", disability4to6Count) { disability4to6Count = it.coerceIn(0, 9) } }
                }
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val totalCount = adultCount + childCount + seniorCount + disability1to3Count + disability4to6Count
                            if (totalCount == 0) {
                                errorMessage = "승객수는 0이 될 수 없습니다"
                                return@Button
                            }
                            if (totalCount >= 10) {
                                errorMessage = "승객수는 10명을 초과할 수 없습니다"
                                return@Button
                            }
                            if (departure == arrival) {
                                errorMessage = "출발역과 도착역이 같습니다"
                                return@Button
                            }

                            // Save preferences
                            settingsRepository.setDeparture(railType, departure)
                            settingsRepository.setArrival(railType, arrival)
                            settingsRepository.setDate(railType, selectedDate)
                            settingsRepository.setTime(railType, String.format("%02d0000", selectedHour))
                            settingsRepository.setAdultCount(railType, adultCount)

                            scope.launch {
                                errorMessage = null
                                isLoggingIn = true
                                val loginResult = authRepository.login(railType)
                                isLoggingIn = false

                                if (loginResult.isFailure) {
                                    errorMessage = "로그인 실패: ${loginResult.exceptionOrNull()?.message}"
                                    return@launch
                                }

                                isLoading = true
                                val currentTime = SimpleDateFormat("HHmmss", Locale.KOREA).format(Date())
                                val searchTime = if (selectedDate == today && String.format("%02d0000", selectedHour) < currentTime) {
                                    currentTime
                                } else {
                                    String.format("%02d0000", selectedHour)
                                }

                                val result = trainRepository.searchTrains(
                                    railType, departure, arrival, selectedDate, searchTime, totalCount, options,
                                )
                                isLoading = false

                                result.fold(
                                    onSuccess = {
                                        if (it.isEmpty()) {
                                            errorMessage = "예약 가능한 열차가 없습니다"
                                        } else {
                                            trains = it
                                            showTrainList = true
                                            selectedIndices.clear()
                                        }
                                    },
                                    onFailure = { errorMessage = it.message ?: "검색 실패" },
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isLoading && !isLoggingIn,
                    ) {
                        if (isLoading || isLoggingIn) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isLoggingIn) "로그인 중..." else "검색 중...")
                        } else {
                            Text("열차 검색")
                        }
                    }
                }
                errorMessage?.let { msg ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(msg, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            } else {
                // ─── Train List ───
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("열차 선택 (여러 개 선택 가능)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                itemsIndexed(trains) { index, train ->
                    val display = when (train) {
                        is SRTTrain -> train.display()
                        is KorailTrain -> train.display()
                        else -> train.toString()
                    }
                    val isAvailable = when (train) {
                        is SRTTrain -> train.seatAvailable() || train.reserveStandbyAvailable()
                        is KorailTrain -> train.hasSeat() || train.hasWaitingList()
                        else -> false
                    }
                    val isSelected = index in selectedIndices

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (isSelected) selectedIndices.remove(index)
                                else selectedIndices.add(index)
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                isAvailable -> MaterialTheme.colorScheme.surface
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = isSelected, onCheckedChange = {
                                if (it) selectedIndices.add(index) else selectedIndices.remove(index)
                            })
                            Text(
                                display,
                                modifier = Modifier.padding(start = 8.dp),
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                            )
                        }
                    }
                }

                // ─── Seat Option & Start Button ───
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("좌석 유형", style = MaterialTheme.typography.labelLarge)
                    SeatOption.entries.forEach { opt ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { seatOption = opt },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = seatOption == opt, onClick = { seatOption = opt })
                            Text(opt.displayName, modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = payOnReserve, onCheckedChange = { payOnReserve = it })
                        Text("예매 시 카드 결제", modifier = Modifier.padding(start = 4.dp))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                showTrainList = false
                                selectedIndices.clear()
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("다시 검색") }

                        Button(
                            onClick = {
                                if (selectedIndices.isEmpty()) {
                                    errorMessage = "선택한 열차가 없습니다"
                                    return@Button
                                }

                                // Build passenger list
                                val passengers = if (isSrt) {
                                    buildList {
                                        if (adultCount > 0) add(SrtPassenger(SrtPassengerType.ADULT, adultCount))
                                        if (childCount > 0) add(SrtPassenger(SrtPassengerType.CHILD, childCount))
                                        if (seniorCount > 0) add(SrtPassenger(SrtPassengerType.SENIOR, seniorCount))
                                        if (disability1to3Count > 0) add(SrtPassenger(SrtPassengerType.DISABILITY_1_3, disability1to3Count))
                                        if (disability4to6Count > 0) add(SrtPassenger(SrtPassengerType.DISABILITY_4_6, disability4to6Count))
                                    }
                                } else {
                                    buildList {
                                        if (adultCount > 0) add(KtxPassenger(KtxPassengerType.ADULT, adultCount))
                                        if (childCount > 0) add(KtxPassenger(KtxPassengerType.CHILD, childCount))
                                        if (seniorCount > 0) add(KtxPassenger(KtxPassengerType.SENIOR, seniorCount))
                                        if (disability1to3Count > 0) add(KtxPassenger(KtxPassengerType.DISABILITY_1_3, disability1to3Count))
                                        if (disability4to6Count > 0) add(KtxPassenger(KtxPassengerType.DISABILITY_4_6, disability4to6Count))
                                    }
                                }

                                val totalCount = adultCount + childCount + seniorCount + disability1to3Count + disability4to6Count

                                SearchState.selectedTrainIndices = selectedIndices.toList()
                                SearchState.trains = trains
                                SearchState.seatOption = seatOption
                                SearchState.payOnReserve = payOnReserve
                                SearchState.passengers = passengers
                                SearchState.searchParams = mapOf(
                                    "dep" to departure,
                                    "arr" to arrival,
                                    "date" to selectedDate,
                                    "time" to String.format("%02d0000", selectedHour),
                                    "totalPassengers" to totalCount.toString(),
                                )
                                onNavigateToReserve()
                            },
                            modifier = Modifier.weight(1f),
                            enabled = selectedIndices.isNotEmpty(),
                        ) { Text("예매 시작") }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DropdownSelector(
    items: List<String>,
    selected: String,
    displayMap: Map<String, String> = emptyMap(),
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = displayMap[selected] ?: selected,
            onValueChange = {},
            readOnly = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(displayMap[item] ?: item) },
                    onClick = {
                        onSelect(item)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun PassengerCounter(label: String, count: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = { onChange(count - 1) }, enabled = count > 0) {
                Text("-", fontWeight = FontWeight.Bold)
            }
            Text(count.toString(), modifier = Modifier.padding(horizontal = 16.dp), fontWeight = FontWeight.Bold)
            FilledTonalIconButton(onClick = { onChange(count + 1) }, enabled = count < 9) {
                Text("+", fontWeight = FontWeight.Bold)
            }
        }
    }
}
