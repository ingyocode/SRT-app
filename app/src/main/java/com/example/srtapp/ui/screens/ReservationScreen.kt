package com.example.srtapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.srtapp.data.model.*
import com.example.srtapp.data.repository.AuthRepository
import com.example.srtapp.data.repository.SettingsRepository
import com.example.srtapp.data.repository.TrainRepository
import kotlinx.coroutines.launch

sealed class ReservationItem {
    data class SrtItem(val reservation: SRTReservation, val isTicket: Boolean) : ReservationItem()
    data class KtxReserveItem(val reservation: KorailReservation) : ReservationItem()
    data class KtxTicketItem(val ticket: KorailTicket) : ReservationItem()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReservationScreen(
    railType: String,
    authRepository: AuthRepository,
    trainRepository: TrainRepository,
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
) {
    val isSrt = railType == "SRT"
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<ReservationItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var actionMessage by remember { mutableStateOf<String?>(null) }
    var showActionDialog by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<ReservationItem?>(null) }
    var showConfirmCancel by remember { mutableStateOf(false) }

    fun loadReservations() {
        scope.launch {
            isLoading = true
            errorMessage = null
            actionMessage = null

            val loginResult = authRepository.login(railType)
            if (loginResult.isFailure) {
                errorMessage = "로그인 실패: ${loginResult.exceptionOrNull()?.message}"
                isLoading = false
                return@launch
            }

            val newItems = mutableListOf<ReservationItem>()

            if (isSrt) {
                trainRepository.getReservations(railType).fold(
                    onSuccess = { list ->
                        list.forEach { item ->
                            val r = item as SRTReservation
                            newItems.add(ReservationItem.SrtItem(r, isTicket = r.paid))
                        }
                    },
                    onFailure = { errorMessage = it.message },
                )
            } else {
                // KTX tickets (paid)
                trainRepository.getKtxTickets().fold(
                    onSuccess = { tickets ->
                        tickets.forEach { newItems.add(ReservationItem.KtxTicketItem(it)) }
                    },
                    onFailure = {},
                )
                // KTX reservations (unpaid)
                trainRepository.getReservations(railType).fold(
                    onSuccess = { list ->
                        list.forEach { item ->
                            val r = item as KorailReservation
                            newItems.add(ReservationItem.KtxReserveItem(r))
                        }
                    },
                    onFailure = { if (errorMessage == null) errorMessage = it.message },
                )
            }

            items = newItems
            if (newItems.isEmpty() && errorMessage == null) {
                errorMessage = "예약 내역이 없습니다"
            }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { loadReservations() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$railType 예매 확인") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
                actions = {
                    TextButton(onClick = { loadReservations() }) { Text("새로고침") }
                },
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { Spacer(modifier = Modifier.height(8.dp)) }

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

                actionMessage?.let { msg ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(msg, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }

                itemsIndexed(items) { _, item ->
                    val display = when (item) {
                        is ReservationItem.SrtItem -> {
                            var msg = item.reservation.display()
                            item.reservation.tickets.forEach { msg += "\n  ${it.display()}" }
                            msg
                        }
                        is ReservationItem.KtxReserveItem -> {
                            var msg = item.reservation.display()
                            item.reservation.tickets.forEach { msg += "\n  ${it.display()}" }
                            msg
                        }
                        is ReservationItem.KtxTicketItem -> item.ticket.display()
                    }

                    val isTicket = when (item) {
                        is ReservationItem.SrtItem -> item.isTicket
                        is ReservationItem.KtxTicketItem -> true
                        is ReservationItem.KtxReserveItem -> false
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            selectedItem = item
                            showActionDialog = true
                        },
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (isTicket) {
                                Text("결제완료", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            } else {
                                val isWaiting = when (item) {
                                    is ReservationItem.SrtItem -> item.reservation.isWaiting
                                    is ReservationItem.KtxReserveItem -> item.reservation.isWaiting
                                    else -> false
                                }
                                Text(
                                    if (isWaiting) "예약대기" else "결제대기",
                                    color = if (isWaiting) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(display, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    // ─── Action Dialog ───
    if (showActionDialog && selectedItem != null) {
        val item = selectedItem!!
        val isTicket = when (item) {
            is ReservationItem.SrtItem -> item.isTicket
            is ReservationItem.KtxTicketItem -> true
            is ReservationItem.KtxReserveItem -> false
        }
        val isWaiting = when (item) {
            is ReservationItem.SrtItem -> item.reservation.isWaiting
            is ReservationItem.KtxReserveItem -> item.reservation.isWaiting
            else -> false
        }

        AlertDialog(
            onDismissRequest = { showActionDialog = false },
            title = { Text(if (isTicket) "환불/취소" else if (isWaiting) "예약대기 취소" else "결제/취소") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isTicket && !isWaiting) {
                        // Unpaid reservation: pay or cancel
                        Button(
                            onClick = {
                                showActionDialog = false
                                scope.launch {
                                    actionMessage = "결제 중..."
                                    val result = when (item) {
                                        is ReservationItem.SrtItem -> trainRepository.paySrt(item.reservation)
                                        is ReservationItem.KtxReserveItem -> trainRepository.payKtx(item.reservation)
                                        else -> Result.failure(Exception("Unsupported"))
                                    }
                                    result.fold(
                                        onSuccess = { actionMessage = "결제 성공!" },
                                        onFailure = { actionMessage = "결제 실패: ${it.message}" },
                                    )
                                    loadReservations()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("결제하기") }
                    }

                    OutlinedButton(
                        onClick = {
                            showActionDialog = false
                            showConfirmCancel = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(if (isTicket) "환불하기" else "취소하기") }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showActionDialog = false }) { Text("닫기") }
            },
        )
    }

    // ─── Confirm Cancel Dialog ───
    if (showConfirmCancel && selectedItem != null) {
        val item = selectedItem!!
        AlertDialog(
            onDismissRequest = { showConfirmCancel = false },
            title = { Text("정말 취소하시겠습니까?") },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmCancel = false
                    scope.launch {
                        actionMessage = "처리 중..."
                        val result = when (item) {
                            is ReservationItem.SrtItem -> {
                                if (item.isTicket) trainRepository.refundSrt(item.reservation)
                                else trainRepository.cancelSrt(item.reservation.reservationNumber)
                            }
                            is ReservationItem.KtxReserveItem -> trainRepository.cancelKtx(item.reservation)
                            is ReservationItem.KtxTicketItem -> trainRepository.refundKtx(item.ticket)
                        }
                        result.fold(
                            onSuccess = { actionMessage = "처리 완료!" },
                            onFailure = { actionMessage = "실패: ${it.message}" },
                        )
                        loadReservations()
                    }
                }) {
                    Text("확인", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmCancel = false }) { Text("취소") }
            },
        )
    }
}
