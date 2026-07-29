package com.example.selftimer

import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Process
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.selftimer.data.AlarmConfigEntity
import com.example.selftimer.data.AppLimitRuleEntity
import com.example.selftimer.data.BackupPreview
import com.example.selftimer.data.DayMasks
import com.example.selftimer.data.ProfileEntity
import com.example.selftimer.data.SleepScheduleEntity
import com.example.selftimer.data.WhitelistAppEntity
import com.example.selftimer.domain.FormValidators
import com.example.selftimer.domain.ScheduleEngine
import com.example.selftimer.ui.ConfirmDialogState
import com.example.selftimer.ui.DetailState
import com.example.selftimer.ui.SelfTimerViewModel
import com.example.selftimer.ui.theme.SelfTimerAccent
import com.example.selftimer.ui.theme.SelfTimerPrimary
import com.example.selftimer.ui.theme.SelfTimerSecondary
import com.example.selftimer.ui.theme.SelfTimerSoftAccent
import com.example.selftimer.ui.theme.SelfTimerTheme
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SelfTimerTheme {
                val app = application as SelfTimerApplication
                val viewModel: SelfTimerViewModel = viewModel(factory = SelfTimerViewModel.Factory(app))
                SelfTimerApp(
                    viewModel = viewModel,
                    startInGate = intent?.getBooleanExtra(EXTRA_OPEN_SLEEP_GATE, false) == true,
                )
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_SLEEP_GATE = "open_sleep_gate"
    }
}

private sealed class Route(val value: String, val label: String, val icon: ImageVector) {
    data object Dashboard : Route("dashboard", "Home", Icons.Default.Home)
    data object Profiles : Route("profiles", "Profiles", Icons.Default.Tune)
    data object Gate : Route("gate", "Gate", Icons.Default.Lock)
    data object Stats : Route("stats", "Stats", Icons.Default.BarChart)
    data object Settings : Route("settings", "Settings", Icons.Default.Settings)
    data object Detail : Route("detail", "Detail", Icons.Default.Tune)
    data object Onboarding : Route("onboarding", "Setup", Icons.Default.Shield)
    data object Permissions : Route("permissions", "Permissions", Icons.Default.Shield)
}

