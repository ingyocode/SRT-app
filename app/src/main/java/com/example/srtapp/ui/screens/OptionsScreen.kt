package com.example.srtapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.srtapp.data.repository.SettingsRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionsScreen(
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
) {
    val allOptions = listOf(
        "child" to "어린이",
        "senior" to "경로우대",
        "disability1to3" to "중증장애인",
        "disability4to6" to "경증장애인",
        "ktx" to "KTX만",
    )

    val savedOptions = settingsRepository.getOptions()
    val selectedOptions = remember { mutableStateListOf<String>().apply { addAll(savedOptions) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("예매 옵션 설정") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
                actions = {
                    TextButton(onClick = {
                        settingsRepository.setOptions(selectedOptions.toList())
                        onBack()
                    }) {
                        Text("저장")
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
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "예매 시 추가 승객 유형을 선택할 수 있습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(8.dp))

            allOptions.forEach { (key, label) ->
                val isSelected = key in selectedOptions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { checked ->
                            if (checked) selectedOptions.add(key)
                            else selectedOptions.remove(key)
                        },
                    )
                    Text(label, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}
