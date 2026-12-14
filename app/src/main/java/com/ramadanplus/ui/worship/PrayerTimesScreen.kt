package com.ramadanplus.ui.worship

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.ramadanplus.ui.nav.AppDeps
import com.ramadanplus.core.prayer.PrayerCalculator
import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.core.prayer.PrayerSchedule
import com.ramadanplus.core.prayer.PrayerSettings
import com.ramadanplus.prayer.AdhanPlanner
import com.ramadanplus.prayer.AdhanScheduler
import com.ramadanplus.prayer.MealReminders
import com.ramadanplus.prayer.QadrReminders
import com.ramadanplus.prayer.Reminders
import com.ramadanplus.prayer.PrayerSettingsStore
import com.ramadanplus.prayer.PrayerCities
import com.ramadanplus.prayer.PrayerCity
import com.ramadanplus.prayer.PrayerCityStore
import com.ramadanplus.prayer.PrayerDay
import com.ramadanplus.prayer.PrayerNames
import com.ramadanplus.core.design.Space
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.delay
import com.ramadanplus.ui.text.naskhFamily
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box

/**
 * The prayer times screen: the Hijri date, today's five times for the city, the next one counting
 * down, each prayer's iqama, and the adhan switch.
 *
 * Everything is computed on the device, so the screen works with no network. The city comes from
 * the phone's position when the person allows it and from their own pick otherwise, and the line
 * under the city name says which of the two is on screen - a timetable that silently belongs to a
 * city 200 km away is worse than no timetable.
 *
 * What the screen cannot do without the person's help - notifications and exact alarms - is stated
 * plainly with a button to fix it, instead of a switch that silently does nothing.
 */
