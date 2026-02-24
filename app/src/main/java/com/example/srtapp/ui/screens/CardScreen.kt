package com.example.srtapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.srtapp.data.repository.SettingsRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardScreen(
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
) {
    var number by remember { mutableStateOf(settingsRepository.getCardNumber()) }
    var password by remember { mutableStateOf(settingsRepository.getCardPassword()) }
    var birthday by remember { mutableStateOf(settingsRepository.getCardBirthday()) }
    var expire by remember { mutableStateOf(settingsRepository.getCardExpire()) }
    var saved by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("카드 설정") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = number,
                onValueChange = { number = it },
                label = { Text("신용카드 번호 (하이픈 제외)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("카드 비밀번호 앞 2자리") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            )

            OutlinedTextField(
                value = birthday,
                onValueChange = { birthday = it },
                label = { Text("생년월일 (YYMMDD) / 사업자등록번호") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )

            OutlinedTextField(
                value = expire,
                onValueChange = { expire = it },
                label = { Text("카드 유효기간 (YYMM)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )

            Button(
                onClick = {
                    settingsRepository.setCardNumber(number)
                    settingsRepository.setCardPassword(password)
                    settingsRepository.setCardBirthday(birthday)
                    settingsRepository.setCardExpire(expire)
                    settingsRepository.setCardConfigured(true)
                    saved = true
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = number.isNotEmpty() && password.isNotEmpty() && birthday.isNotEmpty() && expire.isNotEmpty(),
            ) {
                Text("저장")
            }

            if (saved) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "카드 정보가 저장되었습니다.",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}