@Composable
private fun SelfTimerApp(viewModel: SelfTimerViewModel, startInGate: Boolean) {
    val navController = rememberNavController()
    val onboardingCompleted by viewModel.onboardingCompleted.collectAsState()
    val startDestination = when {
        startInGate -> Route.Gate.value
        onboardingCompleted -> Route.Dashboard.value
        else -> Route.Onboarding.value
    }
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val navEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navEntry?.destination?.route
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeSnackbar()
    }

    LaunchedEffect(onboardingCompleted, startInGate) {
        if (onboardingCompleted && !startInGate) {
            navController.navigate(Route.Dashboard.value) {
                popUpTo(Route.Onboarding.value) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    DisposableEffect(lifecycleOwner, onboardingCompleted, currentRoute) {
        val observer = LifecycleEventObserver { _, event ->
            val canOpenGate = onboardingCompleted &&
                currentRoute != Route.Gate.value &&
                currentRoute != Route.Onboarding.value
            if (event == Lifecycle.Event.ON_RESUME && canOpenGate) {
                viewModel.checkSleepGateNow {
                    navController.navigate(Route.Gate.value) {
                        launchSingleTop = true
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (currentRoute != Route.Onboarding.value) {
                    SelfTimerBottomBar(navController)
                }
            },
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.padding(padding),
            ) {
                composable(Route.Dashboard.value) { DashboardScreen(viewModel, navController) }
                composable(Route.Profiles.value) { ProfilesScreen(viewModel, navController) }
                composable(Route.Detail.value) { ProfileDetailScreen(viewModel, navController) }
                composable(Route.Gate.value) { SleepGateScreen(viewModel) }
                composable(Route.Stats.value) { StatsScreen(viewModel) }
                composable(Route.Settings.value) { SettingsScreen(viewModel, navController) }
                composable(Route.Onboarding.value) { OnboardingScreen(viewModel, navController) }
                composable(Route.Permissions.value) { PermissionCenterScreen(viewModel, navController) }
            }
        }

        uiState.dialogState?.let { dialogState ->
            ConfirmDialog(
                state = dialogState,
                onDismiss = viewModel::dismissDialog,
                onConfirm = viewModel::confirmDialog,
            )
        }

        if (uiState.isBusy) {
            LoadingOverlay(uiState.busyMessage)
        }
    }
}

@Composable
private fun SelfTimerBottomBar(navController: NavHostController) {
    val items = listOf(Route.Dashboard, Route.Profiles, Route.Gate, Route.Stats, Route.Settings)
    val entry by navController.currentBackStackEntryAsState()
    val current = entry?.destination?.route

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        items.forEach { route ->
            NavigationBarItem(
                selected = current == route.value,
                onClick = {
                    navController.navigate(route.value) {
                        popUpTo(Route.Dashboard.value)
                        launchSingleTop = true
                    }
                },
                icon = { Icon(route.icon, contentDescription = route.label) },
                label = { Text(route.label, maxLines = 1) },
            )
        }
    }
}

@Composable
private fun DashboardScreen(viewModel: SelfTimerViewModel, navController: NavHostController) {
    val dashboard by viewModel.dashboard.collectAsState()
    val permissionStatus = rememberPermissionStatus()

    ScreenList {
        item {
            AppHero(
                title = "SelfTimer",
                subtitle = "Focus gate pribadi untuk tidur dan batas app.",
                icon = Icons.Default.Lock,
                trailing = {
                    StatusPill(
                        text = if (dashboard.activeProfile != null) "Aktif" else "Standby",
                        active = dashboard.activeProfile != null,
                    )
                },
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = SelfTimerPrimary),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Status sekarang", color = SelfTimerSoftAccent, style = MaterialTheme.typography.labelLarge)
                            Text(
                                dashboard.activeNowLabel,
                                color = Color.White,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (dashboard.overlap) {
                            StatusPill(text = "Overlap", active = true)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Next: ${dashboard.nextScheduleLabel}",
                            color = Color.White.copy(alpha = 0.86f),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${dashboard.profiles.count { it.isActive }} aktif",
                            color = SelfTimerSoftAccent,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Profiles",
                    value = "${dashboard.profiles.size}",
                    icon = Icons.Default.Tune,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Active",
                    value = "${dashboard.profiles.count { it.isActive }}",
                    icon = Icons.Default.Check,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            InfoCard {
                SectionTitle("Permissions")
                PermissionSummary(status = permissionStatus, onOpen = { navController.navigate(Route.Permissions.value) })
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { navController.navigate(Route.Profiles.value) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Tune, contentDescription = null)
                    Text(" Profiles")
                }
                OutlinedButton(onClick = { navController.navigate(Route.Gate.value) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Lock, contentDescription = null)
                    Text(" Test Gate")
                }
            }
        }
    }
}

@Composable
private fun OnboardingScreen(viewModel: SelfTimerViewModel, navController: NavHostController) {
    val pinState by viewModel.pinState.collectAsState()
    val profiles by viewModel.profiles.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val permissionStatus = rememberPermissionStatus()
    var pin by rememberSaveable { mutableStateOf("") }
    val pinError = FormValidators.validatePin(pin)
    val hasProfile = profiles.isNotEmpty()
    val canFinish = pinState.isConfigured && hasProfile && !uiState.isBusy

    ScreenList {
        item {
            AppHero(
                title = "Setup awal",
                subtitle = "Siapkan PIN, profile default, dan izin utama SelfTimer.",
                icon = Icons.Default.Shield,
                trailing = { StatusPill(if (canFinish) "Ready" else "Setup", active = canFinish) },
            )
        }
        item {
            InfoCard {
                SectionTitle("1. Emergency PIN")
                Text(
                    if (pinState.isConfigured) "PIN sudah tersimpan." else "PIN dipakai untuk membuka Sleep Gate setelah semua obstacle selesai.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!pinState.isConfigured) {
                    ValidatedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter(Char::isDigit).take(8) },
                        label = "PIN baru",
                        error = pinError,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            viewModel.setPin(pin)
                            pin = ""
                        },
                        enabled = pinError == null && !uiState.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Text(" Simpan PIN")
                    }
                }
            }
        }
        item {
            InfoCard {
                SectionTitle("2. Profile default")
                Text(
                    if (hasProfile) "Profile Weeknight sudah dibuat otomatis." else "Profile default akan dibuat otomatis saat app dibuka.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MiniMetric("Profiles", "${profiles.size}", Icons.Default.Tune, Modifier.weight(1f))
                    MiniMetric("Aktif", "${profiles.count { it.isActive }}", Icons.Default.Check, Modifier.weight(1f))
                }
            }
        }
        item {
            InfoCard {
                SectionTitle("3. Permissions")
                PermissionSummary(status = permissionStatus, onOpen = { navController.navigate(Route.Permissions.value) })
            }
        }
        item {
            Button(
                onClick = { viewModel.completeOnboarding() },
                enabled = canFinish,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Text(" Selesai setup")
            }
            if (!canFinish) {
                Text(
                    "Simpan PIN dulu. Permission bisa dilengkapi sekarang atau nanti dari Settings.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun PermissionCenterScreen(viewModel: SelfTimerViewModel, navController: NavHostController) {
    val context = LocalContext.current
    val status = rememberPermissionStatus()

    ScreenList {
        item {
            AppHero(
                title = "Permissions",
                subtitle = "Aktifkan izin agar schedule, statistik, dan alarm bekerja stabil.",
                icon = Icons.Default.Shield,
                trailing = { StatusPill(if (status.allGranted) "Lengkap" else "Perlu setup", active = status.allGranted) },
            )
        }
        item {
            PermissionActionCard(
                title = "Usage Access",
                description = "Dipakai untuk membaca durasi pemakaian app dan mengecek limit harian.",
                granted = status.usageAccess,
                icon = Icons.Default.BarChart,
                onOpen = { context.startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
            )
        }
        item {
            PermissionActionCard(
                title = "Notifications",
                description = "Dipakai untuk notifikasi Sleep Gate ketika jadwal tidur aktif.",
                granted = status.notifications,
                icon = Icons.Default.Notifications,
                onOpen = {
                    context.startActivity(
                        Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                },
            )
        }
        item {
            PermissionActionCard(
                title = "Exact Alarm",
                description = "Dipakai untuk menjadwalkan Sleep Gate dengan waktu yang lebih presisi.",
                granted = status.exactAlarm,
                icon = Icons.Default.Alarm,
                onOpen = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        context.startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                    } else {
                        viewModel.showMessage("Exact Alarm sudah tersedia di Android ini.")
                    }
                },
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { navController.popBackStack() }, modifier = Modifier.weight(1f)) {
                    Text("Kembali")
                }
                Button(onClick = { navController.navigate(Route.Settings.value) }, modifier = Modifier.weight(1f)) {
                    Text("Settings")
                }
            }
        }
    }
}

@Composable
private fun ProfilesScreen(viewModel: SelfTimerViewModel, navController: NavHostController) {
    val profiles by viewModel.profiles.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    var newName by rememberSaveable { mutableStateOf("") }
    val newNameError = if (newName.isBlank()) "Nama profile wajib diisi." else null

    ScreenList {
            item {
                AppHero(
                    title = "Profiles",
                    subtitle = "Kelola beberapa jadwal dan aktifkan sesuai kebutuhan.",
                    icon = Icons.Default.Tune,
                )
            }
            item {
                InfoCard {
                    SectionTitle("Profile baru")
                    ValidatedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = "Nama profile baru",
                        error = newNameError,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            viewModel.createProfile(newName) {
                                newName = ""
                                navController.navigate(Route.Detail.value)
                            }
                        },
                        enabled = newNameError == null && !uiState.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text(" Tambah profile")
                    }
                }
            }
            if (profiles.isEmpty()) {
                item {
                    EmptyCard("Belum ada profile. Buat satu profile dulu untuk mulai.")
                }
            }
            items(profiles, key = { it.id }) { profile ->
                ProfileRow(
                    profile = profile,
                    onToggle = { if (!uiState.isBusy) viewModel.setProfileActive(profile.id, it) },
                    onOpen = {
                        viewModel.selectProfile(profile.id)
                        navController.navigate(Route.Detail.value)
                    },
                )
            }
    }
}

@Composable
private fun ProfileRow(profile: ProfileEntity, onToggle: (Boolean) -> Unit, onOpen: () -> Unit) {
    ListItemCard(
        title = profile.name,
        subtitle = "${profile.obstacleCount} obstacle",
        icon = Icons.Default.Lock,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(text = if (profile.isActive) "On" else "Off", active = profile.isActive)
                Switch(checked = profile.isActive, onCheckedChange = onToggle)
                IconButton(onClick = onOpen) {
                    Icon(Icons.Default.Tune, contentDescription = "Edit")
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileDetailScreen(viewModel: SelfTimerViewModel, navController: NavHostController) {
    val detail by viewModel.detail.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val profile = detail.profile

    if (profile == null) {
        EmptyState("Pilih profile dulu dari halaman Profiles.")
        return
    }

    var name by remember(profile.id) { mutableStateOf(profile.name) }
    var active by remember(profile.id) { mutableStateOf(profile.isActive) }
    var obstacle by remember(profile.id) { mutableStateOf(profile.obstacleCount.toString()) }
    val schedule = detail.schedule ?: SleepScheduleEntity(profile.id, DayMasks.WEEKDAYS, 21 * 60, 5 * 60)
    val alarm = detail.alarm ?: AlarmConfigEntity(profile.id, true, 6 * 60)
    var dayMask by remember(profile.id, schedule.dayMask) { mutableIntStateOf(schedule.dayMask) }
    var start by remember(profile.id, schedule.startMinute) { mutableStateOf(ScheduleEngine.minutesToLabel(schedule.startMinute)) }
    var end by remember(profile.id, schedule.endMinute) { mutableStateOf(ScheduleEngine.minutesToLabel(schedule.endMinute)) }
    var alarmEnabled by remember(profile.id, alarm.enabled) { mutableStateOf(alarm.enabled) }
    var alarmTime by remember(profile.id, alarm.alarmMinute) { mutableStateOf(ScheduleEngine.minutesToLabel(alarm.alarmMinute)) }
    val validation = FormValidators.validateProfile(
        name = name,
        dayMask = dayMask,
        startLabel = start,
        endLabel = end,
        obstacleLabel = obstacle,
        alarmEnabled = alarmEnabled,
        alarmLabel = alarmTime,
    )
    val saveProfileAction = {
        val startMinute = ScheduleEngine.labelToMinutes(start) ?: schedule.startMinute
        val endMinute = ScheduleEngine.labelToMinutes(end) ?: schedule.endMinute
        val alarmMinute = ScheduleEngine.labelToMinutes(alarmTime) ?: alarm.alarmMinute
        viewModel.saveProfile(
            profile = profile,
            name = name,
            active = active,
            obstacleCount = obstacle.toIntOrNull() ?: 20,
            dayMask = dayMask,
            startMinute = startMinute,
            endMinute = endMinute,
            alarmEnabled = alarmEnabled,
            alarmMinute = alarmMinute,
        )
    }

    ScreenList {
        item {
            AppHero(
                title = "Profile Detail",
                subtitle = "Atur schedule, alarm, whitelist, dan app limit.",
                icon = Icons.Default.Tune,
                trailing = { StatusPill(text = if (active) "Aktif" else "Nonaktif", active = active) },
            )
        }
        item {
            InfoCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MiniMetric("Hari", ScheduleEngine.dayLabel(dayMask), Icons.Default.Check, Modifier.weight(1f))
                    MiniMetric("Gate", "${obstacle.ifBlank { "0" }}x", Icons.Default.Lock, Modifier.weight(1f))
                }
                Text(
                    "Tidur ${start.ifBlank { "--:--" }} sampai ${end.ifBlank { "--:--" }}",
                    style = MaterialTheme.typography.titleMedium,
                    color = SelfTimerPrimary,
                )
            }
        }
        item {
            InfoCard {
                SectionTitle("Basic")
                ValidatedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Nama profile",
                    error = validation.nameError,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Aktif", modifier = Modifier.weight(1f))
                    Switch(active, { active = it })
                }
                ValidatedTextField(
                    value = obstacle,
                    onValueChange = { obstacle = it.filter(Char::isDigit).take(2) },
                    label = "Jumlah obstacle",
                    error = validation.obstacleError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            InfoCard {
                SectionTitle("Sleep Schedule")
                DayPicker(dayMask) { dayMask = it }
                validation.dayError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ValidatedTextField(
                        value = start,
                        onValueChange = { start = it },
                        label = "Mulai",
                        error = validation.startError,
                        modifier = Modifier.weight(1f),
                    )
                    ValidatedTextField(
                        value = end,
                        onValueChange = { end = it },
                        label = "Selesai",
                        error = validation.endError,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text("Format jam: 21:00, 05:00")
            }
        }
        item {
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Alarm bawaan Android", Modifier.weight(1f))
                    Switch(alarmEnabled, { alarmEnabled = it })
                }
                ValidatedTextField(
                    value = alarmTime,
                    onValueChange = { alarmTime = it },
                    label = "Alarm",
                    error = validation.alarmError,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            Button(
                onClick = {
                    if (alarmEnabled) {
                        viewModel.requestConfirmation(
                            ConfirmDialogState(
                                title = "Simpan profile?",
                                message = "Alarm bawaan Android akan dibuka setelah profile tersimpan.",
                                confirmLabel = "Simpan",
                                onConfirm = saveProfileAction,
                            ),
                        )
                    } else {
                        saveProfileAction()
                    }
                },
                enabled = validation.isValid && !uiState.isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Text(" Simpan profile")
            }
        }
        item { LimitEditor(profile.id, detail.limits, viewModel) }
        item { WhitelistEditor(profile.id, detail.whitelist, viewModel) }
        item {
            OutlinedButton(
                onClick = {
                    viewModel.requestConfirmation(
                        ConfirmDialogState(
                            title = "Hapus profile?",
                            message = "Profile ${profile.name} dan semua schedule, whitelist, serta limit di dalamnya akan dihapus.",
                            confirmLabel = "Hapus",
                            destructive = true,
                            onConfirm = {
                                viewModel.deleteProfile(profile.id) { navController.navigate(Route.Profiles.value) }
                            },
                        ),
                    )
                },
                enabled = !uiState.isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Delete, contentDescription = null)
                Text(" Hapus profile")
            }
        }
    }
}

@Composable
private fun DayPicker(dayMask: Int, onChange: (Int) -> Unit) {
    val days = listOf(
        DayOfWeek.MONDAY to "Sen",
        DayOfWeek.TUESDAY to "Sel",
        DayOfWeek.WEDNESDAY to "Rab",
        DayOfWeek.THURSDAY to "Kam",
        DayOfWeek.FRIDAY to "Jum",
        DayOfWeek.SATURDAY to "Sab",
        DayOfWeek.SUNDAY to "Min",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        days.forEach { (day, label) ->
            val bit = dayToMask(day)
            FilterChip(
                selected = dayMask and bit != 0,
                onClick = {
                    val next = if (dayMask and bit != 0) dayMask and bit.inv() else dayMask or bit
                    onChange(next)
                },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun LimitEditor(profileId: Long, limits: List<AppLimitRuleEntity>, viewModel: SelfTimerViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    var label by rememberSaveable(profileId) { mutableStateOf("") }
    var packageName by rememberSaveable(profileId) { mutableStateOf("") }
    var minutes by rememberSaveable(profileId) { mutableStateOf("30") }
    val validation = FormValidators.validateLimit(label, packageName, minutes)

    InfoCard {
        SectionTitle("App Usage Limit")
        if (limits.isEmpty()) {
            Text("Belum ada limit app.")
        }
        limits.forEach { rule ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("${rule.label} - ${rule.limitMinutes} menit", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(
                    onClick = {
                        viewModel.requestConfirmation(
                            ConfirmDialogState(
                                title = "Hapus limit?",
                                message = "Limit ${rule.label} akan dihapus dari profile ini.",
                                confirmLabel = "Hapus",
                                destructive = true,
                                onConfirm = { viewModel.deleteLimit(rule.id) },
                            ),
                        )
                    },
                    enabled = !uiState.isBusy,
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Hapus limit")
                }
            }
        }
        ValidatedTextField(
            value = label,
            onValueChange = { label = it },
            label = "Label app",
            error = validation.error("label"),
            modifier = Modifier.fillMaxWidth(),
        )
        ValidatedTextField(
            value = packageName,
            onValueChange = { packageName = it },
            label = "Package name",
            error = validation.error("packageName"),
            modifier = Modifier.fillMaxWidth(),
        )
        ValidatedTextField(
            value = minutes,
            onValueChange = { minutes = it.filter(Char::isDigit).take(4) },
            label = "Limit menit",
            error = validation.error("minutes"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(
            onClick = {
                viewModel.addLimit(profileId, label, packageName, minutes.toIntOrNull() ?: 30)
                label = ""
                packageName = ""
            },
            enabled = validation.isValid && !uiState.isBusy,
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("Tambah limit")
        }
    }
}

@Composable
private fun WhitelistEditor(profileId: Long, whitelist: List<WhitelistAppEntity>, viewModel: SelfTimerViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    var label by rememberSaveable(profileId) { mutableStateOf("") }
    var packageName by rememberSaveable(profileId) { mutableStateOf("") }
    val validation = FormValidators.validateWhitelist(label, packageName)

    InfoCard {
        SectionTitle("Whitelist Apps")
        if (whitelist.isEmpty()) {
            Text("Belum ada whitelist tambahan.")
        }
        whitelist.forEach { app ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("${app.label} (${app.packageName})", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(
                    onClick = {
                        viewModel.requestConfirmation(
                            ConfirmDialogState(
                                title = "Hapus whitelist?",
                                message = "${app.label} akan dihapus dari whitelist profile ini.",
                                confirmLabel = "Hapus",
                                destructive = true,
                                onConfirm = { viewModel.deleteWhitelist(app.id) },
                            ),
                        )
                    },
                    enabled = !uiState.isBusy,
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Hapus whitelist")
                }
            }
        }
        ValidatedTextField(
            value = label,
            onValueChange = { label = it },
            label = "Label app",
            error = validation.error("label"),
            modifier = Modifier.fillMaxWidth(),
        )
        ValidatedTextField(
            value = packageName,
            onValueChange = { packageName = it },
            label = "Package name",
            error = validation.error("packageName"),
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(
            onClick = {
                viewModel.addWhitelist(profileId, label, packageName)
                label = ""
                packageName = ""
            },
            enabled = validation.isValid && !uiState.isBusy,
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("Tambah whitelist")
        }
    }
}

@Composable
private fun SleepGateScreen(viewModel: SelfTimerViewModel) {
    val profiles by viewModel.profiles.collectAsState()
    val pinState by viewModel.pinState.collectAsState()
    val obstacleCount = profiles.firstOrNull { it.isActive }?.obstacleCount ?: 20
    val messages = remember {
        listOf(
            "Yakin ingin melanjutkan?",
            "Nanggung loh, mending tidur.",
            "Besok kamu butuh energi.",
            "Ini cuma pengingat, bukan musuh.",
            "Tarik napas dulu 5 detik.",
            "Scroll bisa nunggu besok.",
            "Tidur sekarang, menang besok.",
        )
    }
    var step by rememberSaveable { mutableIntStateOf(1) }
    var delayLeft by rememberSaveable { mutableIntStateOf(0) }
    var buttonX by remember { mutableStateOf(0.45f) }
    var buttonY by remember { mutableStateOf(0.55f) }
    var pin by rememberSaveable { mutableStateOf("") }
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var pinMessage by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(delayLeft) {
        if (delayLeft > 0) {
            delay(1_000)
            delayLeft -= 1
            if (delayLeft == 0 && step <= obstacleCount) {
                step += 1
                buttonX = Random.nextFloat().coerceIn(0.08f, 0.78f)
                buttonY = Random.nextFloat().coerceIn(0.22f, 0.78f)
            }
        }
    }

    if (unlocked) {
        EmptyState("Gate terbuka. Gunakan waktu ini dengan sadar.")
        return
    }

    val animatedX by animateFloatAsState(
        targetValue = buttonX,
        animationSpec = tween(durationMillis = 450),
        label = "sleepGateButtonX",
    )
    val animatedY by animateFloatAsState(
        targetValue = buttonY,
        animationSpec = tween(durationMillis = 450),
        label = "sleepGateButtonY",
    )
    val progress by animateFloatAsState(
        targetValue = ((step - 1).coerceAtLeast(0).toFloat() / obstacleCount.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 350),
        label = "sleepGateProgress",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(SelfTimerPrimary, SelfTimerSecondary, Color(0xFF111827)),
                ),
            )
            .padding(24.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SelfTimerSoftAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = SelfTimerSoftAccent)
                }
                Column {
                    Text("Sleep Gate", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("Obstacle ${step.coerceAtMost(obstacleCount)} / $obstacleCount", color = SelfTimerSoftAccent)
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(8.dp)),
                color = SelfTimerAccent,
                trackColor = Color.White.copy(alpha = 0.18f),
            )
        }

        if (step <= obstacleCount) {
            val label = if (delayLeft > 0) "Tunggu ${delayLeft}s" else messages[(step - 1) % messages.size]
            Card(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.10f)),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Kalau memang perlu buka, selesaikan semua langkah dulu.", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text("Tombol akan pindah posisi setiap berhasil diklik.", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(
                onClick = { if (delayLeft == 0) delayLeft = 5 },
                enabled = delayLeft == 0,
                modifier = Modifier.offset(x = maxWidth * animatedX, y = maxHeight * animatedY),
                colors = ButtonDefaults.buttonColors(containerColor = SelfTimerAccent),
            ) {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Masukkan PIN emergency", color = Color.White, style = MaterialTheme.typography.titleLarge)
                ValidatedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(8) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    label = if (pinState.isConfigured) "PIN" else "PIN belum diset",
                )
                Button(onClick = {
                    if (!pinState.isConfigured) {
                        unlocked = true
                    } else {
                        viewModel.verifyPin(pin) { ok ->
                            unlocked = ok
                            pinMessage = if (ok) "" else "PIN salah."
                        }
                    }
                }, enabled = !pinState.isConfigured || FormValidators.validatePin(pin) == null) {
                    Icon(Icons.Default.Shield, contentDescription = null)
                    Text(" Unlock")
                }
                if (pinMessage.isNotBlank()) Text(pinMessage, color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

@Composable
private fun StatsScreen(viewModel: SelfTimerViewModel) {
    val stats by viewModel.stats.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    var label by rememberSaveable { mutableStateOf("") }
    var packageName by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("30") }
    var reached by rememberSaveable { mutableStateOf(false) }
    val validation = FormValidators.validateManualStat(label, packageName, minutes)

    ScreenList {
        item {
            AppHero(
                title = "Stats",
                subtitle = "Pantau penggunaan app dan limit harian.",
                icon = Icons.Default.BarChart,
                trailing = { StatusPill("${stats.size} item", active = stats.isNotEmpty()) },
            )
        }
        item {
            Button(
                onClick = { viewModel.refreshUsageStats() },
                enabled = !uiState.isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.BarChart, contentDescription = null)
                Text(" Refresh dari Usage Access")
            }
        }
        item {
            InfoCard {
                SectionTitle("Tambah stat manual")
                ValidatedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = "Label app",
                    error = validation.error("label"),
                    modifier = Modifier.fillMaxWidth(),
                )
                ValidatedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = "Package name",
                    error = validation.error("packageName"),
                    modifier = Modifier.fillMaxWidth(),
                )
                ValidatedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit).take(4) },
                    label = "Durasi menit",
                    error = validation.error("minutes"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(reached, { reached = it })
                    Text("Limit tercapai")
                }
                Button(
                    onClick = {
                        viewModel.addManualStat(label, packageName, minutes.toIntOrNull() ?: 0, reached)
                        label = ""
                        packageName = ""
                    },
                    enabled = validation.isValid && !uiState.isBusy,
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(" Tambah stat")
                }
            }
        }
        if (stats.isEmpty()) {
            item {
                EmptyCard("Belum ada statistik. Refresh dari Usage Access atau tambah stat manual.")
            }
        }
        items(stats, key = { it.id }) { stat ->
            ListItemCard(
                title = stat.label,
                subtitle = "${stat.dateKey} - ${stat.usedMinutes} menit",
                icon = Icons.Default.BarChart,
                trailing = {
                    if (stat.limitReached) {
                        StatusPill("Limit", active = true)
                    } else {
                        StatusPill("Normal", active = false)
                    }
                },
            )
        }
    }
}

@Composable
private fun SettingsScreen(viewModel: SelfTimerViewModel, navController: NavHostController) {
    val context = LocalContext.current
    val pinState by viewModel.pinState.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val permissionStatus = rememberPermissionStatus()
    var pin by rememberSaveable { mutableStateOf("") }
    var backup by rememberSaveable { mutableStateOf("") }
    var backupPreview by remember { mutableStateOf<BackupPreview?>(null) }
    var resetPin by rememberSaveable { mutableStateOf("") }
    val pinError = FormValidators.validatePin(pin)
    val backupError = FormValidators.validateBackupJson(backup)
    val resetPinError = FormValidators.validatePin(resetPin)
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    output.write(backup.toByteArray())
                } ?: error("Output file tidak tersedia.")
            }.onSuccess {
                viewModel.showMessage("Backup tersimpan ke file.")
            }.onFailure {
                viewModel.showMessage("Backup gagal ditulis ke file.")
            }
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("File tidak bisa dibaca.")
            }.onSuccess { text ->
                backup = text
                backupPreview = null
                viewModel.previewBackup(text) { backupPreview = it }
            }.onFailure {
                viewModel.showMessage("File backup gagal dibaca.")
            }
        }
    }

    ScreenList {
        item {
            AppHero(
                title = "Settings",
                subtitle = "PIN, permission, dan backup config.",
                icon = Icons.Default.Settings,
            )
        }
        item {
            InfoCard {
                SectionTitle("Emergency PIN")
                Text(if (pinState.isConfigured) "PIN sudah diset." else "PIN belum diset.")
                ValidatedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(8) },
                    label = "PIN baru",
                    error = pinError,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        val savePin = {
                            viewModel.setPin(pin)
                            pin = ""
                        }
                        if (pinState.isConfigured) {
                            viewModel.requestConfirmation(
                                ConfirmDialogState(
                                    title = "Ganti PIN?",
                                    message = "PIN emergency lama akan diganti dengan PIN baru.",
                                    confirmLabel = "Ganti PIN",
                                    onConfirm = savePin,
                                ),
                            )
                        } else {
                            savePin()
                        }
                    },
                    enabled = pinError == null && !uiState.isBusy,
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Text(" Simpan PIN")
                }
            }
        }
        item {
            InfoCard {
                SectionTitle("Permissions")
                PermissionSummary(status = permissionStatus, onOpen = { navController.navigate(Route.Permissions.value) })
            }
        }
        item {
            InfoCard {
                SectionTitle("Onboarding")
                Text("Reset onboarding kalau ingin melihat ulang setup awal.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(
                    onClick = {
                        viewModel.requestConfirmation(
                            ConfirmDialogState(
                                title = "Reset onboarding?",
                                message = "Setup awal akan muncul lagi saat app dibuka.",
                                confirmLabel = "Reset",
                                onConfirm = { viewModel.resetOnboarding() },
                            ),
                        )
                    },
                    enabled = !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Reset onboarding")
                }
            }
        }
        item {
            InfoCard {
                SectionTitle("Backup JSON")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            viewModel.exportBackup {
                                backup = it
                                backupPreview = null
                            }
                        },
                        enabled = !uiState.isBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Export text")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.exportBackup {
                                backup = it
                                backupPreview = null
                                exportBackupLauncher.launch("selftimer-backup-${System.currentTimeMillis()}.json")
                            }
                        },
                        enabled = !uiState.isBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Export file")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                        enabled = !uiState.isBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Pilih file")
                    }
                    OutlinedButton(
                        onClick = { viewModel.previewBackup(backup) { backupPreview = it } },
                        enabled = backupError == null && !uiState.isBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Preview")
                    }
                }
                backupPreview?.let { preview ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("Preview import", style = MaterialTheme.typography.titleMedium)
                        Text(preview.summary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${preview.activeProfileCount} profile aktif, ${preview.scheduleCount} schedule, ${preview.alarmCount} alarm",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Button(
                    onClick = {
                        val preview = backupPreview ?: return@Button
                        viewModel.requestConfirmation(
                            ConfirmDialogState(
                                title = "Import backup?",
                                message = "Config sekarang akan diganti dengan ${preview.summary}.",
                                confirmLabel = "Import",
                                destructive = true,
                                onConfirm = {
                                    viewModel.importBackup(backup) { success ->
                                        if (success) backupPreview = null
                                    }
                                },
                            ),
                        )
                    },
                    enabled = backupPreview != null && backupError == null && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Import backup")
                }
                ValidatedTextField(
                    value = backup,
                    onValueChange = {
                        backup = it
                        backupPreview = null
                    },
                    label = "JSON backup",
                    error = backupError,
                    singleLine = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                )
            }
        }
        item {
            InfoCard {
                SectionTitle("Reset data lokal")
                Text(
                    "Menghapus semua profile, schedule, whitelist, limit, dan stats lalu membuat ulang default Weeknight. PIN tetap disimpan.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ValidatedTextField(
                    value = resetPin,
                    onValueChange = { resetPin = it.filter(Char::isDigit).take(8) },
                    label = "Konfirmasi PIN",
                    error = if (pinState.isConfigured) resetPinError else "Set PIN dulu sebelum reset data.",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        viewModel.requestConfirmation(
                            ConfirmDialogState(
                                title = "Reset semua data?",
                                message = "Data lokal akan direset ke default Weeknight. Aksi ini tidak bisa dibatalkan.",
                                confirmLabel = "Reset data",
                                destructive = true,
                                onConfirm = {
                                    viewModel.resetLocalData(resetPin) { success ->
                                        if (success) resetPin = ""
                                    }
                                },
                            ),
                        )
                    },
                    enabled = pinState.isConfigured && resetPinError == null && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Reset data")
                }
            }
        }
    }
}

