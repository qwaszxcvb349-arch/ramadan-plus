package com.ramadanplus.ui.worship

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.ramadanplus.core.prayer.PrayerCalculator
import com.ramadanplus.core.prayer.PrayerSchedule
import com.ramadanplus.prayer.AdhanPlanner
import com.ramadanplus.prayer.AdhanScheduler
import com.ramadanplus.prayer.PrayerCities
import com.ramadanplus.prayer.PrayerCity
import com.ramadanplus.prayer.PrayerCityStore
import com.ramadanplus.prayer.PrayerNames
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.delay

/**
 * The prayer times screen: today's five times for the chosen city, the next one counting down, and
 * the adhan switch.
 *
 * Everything is computed on the device by the Egyptian General Authority angles, so the screen works
 * with no network. What the screen cannot do without the person's help - notifications and exact
 * alarms - is stated plainly with a button to fix it, instead of a switch that silently does nothing.
 */
@Composable
fun PrayerTimesScreen() {
    val context = LocalContext.current
    val store = remember { PrayerCityStore(context) }
    var city by remember { mutableStateOf(store.city()) }
    var adhanOn by remember { mutableStateOf(store.adhanEnabled()) }
    var pickingCity by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var showingAdhanSettings by remember { mutableStateOf(false) }
    var notificationsOn by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var exactAllowed by remember { mutableStateOf(exactAlarmsAllowed(context)) }
    // Coming back from the settings screen re-reads the master switch, so the label is never stale.
    LaunchedEffect(showingAdhanSettings) { adhanOn = store.adhanEnabled() }

    // One tick a second keeps the countdown honest; the prayer times themselves are recomputed only
    // when the city or the day changes.
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    // The per-prayer choices live on their own screen; this one only links to it, so there is one
    // adhan switch in the app rather than two that can disagree.
    if (showingAdhanSettings) {
        Column(modifier = Modifier.fillMaxSize()) {
            TextButton(onClick = { showingAdhanSettings = false }, modifier = Modifier.testTag("adhan_settings_back")) {
                Text("رجوع")
            }
            com.ramadanplus.adhan.AdhanSettingsScreen()
        }
        return
    }

    val day = remember(city, now / 60_000) { dayKey(now) }
    val today = remember(city, day) { scheduleFor(city, now) }
    val tomorrow = remember(city, day) { scheduleFor(city, now + DAY_MS) }
    val next = remember(today, tomorrow, now) { AdhanPlanner.next(today, tomorrow, now) }
    val currentName = today.currentAt(now)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .testTag("screen_prayer_times"),
    ) {
        Text(
            text = "مواقيت الصلاة",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { pickingCity = true }
                .padding(vertical = 8.dp)
                .testTag("prayer_city"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "المدينة: ${city.nameAr}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "تغيير",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = if (next != null) "الصلاة القادمة: ${PrayerNames.arabic(next.name)}" else "انتهت صلوات اليوم",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("prayer_next"),
                )
                if (next != null) {
                    Text(
                        text = "${clockTime(next.atMillis)} · بعد ${remaining(next.atMillis - now)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("prayer_countdown"),
                    )
                }
            }
        }

        Text(
            text = "مواقيت اليوم",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
        )
        today.all().forEach { prayer ->
            val isNext = next != null && next.name == prayer.name
            val isCurrent = currentName == prayer.name
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isNext) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.background,
                    )
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .testTag("prayer_row_${prayer.name.name}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = PrayerNames.arabic(prayer.name) + if (isCurrent) " · الآن" else "",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = clockTime(prayer.epochMillis),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("prayer_time_${prayer.name.name}"),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showingAdhanSettings = true }
                .padding(top = 16.dp, bottom = 8.dp)
                .testTag("adhan_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (adhanOn) "الأذان: مفعّل" else "الأذان: متوقف",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "اختر لكل صلاة: رنين أو إشعار صامت أو إيقاف. لا يوجد تسجيل أذان مضاف، والتنبيه يستخدم صوت المنبه في الهاتف.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "الإعدادات",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (!notificationsOn) {
            WarningLine(
                text = "الإشعارات موقوفة لهذا التطبيق، فلن يظهر تنبيه الأذان.",
                action = "افتح إعدادات الإشعارات",
                tag = "prayer_notifications_warning",
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                },
            )
        }
        if (!exactAllowed) {
            WarningLine(
                text = "الهاتف لا يسمح بالمنبهات الدقيقة لهذا التطبيق، فقد يتأخر التنبيه دقائق.",
                action = "اسمح بالمنبهات الدقيقة",
                tag = "prayer_exact_warning",
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                .setData(Uri.parse("package:${context.packageName}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
            )
        }

        Text(
            text = "تُحسب المواقيت على الجهاز بلا إنترنت، بزوايا الهيئة المصرية العامة للمساحة (١٩٫٥ و١٧٫٥ درجة). " +
                "الوقت المعروض هو وقت المدينة المختارة، لا موقعك الحالي.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 16.dp).testTag("prayer_method_note"),
        )
    }

    if (pickingCity) {
        CityDialog(
            current = city,
            onDismiss = { pickingCity = false },
            onPick = { picked ->
                city = picked
                store.save(picked)
                pickingCity = false
                AdhanScheduler.scheduleNext(context)
            },
        )
    }
}

@Composable
private fun WarningLine(text: String, action: String, tag: String, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag(tag)) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onClick) { Text(action) }
    }
}

@Composable
private fun CityDialog(current: PrayerCity, onDismiss: () -> Unit, onPick: (PrayerCity) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر المدينة") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 380.dp).testTag("city_list")) {
                items(PrayerCities.all, key = { it.id }) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(entry) }
                            .padding(vertical = 12.dp)
                            .testTag("city_${entry.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = entry.nameAr,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (entry.id == current.id) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onBackground,
                        )
                        if (entry.id == current.id) {
                            Text("المختارة", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}

private const val DAY_MS = 24L * 60 * 60 * 1000

private fun dayKey(nowMillis: Long): Int {
    val calendar = Calendar.getInstance().apply { timeInMillis = nowMillis }
    return calendar.get(Calendar.YEAR) * 1000 + calendar.get(Calendar.DAY_OF_YEAR)
}

private fun scheduleFor(city: PrayerCity, nowMillis: Long): PrayerSchedule {
    val calendar = Calendar.getInstance(TimeZone.getDefault()).apply { timeInMillis = nowMillis }
    return PrayerCalculator.forDate(
        city.latitude,
        city.longitude,
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
    )
}

/** The prayer times as the person's own clock shows them, with Arabic-Indic digits. */
private fun clockTime(epochMillis: Long): String {
    val format = SimpleDateFormat("HH:mm", Locale.US)
    return arabicDigits(format.format(Date(epochMillis)))
}

private fun remaining(millis: Long): String {
    val safe = millis.coerceAtLeast(0)
    val hours = safe / 3_600_000
    val minutes = (safe % 3_600_000) / 60_000
    return when {
        hours > 0 -> arabicDigits("$hours س $minutes د")
        else -> arabicDigits("$minutes د")
    }
}

private fun arabicDigits(text: String): String = text.map { character ->
    if (character in '0'..'9') '٠' + (character - '0') else character
}.joinToString("")

private fun exactAlarmsAllowed(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
}
