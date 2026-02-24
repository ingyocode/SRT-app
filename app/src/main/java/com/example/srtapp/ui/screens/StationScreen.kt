package com.example.srtapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.srtapp.data.model.KtxStations
import com.example.srtapp.data.model.SrtStations
import com.example.srtapp.data.repository.SettingsRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StationScreen(
    railType: String,
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
) {
    val allStations = if (railType == "SRT") SrtStations.ALL_STATIONS else KtxStations.ALL_STATIONS
    val defaultStations = if (railType == "SRT") SrtStations.DEFAULT_STATIONS else KtxStations.DEFAULT_STATIONS

    val savedStations = settingsRepository.getStations(railType)
    val initialSelected = savedStations.ifEmpty { defaultStations }

    val selectedStations = remember { mutableStateListOf<String>().apply { addAll(initialSelected) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$railType 역 설정") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
                actions = {
                    TextButton(onClick = {
                        settingsRepository.setStations(railType, selectedStations.toList())
                        onBack()
                    }) {
                        Text("저장")
                    }
                },
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = {
                    selectedStations.clear()
                    selectedStations.addAll(allStations)
                }) { Text("전체선택") }

                TextButton(onClick = { selectedStations.clear() }) { Text("선택해제") }
            }

            Text(
                "선택된 역: ${selectedStations.joinToString(", ")}",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider()

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(allStations) { station ->
                    val isSelected = station in selectedStations
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { checked ->
                                if (checked) selectedStations.add(station)
                                else selectedStations.remove(station)
                            },
                        )
                        Text(station, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}