@Composable
private fun SettingsButton(label: String, icon: ImageVector, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Icon(icon, contentDescription = null)
        Text(" $label")
    }
}

@Composable
private fun Header(title: String, subtitle: String) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun InfoCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun ScreenList(
    modifier: Modifier = Modifier,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
private fun AppHero(
    title: String,
    subtitle: String,
    icon: ImageVector,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SelfTimerPrimary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = SelfTimerSoftAccent)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        trailing?.invoke()
    }
}

@Composable
private fun StatusPill(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val background = if (active) SelfTimerSoftAccent else MaterialTheme.colorScheme.surfaceVariant
    val content = if (active) SelfTimerPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (active) SelfTimerAccent else MaterialTheme.colorScheme.outline),
        )
        Text(text, color = content, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun IconBadge(icon: ImageVector, color: Color = SelfTimerPrimary) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun MetricTile(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    InfoCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconBadge(icon)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconBadge(icon, SelfTimerSecondary)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ListItemCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    trailing: @Composable () -> Unit,
) {
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(icon, SelfTimerSecondary)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            trailing()
        }
    }
}

@Composable
private fun EmptyCard(message: String) {
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconBadge(Icons.Default.Check, MaterialTheme.colorScheme.onSurfaceVariant)
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ModernDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
}

