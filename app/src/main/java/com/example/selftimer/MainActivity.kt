package com.example.selftimer

import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.selftimer.data.AlarmConfigEntity
import com.example.selftimer.data.AppLimitRuleEntity
import com.example.selftimer.data.DayMasks
import com.example.selftimer.data.ProfileEntity
import com.example.selftimer.data.SleepScheduleEntity
import com.example.selftimer.data.WhitelistAppEntity
import com.example.selftimer.domain.ScheduleEngine
import com.example.selftimer.ui.DetailState
import com.example.selftimer.ui.SelfTimerViewModel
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
}

@Composable
private fun SelfTimerApp(viewModel: SelfTimerViewModel, startInGate: Boolean) {
    val navController = rememberNavController()
    val startDestination = if (startInGate) Route.Gate.value else Route.Dashboard.value

    Scaffold(
        bottomBar = {
            SelfTimerBottomBar(navController)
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
            composable(Route.Settings.value) { SettingsScreen(viewModel) }
        }
    }
}

@Composable
private fun SelfTimerBottomBar(navController: NavHostController) {
    val items = listOf(Route.Dashboard, Route.Profiles, Route.Gate, Route.Stats, Route.Settings)
    val entry by navController.currentBackStackEntryAsState()
    val current = entry?.destination?.route

    NavigationBar {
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
    val context = LocalContext.current
    val permissionStatus = remember { PermissionStatus.from(context) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Header(title = "SelfTimer", subtitle = "Profile aktif, sleep schedule, dan gate pribadi.")
        }
        item {
            InfoCard {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Status sekarang", style = MaterialTheme.typography.labelLarge)
                        Text(dashboard.activeNowLabel, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                    if (dashboard.overlap) {
                        AssistChip(onClick = {}, label = { Text("Overlap") })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Jadwal berikutnya: ${dashboard.nextScheduleLabel}")
                Text("Profile aktif: ${dashboard.profiles.count { it.isActive }} / ${dashboard.profiles.size}")
            }
        }
        item {
            SectionTitle("Permissions")
            StatusRow("Usage Access", permissionStatus.usageAccess)
            StatusRow("Notifications", permissionStatus.notifications)
            StatusRow("Exact Alarm", permissionStatus.exactAlarm)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { navController.navigate(Route.Profiles.value) }) {
                    Icon(Icons.Default.Tune, contentDescription = null)
                    Text(" Profiles")
                }
                OutlinedButton(onClick = { navController.navigate(Route.Gate.value) }) {
                    Icon(Icons.Default.Lock, contentDescription = null)
                    Text(" Test Gate")
                }
            }
        }
    }
}

@Composable
private fun ProfilesScreen(viewModel: SelfTimerViewModel, navController: NavHostController) {
    val profiles by viewModel.profiles.collectAsState()
    var newName by rememberSaveable { mutableStateOf("") }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = {
                viewModel.createProfile(newName.ifBlank { "Profile baru" }) {
                    newName = ""
                    navController.navigate(Route.Detail.value)
                }
            }) {
                Icon(Icons.Default.Add, contentDescription = "Tambah profile")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Header("Profiles", "Tambah, hapus, aktifkan, atau edit sleep schedule.")
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Nama profile baru") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
            items(profiles, key = { it.id }) { profile ->
                ProfileRow(
                    profile = profile,
                    onToggle = { viewModel.setProfileActive(profile.id, it) },
                    onOpen = {
                        viewModel.selectProfile(profile.id)
                        navController.navigate(Route.Detail.value)
                    },
                )
            }
        }
    }
}

