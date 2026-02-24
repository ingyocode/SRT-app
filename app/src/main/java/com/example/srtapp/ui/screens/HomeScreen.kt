package com.example.srtapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToLogin: (String) -> Unit,
    onNavigateToStation: (String) -> Unit,
    onNavigateToCard: () -> Unit,
    onNavigateToOptions: () -> Unit,
    onNavigateToSearch: (String) -> Unit,
    onNavigateToReservation: (String) -> Unit,
) {
    var showRailTypeDialog by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<((String) -> Unit)?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SRT-app", fontWeight = FontWeight.Bold) },
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MenuButton(
                icon = Icons.Default.Train,
                text = "예매 시작",
                color = MaterialTheme.colorScheme.primary,
            ) {
                pendingAction = onNavigateToSearch
                showRailTypeDialog = true
            }

            MenuButton(
                icon = Icons.Default.ConfirmationNumber,
                text = "예매 확인/결제/취소",
                color = MaterialTheme.colorScheme.secondary,
            ) {
                pendingAction = onNavigateToReservation
                showRailTypeDialog = true
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            MenuButton(
                icon = Icons.Default.Person,
                text = "로그인 설정",
                color = MaterialTheme.colorScheme.tertiary,
            ) {
                pendingAction = onNavigateToLogin
                showRailTypeDialog = true
            }

            MenuButton(
                icon = Icons.Default.CreditCard,
                text = "카드 설정",
                color = Color(0xFF6D4C41),
            ) {
                onNavigateToCard()
            }

            MenuButton(
                icon = Icons.Default.Place,
                text = "역 설정",
                color = Color(0xFF5C6BC0),
            ) {
                pendingAction = onNavigateToStation
                showRailTypeDialog = true
            }

            MenuButton(
                icon = Icons.Default.Settings,
                text = "예매 옵션 설정",
                color = Color(0xFF78909C),
            ) {
                onNavigateToOptions()
            }
        }
    }

    if (showRailTypeDialog) {
        RailTypeDialog(
            onDismiss = {
                showRailTypeDialog = false
                pendingAction = null
            },
            onSelect = { railType ->
                showRailTypeDialog = false
                pendingAction?.invoke(railType)
                pendingAction = null
            },
        )
    }
}

@Composable
private fun MenuButton(
    icon: ImageVector,
    text: String,
    color: Color,
    onClick: () -> Unit,
) {
    ElevatedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        colors = ButtonDefaults.elevatedButtonColors(containerColor = color.copy(alpha = 0.1f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.titleMedium, color = color)
        }
    }
}

@Composable
fun RailTypeDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("열차 선택") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ElevatedButton(
                    onClick = { onSelect("SRT") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.elevatedButtonColors(
                        containerColor = Color(0xFFB71C1C).copy(alpha = 0.1f),
                    ),
                ) {
                    Text("SRT", color = Color(0xFFB71C1C), fontWeight = FontWeight.Bold)
                }
                ElevatedButton(
                    onClick = { onSelect("KTX") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.elevatedButtonColors(
                        containerColor = Color(0xFF0277BD).copy(alpha = 0.1f),
                    ),
                ) {
                    Text("KTX", color = Color(0xFF0277BD), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소") }
        },
    )
}