@Composable
private fun ConfirmDialog(
    state: ConfirmDialogState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(state.title) },
        text = { Text(state.message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (state.destructive) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) {
                Text(state.confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(state.dismissLabel)
            }
        },
    )
}

@Composable
private fun LoadingOverlay(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.36f)),
        contentAlignment = Alignment.Center,
    ) {
        Card(shape = RoundedCornerShape(8.dp)) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator()
                Text(message.ifBlank { "Memproses..." })
            }
        }
    }
}

@Composable
private fun ValidatedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        modifier = modifier,
        singleLine = singleLine,
    )
}

@Composable
private fun EmptyState(message: String) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(message, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun StatusRow(label: String, granted: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        IconBadge(
            icon = if (granted) Icons.Default.Check else Icons.Default.Close,
            color = if (granted) SelfTimerPrimary else MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.width(10.dp))
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        StatusPill(if (granted) "OK" else "Perlu izin", active = granted)
    }
}

@Composable
private fun rememberPermissionStatus(): PermissionStatus {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var status by remember { mutableStateOf(PermissionStatus.from(context)) }

    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = PermissionStatus.from(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return status
}

@Composable
private fun PermissionSummary(status: PermissionStatus, onOpen: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StatusRow("Usage Access", status.usageAccess)
        StatusRow("Notifications", status.notifications)
        StatusRow("Exact Alarm", status.exactAlarm)
        OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Shield, contentDescription = null)
            Text(" Kelola permissions")
        }
    }
}