@Composable
private fun ProfileRow(profile: ProfileEntity, onToggle: (Boolean) -> Unit, onOpen: () -> Unit) {
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(profile.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${profile.obstacleCount} obstacle", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = profile.isActive, onCheckedChange = onToggle)
            IconButton(onClick = onOpen) {
                Icon(Icons.Default.Tune, contentDescription = "Edit")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileDetailScreen(viewModel: SelfTimerViewModel, navController: NavHostController) {
    val detail by viewModel.detail.collectAsState()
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Header("Profile Detail", "Atur jadwal, alarm, whitelist, dan app limit.") }
        item {
            InfoCard {
                OutlinedTextField(name, { name = it }, label = { Text("Nama profile") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Aktif", modifier = Modifier.weight(1f))
                    Switch(active, { active = it })
                }
                OutlinedTextField(
                    value = obstacle,
                    onValueChange = { obstacle = it.filter(Char::isDigit).take(2) },
                    label = { Text("Jumlah obstacle") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        }
        item {
            InfoCard {
                SectionTitle("Sleep Schedule")
                DayPicker(dayMask) { dayMask = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(start, { start = it }, label = { Text("Mulai") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(end, { end = it }, label = { Text("Selesai") }, modifier = Modifier.weight(1f), singleLine = true)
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
                OutlinedTextField(alarmTime, { alarmTime = it }, label = { Text("Alarm") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }
        item {
            Button(
                onClick = {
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
                },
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
                onClick = { viewModel.deleteProfile(profile.id) { navController.navigate(Route.Profiles.value) } },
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
    var label by rememberSaveable(profileId) { mutableStateOf("") }
    var packageName by rememberSaveable(profileId) { mutableStateOf("") }
    var minutes by rememberSaveable(profileId) { mutableStateOf("30") }

    InfoCard {
        SectionTitle("App Usage Limit")
        limits.forEach { rule ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("${rule.label} - ${rule.limitMinutes} menit", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { viewModel.deleteLimit(rule.id) }) {
                    Icon(Icons.Default.Close, contentDescription = "Hapus limit")
                }
            }
        }
        OutlinedTextField(label, { label = it }, label = { Text("Label app") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(packageName, { packageName = it }, label = { Text("Package name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(
            minutes,
            { minutes = it.filter(Char::isDigit).take(4) },
            label = { Text("Limit menit") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        TextButton(onClick = {
            viewModel.addLimit(profileId, label, packageName, minutes.toIntOrNull() ?: 30)
            label = ""
            packageName = ""
        }) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("Tambah limit")
        }
    }
}

@Composable
private fun WhitelistEditor(profileId: Long, whitelist: List<WhitelistAppEntity>, viewModel: SelfTimerViewModel) {
    var label by rememberSaveable(profileId) { mutableStateOf("") }
    var packageName by rememberSaveable(profileId) { mutableStateOf("") }

    InfoCard {
        SectionTitle("Whitelist Apps")
        whitelist.forEach { app ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("${app.label} (${app.packageName})", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { viewModel.deleteWhitelist(app.id) }) {
                    Icon(Icons.Default.Close, contentDescription = "Hapus whitelist")
                }
            }
        }
        OutlinedTextField(label, { label = it }, label = { Text("Label app") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(packageName, { packageName = it }, label = { Text("Package name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        TextButton(onClick = {
            viewModel.addWhitelist(profileId, label, packageName)
            label = ""
            packageName = ""
        }) {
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primary)
            .padding(24.dp),
    ) {
        Column {
            Text("Sleep Gate", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("Obstacle ${step.coerceAtMost(obstacleCount)} / $obstacleCount", color = MaterialTheme.colorScheme.tertiary)
        }

        if (step <= obstacleCount) {
            val label = if (delayLeft > 0) "Tunggu ${delayLeft}s" else messages[(step - 1) % messages.size]
            Button(
                onClick = {
                    if (delayLeft == 0) delayLeft = 5
                },
                enabled = delayLeft == 0,
                modifier = Modifier.offset(x = maxWidth * buttonX, y = maxHeight * buttonY),
            ) {
                Text(label)
            }
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Masukkan PIN emergency", color = Color.White, style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(8) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    label = { Text(if (pinState.isConfigured) "PIN" else "PIN belum diset, isi bebas lalu set di Settings") },
                    singleLine = true,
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
                }) {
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
    var label by rememberSaveable { mutableStateOf("") }
    var packageName by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("30") }
    var reached by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Header("Stats", "Statistik sederhana dan input manual untuk V1.") }
        item {
            Button(onClick = { viewModel.refreshUsageStats() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.BarChart, contentDescription = null)
                Text(" Refresh dari Usage Access")
            }
        }
        item {
            InfoCard {
                OutlinedTextField(label, { label = it }, label = { Text("Label app") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(packageName, { packageName = it }, label = { Text("Package name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit).take(4) }, label = { Text("Durasi menit") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(reached, { reached = it })
                    Text("Limit tercapai")
                }
                Button(onClick = {
                    viewModel.addManualStat(label, packageName.ifBlank { "manual.${label.lowercase()}" }, minutes.toIntOrNull() ?: 0, reached)
                    label = ""
                    packageName = ""
                }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(" Tambah stat")
                }
            }
        }
        items(stats, key = { it.id }) { stat ->
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stat.label, fontWeight = FontWeight.Bold)
                        Text("${stat.dateKey} - ${stat.usedMinutes} menit")
                    }
                    if (stat.limitReached) Icon(Icons.Default.Check, contentDescription = "Limit tercapai")
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(viewModel: SelfTimerViewModel) {
    val context = LocalContext.current
    val pinState by viewModel.pinState.collectAsState()
    var pin by rememberSaveable { mutableStateOf("") }
    var backup by rememberSaveable { mutableStateOf("") }
    var importStatus by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Header("Settings", "PIN, permission, dan backup config.") }
        item {
            InfoCard {
                SectionTitle("Emergency PIN")
                Text(if (pinState.isConfigured) "PIN sudah diset." else "PIN belum diset.")
                OutlinedTextField(
                    pin,
                    { pin = it.filter(Char::isDigit).take(8) },
                    label = { Text("PIN baru") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Button(onClick = {
                    viewModel.setPin(pin)
                    pin = ""
                }) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Text(" Simpan PIN")
                }
            }
        }
        item {
            InfoCard {
                SectionTitle("Permissions")
                SettingsButton("Usage Access", Icons.Default.BarChart) {
                    context.startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }
                SettingsButton("Notifications", Icons.Default.Notifications) {
                    context.startActivity(
                        Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                }
                SettingsButton("Exact Alarm", Icons.Default.Alarm) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        context.startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                    }
                }
            }
        }
        item {
            InfoCard {
                SectionTitle("Backup JSON")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.exportBackup { backup = it } }) {
                        Text("Export")
                    }
                    OutlinedButton(onClick = { viewModel.importBackup(backup) { importStatus = if (it) "Import berhasil." else "Import gagal." } }) {
                        Text("Import")
                    }
                }
                OutlinedTextField(
                    backup,
                    { backup = it },
                    label = { Text("JSON backup") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                )
                if (importStatus.isNotBlank()) Text(importStatus)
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
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun InfoCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(message, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun StatusRow(label: String, granted: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Icon(
            imageVector = if (granted) Icons.Default.Check else Icons.Default.Close,
            contentDescription = null,
            tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )
        Text(" $label", modifier = Modifier.weight(1f))
        Text(if (granted) "OK" else "Perlu izin")
    }
}

private data class PermissionStatus(
    val usageAccess: Boolean,
    val notifications: Boolean,
    val exactAlarm: Boolean,
) {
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
