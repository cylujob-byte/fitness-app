package com.fitnessapp.ui.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.core.domain.model.SessionSummary
import com.fitnessapp.core.domain.repository.HealthAvailability
import com.fitnessapp.ui.common.formatDate
import com.fitnessapp.ui.common.formatDaysAgo
import com.fitnessapp.ui.common.formatDateTime
import com.fitnessapp.ui.common.formatDuration
import com.fitnessapp.ui.common.formatTime
import com.fitnessapp.ui.common.formatVolume
import com.fitnessapp.ui.readiness.ReadinessCard
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenWorkout: (String) -> Unit,
    onOpenWeeklyReview: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val health by viewModel.health.collectAsStateWithLifecycle()
    val bodyWeight by viewModel.bodyWeight.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { viewModel.onPermissionResult(it) }

    var selectedDate by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var visibleMonth by rememberSaveable { mutableStateOf(YearMonth.from(selectedDate)) }

    LaunchedEffect(Unit) {
        viewModel.permissionEvents.collect { event ->
            when (event) {
                is HealthPermissionEvent.Request -> permissionLauncher.launch(event.permissions)
                HealthPermissionEvent.OpenSettings -> openHealthConnectSettings(context)
            }
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshHealth()
        onPauseOrDispose {}
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("健身助手") },
                actions = {
                    IconButton(onClick = onOpenWeeklyReview) {
                        Icon(Icons.Filled.Star, contentDescription = "每週回顧")
                    }
                },
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                ReadinessCard(
                    availability = health.availability,
                    readiness = health.readiness,
                    onConnect = viewModel::requestHealthPermissions,
                    onInstall = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(HEALTH_CONNECT_STORE_URI)).setPackage("com.android.vending"),
                        )
                    },
                )
            }

            if (health.availability == HealthAvailability.READY && health.missingPermissions.isNotEmpty()) {
                item {
                    MissingPermissionsCard(
                        askInSettings = health.askInSettings,
                        onFix = viewModel::requestHealthPermissions,
                    )
                }
            }

            item { BodyWeightCard(latest = bodyWeight, onAdd = viewModel::addBodyWeight) }

            item {
                TodayCard(
                    state = state,
                    onContinue = { onOpenWorkout(it) },
                    onOpenDay = { viewModel.startDayWorkout(it, onOpenWorkout) },
                    onStartFree = { viewModel.startFreeWorkout(onOpenWorkout) },
                )
            }

            item {
                Text("訓練紀錄", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MonthCalendar(
                        month = visibleMonth,
                        selectedDate = selectedDate,
                        today = LocalDate.now(),
                        minutesByDay = state.minutesByDay,
                        onSelect = {
                            selectedDate = it
                        },
                        onMonthChange = {
                            visibleMonth = it
                        },
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            item {
                Text(text = formatDate(selectedDate), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
            }

            val daySessions = state.sessionsByDay[selectedDate].orEmpty()

            when {
                state.loading -> { }

                daySessions.isEmpty() -> {
                    item {
                        Text(
                            text = "沒有訓練紀錄",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                else -> {
                    items(daySessions, key = { it.id }) { summary ->
                        SessionSummaryCard(summary) {
                            onOpenWorkout(summary.id)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayCard(
    state: HomeUiState,
    onContinue: (String) -> Unit,
    onOpenDay: (ProgramDay) -> Unit,
    onStartFree: () -> Unit,
) {
    val active = state.activeSession
    val program = state.program
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            when {
                active != null -> {
                    Text(if (active.isPaused) "訓練已暫停" else "訓練進行中", style = MaterialTheme.typography.titleMedium)
                    Text(
                        listOfNotNull(active.title, "開始於 ${formatTime(active.startedAt)}").joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { onContinue(active.id) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Text("繼續訓練")
                    }
                }

                program != null && program.trainingDays.isNotEmpty() -> {
                    Text("今天要練哪一天？", style = MaterialTheme.typography.titleMedium)
                    Text(program.name, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    program.trainingDays.forEach { day ->
                        Card(
                            onClick = { onOpenDay(day) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        ) {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(day.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text(
                                    state.lastTrained[day.id]?.let { "上次：${formatDaysAgo(it)}" } ?: "還沒練過",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    TextButton(onClick = onStartFree, modifier = Modifier.fillMaxWidth()) { Text("自由訓練（不使用課表）") }
                }

                else -> {
                    Text("準備好了嗎？", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "到「課表」建立你的分化，例如胸+三頭／背+二頭／肩／腿，之後每次從這裡挑今天要練的那一天。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onStartFree, enabled = !state.loading, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Text("開始自由訓練")
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionSummaryCard(summary: SessionSummary, onClick: () -> Unit) {
    Card(modifier = Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp)) {
            Text(formatDateTime(summary.startedAt), style = MaterialTheme.typography.titleSmall)
            summary.title?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                summary.activeMillis?.let {
                    Stat("時長", formatDuration(it / 1000))
                }
                Stat("動作", summary.exerciseCount.toString())
                Stat("組數", summary.setCount.toString())
                Stat("總量", "${formatVolume(summary.volumeKg)} kg")
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun MissingPermissionsCard(askInSettings: Boolean, onFix: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("健康資料權限不完整", style = MaterialTheme.typography.titleSmall)
            Text(
                if (askInSettings) {
                    "系統已不再跳出授權視窗。請到 Health Connect 的應用程式權限，開啟健身助手的全部權限，訓練才能同步。"
                } else {
                    "部分權限沒有開啟，訓練可能無法同步到 Health Connect。"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = onFix, modifier = Modifier.padding(top = 8.dp)) {
                Text(if (askInSettings) "前往設定" else "授權")
            }
        }
    }
}

/** This app's page in Health Connect's permission settings, falling back to Health Connect's main settings. */
private fun openHealthConnectSettings(context: Context) {
    val appPermissions = Intent(ACTION_MANAGE_HEALTH_PERMISSIONS).putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName)
    runCatching { context.startActivity(appPermissions) }
        .recoverCatching { context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) }
}

private const val ACTION_MANAGE_HEALTH_PERMISSIONS = "android.health.connect.action.MANAGE_HEALTH_PERMISSIONS"

private const val HEALTH_CONNECT_STORE_URI =
    "market://details?id=com.google.android.apps.healthdata&url=healthconnect%3A%2F%2Fonboarding"