@Composable
private fun PermissionActionCard(
    title: String,
    description: String,
    granted: Boolean,
    icon: ImageVector,
    onOpen: () -> Unit,
) {
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(icon, if (granted) SelfTimerPrimary else SelfTimerAccent)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            StatusPill(if (granted) "OK" else "Setup", active = granted)
        }
        Button(
            onClick = onOpen,
            enabled = !granted,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (granted) "Sudah aktif" else "Buka Settings")
        }
    }
}

private data class PermissionStatus(
    val usageAccess: Boolean,
    val notifications: Boolean,
    val exactAlarm: Boolean,
) {
    val allGranted: Boolean
        get() = usageAccess && notifications && exactAlarm

    companion object {
        fun from(context: Context): PermissionStatus {
            val appOps = context.getSystemService(AppOpsManager::class.java)
            val usage = appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            ) == AppOpsManager.MODE_ALLOWED
            val notifications = NotificationManagerCompat.from(context).areNotificationsEnabled()
            val alarmManager = context.getSystemService(AlarmManager::class.java)
            val exactAlarm = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            return PermissionStatus(usage, notifications, exactAlarm)
        }
    }
}

private fun dayToMask(day: DayOfWeek): Int = when (day) {
    DayOfWeek.MONDAY -> DayMasks.MONDAY
    DayOfWeek.TUESDAY -> DayMasks.TUESDAY
    DayOfWeek.WEDNESDAY -> DayMasks.WEDNESDAY
    DayOfWeek.THURSDAY -> DayMasks.THURSDAY
    DayOfWeek.FRIDAY -> DayMasks.FRIDAY
    DayOfWeek.SATURDAY -> DayMasks.SATURDAY
    DayOfWeek.SUNDAY -> DayMasks.SUNDAY
}