@Composable
fun PrayerTimesScreen(onOpenAdhkar: (() -> Unit)? = null) {
    val context = LocalContext.current
    val store = remember { PrayerCityStore(context) }
    val cityStore = remember { WorshipCityStore(context) }
    val iqamaStore = remember { IqamaStore(context) }
    val calculationStore = remember { PrayerSettingsStore(context) }

    var mode by remember { mutableStateOf(cityStore.mode()) }
    var fix by remember { mutableStateOf(cityStore.lastFix()) }
    var savedCity by remember { mutableStateOf(store.city()) }
    var adhanOn by remember { mutableStateOf(store.adhanEnabled()) }
    var offsets by remember { mutableStateOf(iqamaStore.offsets()) }
    var calculation by remember { mutableStateOf(calculationStore.load()) }
    var pickingCity by remember { mutableStateOf(false) }
    var editingIqama by remember { mutableStateOf(false) }
    var locationRefused by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var showingAdhanSettings by remember { mutableStateOf(false) }
    var notificationsOn by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val lifecycleOwnerForPermissions = LocalLifecycleOwner.current
    var exactAllowed by remember { mutableStateOf(exactAlarmsAllowed(context)) }
    // Coming back from the settings screen re-reads the master switch, so the label is never stale.
    LaunchedEffect(showingAdhanSettings) { adhanOn = store.adhanEnabled() }

    // Cairo is what the catalogue holds before anybody has said where they are, and a phone in Qena
    // showing Cairo's times is the complaint this answers. Until the person allows the position or
    // picks a city, there is no place to compute for, so the timetable is not drawn at all.
    var chosen by remember { mutableStateOf(cityStore.hasChosen()) }
    // One anchor for the city and the place, resolved by the same function the home card and the
    // adhan alarm call, so this screen cannot compute for a different place than they do.
    val anchor = resolveAnchor(mode, fix, savedCity, chosen)
    val city = anchor.city
    // The same rule the alarm uses, from the anchor rather than re-derived here. Using it is what
    // makes picking a city from the list reveal the timetable - the first version only counted the
    // flag, so the screen stayed blocked after a pick and the device test said so.
    val needsPlace = !anchor.settled

    // The adhan scheduler reads the city from the prayer module's store, so whatever this screen
    // resolves is written back there: the alarm and the list can never name different cities.
    LaunchedEffect(city.id, fix) {
        if (city.id != savedCity.id) {
            store.save(city)
            savedCity = city
            AdhanScheduler.scheduleNext(context)
        }
        // The coordinates themselves, not just the nearest capital: the timetable on this screen and
        // the alarm that rings later both compute from these, so a person in Dendera gets Dendera's
        // Fajr rather than Qena's.
        val place = anchor.place
        val stored = PrayerCityStore(context)
        if (stored.place() != place) {
            stored.savePlace(place)
            AdhanScheduler.scheduleNext(context)
        }
    }

    // Location is state that arrives, not a value read once. On a fresh install the permission
    // dialog means the first read happens before any fix can exist, so a single read leaves a person
    // in Qena looking at Cairo's times until they leave the screen and come back. While this screen
    // is up in AUTO mode it watches for positions and re-resolves the city the moment one lands. A
    // manual choice always wins: in MANUAL mode nothing here runs, so a fix cannot move a person off
    // the city they picked.
    DisposableEffect(mode) {
        if (mode != CityMode.AUTO) return@DisposableEffect onDispose { }
        if (fix == null) {
            DeviceLocation.lastFix(context)?.let { known ->
                fix = known
                cityStore.saveFix(known)
            }
        }
        val stop = DeviceLocation.watch(context) { found ->
            fix = found
            cityStore.saveFix(found)
        }
        onDispose { stop() }
    }

    // The notification permission, asked once and at the moment it means something: this screen is
    // where the adhan is switched on, so this is where "may I notify you" belongs. Android 13 and up
    // drops every notification from an app that never asked, which would make the adhan silent with
    // the switch plainly on.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsOn = granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsOn) {
            val asked = context.getSharedPreferences("prayer", Context.MODE_PRIVATE)
                .getBoolean("notifications_asked", false)
            if (!asked) {
                context.getSharedPreferences("prayer", Context.MODE_PRIVATE)
                    .edit().putBoolean("notifications_asked", true).apply()
                notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val found = if (granted) DeviceLocation.lastFix(context) else null
        if (found != null) {
            fix = found
            cityStore.saveFix(found)
            mode = CityMode.AUTO
            cityStore.setMode(CityMode.AUTO)
            // Allowing the position is the person answering the question the gate asks, so the
            // timetable is allowed to be drawn from here on.
            cityStore.markChosen()
            chosen = true
            locationRefused = false
            AdhanScheduler.scheduleNext(context)
        } else {
            locationRefused = true
        }
    }

    // A permission granted in the system settings is a fact that changes while this screen is
    // behind them. Re-reading on resume is what makes the warning disappear when the person comes
    // back, instead of leaving a stale "the phone will not allow exact alarms" over a phone that now
    // does.
    val resumeObserver = androidx.lifecycle.LifecycleEventObserver { _, event ->
        if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
            exactAllowed = exactAlarmsAllowed(context)
            notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }
    DisposableEffect(lifecycleOwnerForPermissions) {
        lifecycleOwnerForPermissions.lifecycle.addObserver(resumeObserver)
        onDispose { lifecycleOwnerForPermissions.lifecycle.removeObserver(resumeObserver) }
    }

    // One tick a second, aligned to the second, and only while this screen is in front. A timer that
    // keeps running behind another tab is a leak nobody sees and a battery nobody explains.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val current = System.currentTimeMillis()
                now = current
                delay(1_000L - current % 1_000L)
            }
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

    val day = HijriCalendar.epochDayOf(now)
    // The same coordinates the alarm will use, resolved once per fix and city.
    val place = anchor.place
    val today = remember(city.id, place, day, calculation) { scheduleFor(city, place, now, prayerSettings = calculation) }
    val tomorrow = remember(city.id, day, calculation) {
        scheduleFor(city, place, now, dayOffset = 1, prayerSettings = calculation)
    }
    val next = AdhanPlanner.next(today, tomorrow, now)
    val iqamaNext = nextIqama(today, tomorrow, offsets, now)
    val currentName = today.currentAt(now)
    val hijri = remember(day) { HijriCalendar.fromEpochDay(day) }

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
        if (hijri != null) {
            Text(
                text = formatHijri(hijri),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp).testTag("prayer_hijri"),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { pickingCity = true }
                .padding(vertical = 8.dp)
                .testTag("prayer_city"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "المدينة: ${city.nameAr}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = citySourceLine(mode, fix),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("prayer_city_source"),
                )
                // Only when the device is not on the city's own clock, which is never the case for
                // a phone in Egypt. On a device in another zone the times are still the right
                // instants printed on the device's clock, and this line says so instead of leaving
                // a two-hour gap for the person to puzzle over.
            }
            // A control, not a word: at labelLarge in a corner it was a 40dp-wide tap target and
            // read as text. It now carries a 48dp height, a hairline edge and real padding, which
            // is the smallest thing that still looks like something you can press.
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(24.dp),
                    )
                    .padding(horizontal = 16.dp)
                    .testTag("prayer_city_change"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "تغيير المدينة",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // Above the timetable, in the error colour: a zone that does not match the city shifts every
        // time on the screen by the difference, and a small grey line under the city was not enough.
        PrayerClock.zoneWarning(TimeZone.getDefault(), now)?.let { warning ->
            Card(
                colors = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("prayer_zone_warning"),
            ) {
                Text(
                    text = warning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        if (needsPlace) {
            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("prayer_needs_place")) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "المواقيت محتاجة مكانك",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "المواقيت بتتغير من مدينة لمدينة، ومفيش مدينة محددة لسه. اسمح بالوصول لموقعك " +
                            "وهنحسبها من مكانك إنت، أو اختار مدينتك بنفسك.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    Row(
                        modifier = Modifier.padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                if (DeviceLocation.hasPermission(context)) {
                                    val found = DeviceLocation.lastFix(context)
                                    if (found != null) {
                                        fix = found
                                        cityStore.saveFix(found)
                                        cityStore.markChosen()
                                        chosen = true
                                        // Answering the question is what allows an alarm to be
                                        // armed, so it is armed here rather than at the next
                                        // app start.
                                        AdhanScheduler.scheduleNext(context)
                                    } else {
                                        locationRefused = true
                                    }
                                } else {
                                    locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                            modifier = Modifier.testTag("prayer_gate_use_location"),
                        ) { Text("استخدم موقعي") }
                        OutlinedButton(
                            onClick = { pickingCity = true },
                            modifier = Modifier.testTag("prayer_gate_pick_city"),
                        ) { Text("اختار مدينتك") }
                    }
                }
            }
        }
        // The way into the adhkar library, kept above the early return below: nothing in there needs
        // a place. A person who has not answered the question yet still reads adhkar, duas, the
        // tasbih and their favourites, and hiding the only door to them behind a location prompt
        // would take away four screens over a question about prayer times.
        if (onOpenAdhkar != null) {
            TextButton(
                onClick = onOpenAdhkar,
                modifier = Modifier.fillMaxWidth().padding(top = Space.s).testTag("worship_open_more"),
            ) {
                Text("الأذكار والأدعية والتقويم ›")
            }
        }

        // Until the place is answered, this screen has one job, and it is the card above. Everything
        // below it talks about times that are not on the screen yet: two refusal strips that are
        // about the alarm rather than about the times, the iqama offsets, and the calculation card
        // with its method note. On the frame of a phone that had not answered yet they stacked under
        // the question and pushed the whole app's settings in front of the person who only wanted to
        // know when Fajr is - a red strip above an unanswered question reads as an error he caused.
        // They all come back with the timetable, which is the moment any of them can matter.
        if (needsPlace) return@Column
        // The same navy hero the home card draws, from one component: the timetable and the card are
        // the two places a person reads the next prayer, and they must not look like two products.
        if (!needsPlace) {
            com.ramadanplus.ui.components.NextPrayerHero(
                nameAr = next?.let { PrayerNames.arabic(it.name) } ?: "انتهت صلوات اليوم",
                timeAr = next?.let {
                    if (it.name == PrayerName.SUNRISE) clockTime(it.atMillis) else prayerClockTime(it.atMillis)
                } ?: "—",
                // Counted to the minute the card prints, not to the raw instant: the raw Asr is
                // 14:39:24, the card says ١٤:٤٠, and a countdown that reached zero at 14:39:24 would
                // read ٠ while the time beside it still looked 36 seconds away.
                // Two deadlines in one card, so each says which one it is: the first counts to the
                // adhan, the second to the iqama. They differ by the iqama offset, and two bare
                // numbers ten minutes apart read as one of them being wrong.
                lineAr = next?.let { "باقي على الأذان ${formatCountdown(millisUntil(roundUpToMinute(it.atMillis), now))}" },
                secondaryAr = iqamaNext?.let {
                    "الإقامة ${PrayerNames.arabic(it.name)} ${clockTime(it.atMillis)} · باقي عليها ${formatCountdown(millisUntil(it.atMillis, now))}"
                },
                modifier = Modifier
                    .padding(vertical = Space.sm)
                    .testTag("prayer_next"),
                tag = "prayer_next_hero",
                clockTag = "prayer_countdown",
            )
        }

        if (!needsPlace) Text(
            text = "مواقيت اليوم",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
        )
        if (!needsPlace) today.all().forEach { prayer ->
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
                    // The «أنت هنا» marker is gone, on main's report of 14 December: it landed on
                    // الشروق for most of the day, and sunrise is not a prayer, so the screen told a
                    // person they were somewhere they were not. A row is a time, not a position;
                    // the next prayer is already the row drawn in the accent colour.
                    text = PrayerNames.arabic(prayer.name),
                    // A prayer's name is set in Naskh everywhere it appears, the timetable included:
                    // the name is the one word on the row that is scripture-adjacent rather than UI.
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = naskhFamily()),
                    color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        // Sunrise is not a prayer: nobody begins worship on it, so it keeps the
                        // ordinary nearest-minute reading and does not move.
                        text = if (prayer.name == PrayerName.SUNRISE) {
                            clockTime(prayer.epochMillis)
                        } else {
                            prayerClockTime(prayer.epochMillis)
                        },
                        style = clockStyle(20f),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("prayer_time_${prayer.name.name}"),
                    )
                    val offset = offsets.minutesFor(prayer.name)
                    if (offset != null) {
                        Text(
                            text = "الإقامة ${clockTime(iqamaMillis(prayer.epochMillis, offset))}",
                            style = clockStyle(14f, FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("iqama_time_${prayer.name.name}"),
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }

        // The refusals come after the day's rows now, not before them: the rows are what the person
        // opened this screen for, and a warning strip that pushes them below the fold is a warning
        // that hides the timetable. One strip, directly under the rows, still above the settings.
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
            text = "الإعدادات",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = Space.l, bottom = Space.xs).testTag("prayer_settings_heading"),
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("iqama_settings"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "فارق الإقامة",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = iqamaSummary(offsets),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { editingIqama = true }, modifier = Modifier.testTag("iqama_edit")) {
                Text("تعديل")
            }
        }

        PrayerCalculationCard(
            settings = calculation,
            onChange = { changed ->
                calculation = changed
                calculationStore.save(changed)
                // The times just moved, so both alarm chains are rebuilt from the new ones: the
                // adhan for the next prayer, and the meal reminders that count from Fajr and Maghrib.
                AdhanScheduler.scheduleNext(context)
                MealReminders.scheduleAll(context)
                Reminders.scheduleAll(context)
                QadrReminders.scheduleAll(context)
            },
        )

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
                    text = "اختر لكل صلاة: رنين أو إشعار صامت أو إيقاف. الرنين بيشغّل الصوت اللي تختاره في «صوت الأذان» تحت.",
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

        if (!needsPlace && mode == CityMode.AUTO && fix == null) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag("prayer_location_hint")) {
                Text(
                    text = if (locationRefused) {
                        "لم نستطع قراءة موقعك، فالمواقيت لمدينة ${city.nameAr}. يمكنك اختيار مدينتك من الأعلى."
                    } else {
                        "المواقيت الآن لمدينة ${city.nameAr}. اسمح بالوصول إلى موقعك وستُحسب لأقرب مدينة إليك تلقائيًا."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = {
                        if (DeviceLocation.hasPermission(context)) {
                            val found = DeviceLocation.lastFix(context)
                            if (found != null) {
                                fix = found
                                cityStore.saveFix(found)
                            } else {
                                locationRefused = true
                            }
                        } else {
                            locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    },
                    modifier = Modifier.testTag("prayer_use_location"),
                ) {
                    Text("استخدم موقعي")
                }
            }
        }

        NotificationKindsCard(channel = AppDeps.push(LocalContext.current).channel)

        MealRemindersCard(
            today = today,
            tomorrow = tomorrow,
            nowMillis = now,
            onChanged = {
                MealReminders.scheduleAll(context)
                Reminders.scheduleAll(context)
                QadrReminders.scheduleAll(context)
            },
        )

        Text(
            text = "تُحسب المواقيت على الجهاز بلا إنترنت. الطريقة الافتراضية زوايا الهيئة المصرية العامة للمساحة " +
                "(١٩٫٥ و١٧٫٥ درجة) ويمكنك تغييرها من «طريقة الحساب» فوق. " +
                "فارق الإقامة تقدير شائع في مساجد مصر ويمكنك تعديله لكل صلاة. " +
                "التاريخ الهجري بتقويم أم القرى، وقد يخالف إعلان دار الإفتاء يومًا. " +
                "المواقيت مقرّبة لأعلى دقيقة احتياطًا: الصلاة تبدأ في الدقيقة المكتوبة أو قبلها بلحظات، ولا تبدأ بعدها.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 16.dp).testTag("prayer_method_note"),
        )
    }

    if (pickingCity) {
        CityDialog(
            current = city,
            mode = mode,
            onDismiss = { pickingCity = false },
            onUseLocation = {
                pickingCity = false
                mode = CityMode.AUTO
                cityStore.setMode(CityMode.AUTO)
                if (DeviceLocation.hasPermission(context)) {
                    val found = DeviceLocation.lastFix(context)
                    if (found != null) {
                        fix = found
                        cityStore.saveFix(found)
                    } else {
                        locationRefused = true
                    }
                } else {
                    locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
            onPick = { picked ->
                savedCity = picked
                mode = CityMode.MANUAL
                cityStore.setMode(CityMode.MANUAL)
                cityStore.markChosen()
                chosen = true
                store.save(picked)
                pickingCity = false
                AdhanScheduler.scheduleNext(context)
            },
        )
    }

    if (editingIqama) {
        IqamaDialog(
            offsets = offsets,
            onDismiss = { editingIqama = false },
            onChange = { changed ->
                offsets = changed
                iqamaStore.save(changed)
            },
        )
    }
}

/** What the line under the city name says: where this timetable came from. */
private fun citySourceLine(mode: CityMode, fix: Fix?): String = when {
    mode == CityMode.AUTO && fix != null -> "من موقعك"
    mode == CityMode.AUTO -> "اختيارك · الموقع غير متاح"
    else -> "اختيارك"
}

/** "٢٠ · ١٠ · ١٠ · ٥ · ١٠ د" in prayer order, so the row shows every gap without opening it. */
private fun iqamaSummary(offsets: IqamaOffsets): String {
    val gaps = listOf(
        PrayerName.FAJR to offsets.fajr,
        PrayerName.DHUHR to offsets.dhuhr,
        PrayerName.ASR to offsets.asr,
        PrayerName.MAGHRIB to offsets.maghrib,
        PrayerName.ISHA to offsets.isha,
    )
    return gaps.joinToString(" · ") { (name, minutes) ->
        "${PrayerNames.arabic(name)} ${arabicDigits(minutes)}"
    } + " د"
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
private fun CityDialog(
    current: PrayerCity,
    mode: CityMode,
    onDismiss: () -> Unit,
    onUseLocation: () -> Unit,
    onPick: (PrayerCity) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر المدينة") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 380.dp).testTag("city_list")) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUseLocation() }
                            .padding(vertical = 12.dp)
                            .testTag("city_auto"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "حسب موقعي",
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (mode == CityMode.AUTO) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onBackground,
                        )
                        if (mode == CityMode.AUTO) {
                            Text("المختارة", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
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

/**
 * The per-prayer iqama gaps, one row each, in five-minute steps.
 *
 * Five minutes because nobody sets an iqama to 7:03, and a stepper cannot produce a value the store
 * would then have to clamp.
 */
@Composable
private fun IqamaDialog(
    offsets: IqamaOffsets,
    onDismiss: () -> Unit,
    onChange: (IqamaOffsets) -> Unit,
) {
    val prayers = listOf(
        PrayerName.FAJR,
        PrayerName.DHUHR,
        PrayerName.ASR,
        PrayerName.MAGHRIB,
        PrayerName.ISHA,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("فارق الإقامة") },
        text = {
            Column(modifier = Modifier.testTag("iqama_dialog")) {
                Text(
                    text = "كم دقيقة بين الأذان والإقامة في مسجدك.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                prayers.forEach { prayer ->
                    val minutes = offsets.minutesFor(prayer) ?: 0
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = PrayerNames.arabic(prayer),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.width(80.dp),
                        )
                        TextButton(
                            onClick = {
                                onChange(offsets.with(prayer, minutes - IqamaOffsets.STEP_MINUTES))
                            },
                            modifier = Modifier.testTag("iqama_minus_${prayer.name}"),
                        ) { Text("−") }
                        Text(
                            text = "${arabicDigits(minutes)} د",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(56.dp).testTag("iqama_value_${prayer.name}"),
                        )
                        TextButton(
                            onClick = {
                                onChange(offsets.with(prayer, minutes + IqamaOffsets.STEP_MINUTES))
                            },
                            modifier = Modifier.testTag("iqama_plus_${prayer.name}"),
                        ) { Text("+") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("تم") } },
    )
}

/**
 * One day's times for [city], [dayOffset] days from the day [nowMillis] falls on.
 *
 * The next day is reached by adding a day on the calendar, not by adding 24 hours: Egypt runs
 * daylight saving from April to October, and the two days a year the clock moves would otherwise
 * ask for the wrong date.
 */
private fun scheduleFor(
    city: PrayerCity,
    place: com.ramadanplus.prayer.PrayerPlace?,
    nowMillis: Long,
    dayOffset: Int = 0,
    prayerSettings: PrayerSettings = PrayerSettings.DEFAULT,
): PrayerSchedule = PrayerDay.scheduleFor(city, nowMillis, dayOffset, prayerSettings, place)

/**
 * The prayer times as the person's own clock shows them, with Arabic-Indic digits.
 *
 * The zone is a parameter rather than a hidden default so the rule in [PrayerClock] can be tested:
 * one instant, two zones, two clock strings, and the difference between them is exactly the offset.
 */
/**
 * The instant a printed prayer time stands for: the next whole minute at or after it.
 *
 * A prayer begins at its instant, so printing the minute it falls in would tell a person the prayer
 * has begun up to 59 seconds before it has. Rounding up cannot hurt them: they start at or after the
 * real beginning, and the printed time matches what AlAdhan and a printed mosque sheet say.
 */
internal fun roundUpToMinute(epochMillis: Long): Long {
    val minute = 60_000L
    val leftover = Math.floorMod(epochMillis, minute)
    return if (leftover == 0L) epochMillis else epochMillis + (minute - leftover)
}

/** A prayer's printed time: rounded up, unlike sunrise and the iqama that follow from it. */
internal fun prayerClockTime(epochMillis: Long, zone: TimeZone = TimeZone.getDefault()): String =
    clockTime(roundUpToMinute(epochMillis), zone)

internal fun clockTime(epochMillis: Long, zone: TimeZone = TimeZone.getDefault()): String {
    // To the nearest minute, the way every printed timetable and the reference app he checks against
    // do it. The formatter truncates, so Qena's Asr at 14:39:40 printed ١٤:٣٩ while AlAdhan and the
    // mosque's own sheet print 14:40 - a one-minute disagreement that reads as a wrong time even
    // when the arithmetic is right. Nothing else moves: the alarm still fires at the exact instant
    // this instant names, and the countdown still counts real seconds.
    val minute = 60_000L
    val rounded = ((epochMillis + minute / 2) / minute) * minute
    val format = SimpleDateFormat("HH:mm", Locale.US)
    format.timeZone = zone
    return arabicDigits(format.format(Date(rounded)))
}

/**
 * The style every clock string on this screen is drawn in.
 *
 * Arabic-Indic five is a hollow circle and zero is a dot, so in a column of times the two read
 * alike at body size: ١٤:٥٥ was read as ١٤:٠٠ by two people looking at a real screenshot. The
 * digits are the right ones for an Arabic screen and are not changed; what changes is that a clock
 * string is now larger than the text around it and its digits carry a little tracking, so the
 * minutes are read rather than assumed. Tracking on digits is safe where it is not on Arabic
 * letters: numerals do not join.
 */
@Composable
private fun clockStyle(sizeSp: Float, weight: FontWeight = FontWeight.SemiBold): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(
        fontSize = sizeSp.sp,
        lineHeight = (sizeSp * 1.5f).sp,
        fontWeight = weight,
        letterSpacing = 1.sp,
    )

private fun exactAlarmsAllowed(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
}
