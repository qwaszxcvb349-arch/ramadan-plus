package com.ramadanplus.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ramadanplus.ui.text.naskhFamily
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.CreamLine
import com.ramadanplus.core.design.CreamOutline
import com.ramadanplus.core.design.CreamSurface
import com.ramadanplus.core.design.GoldBright
import com.ramadanplus.core.design.GoldInk
import com.ramadanplus.core.design.GoldSoft
import com.ramadanplus.core.design.InkPrimary
import com.ramadanplus.core.design.InkSecondary
import com.ramadanplus.core.design.NavySurface
import com.ramadanplus.core.design.SizeScale
import com.ramadanplus.core.design.TypeScale
import com.ramadanplus.core.design.asTextStyle
import com.ramadanplus.core.design.Space
import kotlinx.coroutines.delay

/**
 * The home screen: one glance at the next prayer, the khatma, the points and the day's deed.
 *
 * It renders [HomeState] and nothing else. Every value comes through [HomeSources]; a block whose
 * store is not connected says so instead of printing a number nobody measured. Swapping this in for
 * the shell needs one line in the navigation shell, which this stream does not own.
 */
@Composable
fun HomeScreen(onOpenFriends: () -> Unit = {}, onOpenAccount: () -> Unit = {}) {
    val context = LocalContext.current
    val factory = remember(context) { HomeViewModel.Factory(DeviceHomeSources.create(context)) }
    val viewModel: HomeViewModel = viewModel(factory = factory)
    val uiState by viewModel.state.collectAsStateWithLifecycle()

    // Reading the tab again, or coming back to the app, re-reads the stores: the khatma moves while
    // the reader is on another tab.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // When the next prayer arrives the card has to move on to the one after it, without waiting for
    // a tab switch.
    val nextPrayerAt = ((uiState as? HomeUiState.Ready)?.home?.prayer as? PrayerCard.Next)
        ?.time?.atEpochMillis
    LaunchedEffect(nextPrayerAt) {
        if (nextPrayerAt != null) {
            val wait = nextPrayerAt - System.currentTimeMillis()
            if (wait > 0L) delay(wait + 1_000L)
            viewModel.refresh()
        }
    }

    HomeScreenContent(uiState = uiState, onOpenFriends = onOpenFriends, onOpenAccount = onOpenAccount)
}

@Composable
fun HomeScreenContent(
    uiState: HomeUiState,
    onOpenFriends: () -> Unit = {},
    onOpenAccount: () -> Unit = {},
) {
    val nowMillis = rememberTickingNow()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_home")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.xl, vertical = Space.l),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (uiState) {
            HomeUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                // The friends door needs nothing from the server, so it is not held hostage by a
                // loading home. Before this, a cold start with a slow or missing connection left
                // the friends screen and الحالات unreachable until the home model answered.
                FriendsBlock(onOpen = onOpenFriends)
            }

            is HomeUiState.Ready -> {
                // The approved home, top to bottom: who you are, then the one raised object (the next
                // prayer), then the day's three numbers, the Quran, the ayah of the day, and friends.
                // Every value below is the store's own; a row whose store is missing is left out
                // rather than drawn with a zero.
                HomeTopBar(
                    profile = uiState.home.profile,
                    greetingAr = uiState.home.greetingAr,
                    dateLineAr = uiState.home.dateLineAr,
                    onOpenAccount = onOpenAccount,
                )
                // His approved spine (14 December): the day as one rule with the prayers as dots and
                // the moment as a tick, then the next prayer as the one large number with its iqama
                // line. Every number is one the app already computes for the timetable and the alarm;
                // nothing here is fetched for the drawing. When no schedule can be computed the raised
                // hero card still draws, so a phone without coordinates keeps a real state instead of
                // an empty rule.
                val day = uiState.home.day
                if (day != null) {
                    PrayerDayRuleView(
                        rule = day.rule,
                        accent = MaterialTheme.colorScheme.primary,
                        ruleColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (day.nextTimeAr != null) {
                        NextPrayerLine(
                            nameAr = day.nextNameAr.orEmpty(),
                            timeAr = day.nextTimeAr,
                            iqamaAr = day.nextIqamaAr,
                            accent = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Text(
                            text = "خلصت صلوات النهاردة. بكرة فجر جديد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("home_next_prayer_done"),
                        )
                    }
                } else {
                    PrayerHero(card = uiState.home.prayer, nowMillis = nowMillis)
                }

                // His approved layout (14 December): the four daily items as one compact 2x2 grid
                // under a single section title, not two stacked lists with two titles. They are the
                // same four numbers the app already computes; only the arrangement changed. The
                // adhkar tile is left out when there is no adhkar store rather than drawn with a
                // zero, which is why the second row can hold one tile.
                SectionLabel("اليوم")
                DayGrid(
                    deedTitle = "أعمال اليوم",
                    deedValue = deedValue(uiState.home.deed),
                    khatmaValue = khatmaValue(uiState.home.khatma),
                    pointsValue = pointsValue(uiState.home.points),
                    adhkar = uiState.home.adhkar,
                )

                // The block under this label is the day's supplication, not a verse, so the label
                // says so. Calling it «آية اليوم» over a dua is the kind of small lie that makes a
                // person stop trusting the rest of the screen.
                SectionLabel("دعاء اليوم")
                DuaBlock(card = uiState.home.dua)

                SectionLabel("الصداقة")
                FriendsBlock(onOpen = onOpenFriends)
            }
        }
    }
}

/** Wall-clock time that moves once a second, so the countdown is alive without recomposing the rest. */
@Composable
private fun rememberTickingNow(): Long {
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowMillis = System.currentTimeMillis()
        }
    }
    return nowMillis
}

/**
 * Friends, the sixth element of his list.
 *
 * It is a way in rather than a count: a number here would be a request to the server on every home
 * screen load, and on 2026-12-11 the server could not even create the account that number belongs
 * to. The row is honest about what it is - a door, not a figure.
 */
@Composable
private fun FriendsBlock(onOpen: () -> Unit) {
    HomeBlock(tag = "home_friends", title = "الأصدقاء") {
        Text(
            text = "أصدقاؤك وحالاتهم والمحادثات بينكم.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = onOpen,
            modifier = Modifier.testTag("home_friends_open"),
        ) { Text("افتح الأصدقاء") }
    }
}

/**
 * The day's supplication, the eighth element of the home screen.
 *
 * It is the last block on purpose: it is the one a person reads while the page is already open, and
 * putting it above the prayer would push the next prayer below the fold on a small phone.
 */
/**
 * One share action, the same everywhere it appears.
 *
 * The share sheet belongs to the phone, so nothing here needs a server: the text is the app's own
 * words about the person's own progress, and where it goes is their choice.
 */
@Composable
private fun ShareButton(tag: String, text: String, chooserTitle: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    TextButton(
        onClick = {
            val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(android.content.Intent.EXTRA_TEXT, text)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(android.content.Intent.createChooser(send, chooserTitle))
        },
        modifier = Modifier.testTag(tag),
    ) { Text("شارك") }
}

@Composable
private fun DuaBlock(card: DuaCard) {
    HomeBlock(tag = "home_dua", title = card.titleAr) {
        Text(
            text = card.textAr,
            // A duaa is set in Naskh; it is one of the two places the design keeps the calligraphic
            // face for, and the only place on this screen that holds a paragraph of scripture.
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = naskhFamily()),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = card.sourceAr,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Who you are: the first of the eight elements, and the only one that is about the person rather
 * than about the day.
 *
 * Drawn only when the server has confirmed an identity at least once on this install. No name is
 * better than a placeholder name, so when nothing is known the block is simply absent.
 */
/**
 * The profile element when the app does not know who you are yet.
 *
 * The prompt's home list starts with the profile, and somebody who has not made an account still has
 * one - it is just empty. Drawing nothing there leaves the element missing exactly when it is most
 * useful, and inventing a name would be worse; so the block says what it is and opens the account
 * tab, which is where a name, a username and a friend code come from. Once the server confirms an
 * identity, [ProfileBlock] draws the real one in its place, and when the network is down the last
 * confirmed identity stays on screen instead.
 */
@Composable
private fun ProfilePrompt(onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("home_profile_prompt")
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "؟",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(
                text = "ملفك",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "أنشئ حسابك ليظهر اسمك هنا ويُحفظ تقدمك",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProfileBlock(card: ProfileCard) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_profile"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = card.initialAr,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(
                text = card.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("home_profile_name"),
            )
            val second = listOfNotNull(
                card.username?.let { "@$it" },
                card.friendCode?.let { "كود الصديق $it" },
            ).joinToString(" · ")
            if (second.isNotBlank()) {
                Text(
                    text = second,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("home_profile_detail"),
                )
            }
        }
    }
}

@Composable
private fun Header(dateLineAr: String, greetingAr: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = greetingAr,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = dateLineAr,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PrayerBlock(card: PrayerCard, nowMillis: Long) {
    HomeBlock(tag = "home_next_prayer", title = "الصلاة القادمة") {
        when (card) {
            is PrayerCard.Next -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = card.time.labelAr,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = card.time.clockAr,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = HomeFormat.countdown(card.time.atEpochMillis - nowMillis),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            is PrayerCard.DayDone -> {
                Text(
                    text = "انتهت صلوات اليوم",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val fajr = card.fajrTomorrow
                Text(
                    text = if (fajr != null) "فجر الغد ${fajr.clockAr}" else "مواقيت الغد تُحسب عند منتصف الليل",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // The fourth element of his list is the countdown, and it should not disappear just
                // because today's prayers are over: tomorrow's Fajr is a known time, so the number
                // is there to show. It ticks with the same clock as the next-prayer card above.
                if (fajr != null) {
                    Text(
                        text = HomeFormat.countdown(fajr.atEpochMillis - nowMillis),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("home_countdown_tomorrow"),
                    )
                }
            }

            // The same words the worship screen uses, because it is the same missing answer: a
            // card that drew Cairo's time here while that screen asked for a place was the eleven
            // minutes he complained about, on the screen he opens first.
            PrayerCard.NeedsLocation -> {
                Text(
                    text = "المواقيت محتاجة مكانك",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "المواقيت بتتغير من مدينة لمدينة، ومفيش مدينة محددة لسه. افتح العبادات واسمح " +
                        "بالوصول لموقعك أو اختار مدينتك.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            is PrayerCard.NotConnected -> NotConnectedText(what = "مواقيت الصلاة")
        }
    }
}

@Composable
private fun KhatmaBlock(card: KhatmaCard) {
    HomeBlock(tag = "home_khatma", title = "الختمة") {
        when (card) {
            is KhatmaCard.Reading -> {
                Text(
                    text = card.pagesTextAr,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                ProgressBar(fraction = card.fraction)
                val lastPlace = card.lastPlaceAr
                Text(
                    text = when {
                        lastPlace != null -> "آخر موضع: $lastPlace"
                        card.pagesRead == 0 -> "لم تبدأ القراءة بعد"
                        else -> "افتح صفحة لتُحفظ آخر موضع"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ShareButton(
                    tag = "home_khatma_share",
                    text = ShareFormat.khatmaText(card.pagesRead, card.pageCount, card.lastPlaceAr),
                    chooserTitle = "مشاركة تقدم الختمة",
                )
            }

            is KhatmaCard.NotConnected -> NotConnectedText(what = "تقدم الختمة")
        }
    }
}

@Composable
private fun PointsBlock(card: PointsCard) {
    HomeBlock(tag = "home_points", title = "النقاط") {
        when (card) {
            is PointsCard.Earned -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = card.levelTextAr,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = card.totalTextAr,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                ProgressBar(fraction = card.fraction)
                Text(
                    text = card.toNextTextAr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ShareButton(
                    tag = "home_points_share",
                    text = ShareFormat.achievementText(card.levelTextAr, card.totalTextAr),
                    chooserTitle = "مشاركة إنجازك",
                )
            }

            is PointsCard.NotConnected -> NotConnectedText(what = "النقاط والمستوى")
        }
    }
}

@Composable
private fun DeedBlock(card: DeedCard) {
    HomeBlock(tag = "home_deed", title = "عمل اليوم") {
        when (card) {
            is DeedCard.Today -> {
                card.dayTextAr?.let { dayText ->
                    Text(
                        text = dayText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = card.textAr,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (card.done == true) {
                    Text(
                        text = "تمّ بحمد الله",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            is DeedCard.NotConnected -> NotConnectedText(what = "عمل اليوم")
        }
    }
}

@Composable
private fun HomeBlock(tag: String, title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag(tag),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            // 18 is not on the space scale. It stays a literal rather than becoming 16 or 20 by guess:
            // either one moves the text inside every home card by 2dp, and that is a change to look at
            // on a device before it is made, not a token swap.
            modifier = Modifier.padding(horizontal = 18.dp, vertical = Space.l),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
    }
}

/** Says what is missing in the user's words, and that nothing is being guessed in the meantime. */
@Composable
private fun NotConnectedText(what: String) {
    Text(
        text = "$what قيد التوصيل",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = "ستظهر هنا تلقائيًا بعد ربط بياناتها.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A plain bar rather than the Material one: it takes the theme's gold and needs no version churn. */
@Composable
private fun ProgressBar(fraction: Float) {
    val safe = fraction.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        if (safe > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(safe)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

/**
 * Who you are, in one line: the picture, the greeting, the date.
 *
 * The greeting is the loudest text on the paper and the date sits directly under it, so the two read
 * as one block. The circle on the left opens the account, and it is the person's own initial when
 * there is no picture - never an invented one.
 */
@Composable
private fun HomeTopBar(
    profile: ProfileCard?,
    greetingAr: String,
    dateLineAr: String,
    onOpenAccount: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = if (profile?.displayName.isNullOrBlank()) greetingAr else "${greetingAr}، ${profile?.displayName}",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("home_greeting"),
            )
            Text(
                text = dateLineAr,
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                modifier = Modifier.testTag("home_date_line"),
            )
        }
        // The initial sits in the header, directly beside the greeting, and only when there is one.
        // It used to be pushed to the far edge by the greeting's weight and read as a disc floating
        // over the screen - which is exactly what he called messy. With no account there is no
        // initial, and an empty gold «؟» is a placeholder pretending to be a person, so nothing is
        // drawn: the account is one tap away in the bar.
        val initial = profile?.initialAr?.takeIf { it.isNotBlank() }
        if (initial != null) {
            Box(
                modifier = Modifier
                    .padding(start = Space.m)
                    .size(SizeScale.medallion.dp)
                    .background(GoldSoft, CircleShape)
                    .clickable(onClick = onOpenAccount)
                    .semantics { contentDescription = "حسابي" }
                    .testTag("home_profile_circle"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
    }
}

/**
 * The one raised object on the screen: the next prayer, in navy, with the number as the loudest thing
 * on it.
 *
 * The mockup also draws a thin gold progress line under the card. It is not drawn here, because a
 * progress line needs the moment the previous prayer ended and the home state does not carry it; a
 * line drawn at a fixed fraction would be a decoration pretending to be a measurement. It goes in
 * when the state can answer "how far between the two prayers are we".
 */
@Composable
private fun PrayerHero(card: PrayerCard, nowMillis: Long) {
    // The same raised object the timetable draws, from ui/components: one component, so the card and
    // the timetable cannot show the same prayer in two different shapes.
    when (card) {
        is PrayerCard.Next -> com.ramadanplus.ui.components.NextPrayerHero(
            nameAr = card.time.labelAr,
            timeAr = card.time.clockAr,
            lineAr = HomeFormat.countdown(card.time.atEpochMillis - nowMillis),
            modifier = Modifier.testTag("home_next_prayer"),
            clockTag = "home_prayer_clock",
        )

        is PrayerCard.DayDone -> {
            val fajr = card.fajrTomorrow
            com.ramadanplus.ui.components.NextPrayerHero(
                nameAr = "الفجر",
                timeAr = fajr?.clockAr ?: "—",
                lineAr = if (fajr != null) {
                    "غداً · " + HomeFormat.countdown(fajr.atEpochMillis - nowMillis)
                } else {
                    "مواقيت الغد تُحسب عند منتصف الليل"
                },
                noteAr = "انتهت صلوات اليوم",
                modifier = Modifier.testTag("home_next_prayer"),
                clockTag = "home_prayer_clock",
            )
        }

        PrayerCard.NeedsLocation -> com.ramadanplus.ui.components.NextPrayerHero(
            nameAr = "المواقيت محتاجة مكانك",
            timeAr = "—",
            lineAr = "افتح العبادات واسمح بالوصول لموقعك أو اختار مدينتك.",
            modifier = Modifier.testTag("home_next_prayer"),
            clockTag = "home_prayer_clock",
        )

        is PrayerCard.NotConnected -> com.ramadanplus.ui.components.NextPrayerHero(
            nameAr = "مواقيت الصلاة",
            timeAr = "—",
            lineAr = null,
            modifier = Modifier.testTag("home_next_prayer"),
            clockTag = "home_prayer_clock",
        )
    }
}

/** The small label that names a group of rows, set on the paper rather than inside a card. */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = InkSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Space.s, bottom = Space.xs)
            .testTag("home_section_$text"),
    )
}

/** The white sheet a group of rows sits on: one surface, hairlines between rows, no inner boxes. */
@Composable
private fun HomeGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CreamSurface, RoundedCornerShape(16.dp))
            .padding(vertical = Space.xxs),
        content = content,
    )
}

@Composable
private fun Hairline() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.l)
            .height(1.dp)
            .background(CreamLine),
    )
}

/**
 * One row of a group: an icon, what it is, its number, and a chevron that says it opens.
 *
 * The number is the store's own text, already in Arabic-Indic digits, and the row is not drawn at all
 * when there is no number to show - which is why the callers pass a nullable value.
 */
/**
 * The day's four numbers as a 2x2 grid of printed tiles: a hairline edge, the icon and title small,
 * the value the loudest thing in the tile. No shadow and no raised surface - the screen has one
 * raised object (the next prayer) and a grid of cards would compete with it.
 */
@Composable
private fun DayGrid(
    deedTitle: String,
    deedValue: String,
    khatmaValue: String,
    pointsValue: String,
    adhkar: AdhkarCard?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DayTile(
                tag = "home_deed_row",
                icon = Icons.Outlined.TaskAlt,
                title = deedTitle,
                value = deedValue,
                modifier = Modifier.weight(1f),
            )
            DayTile(
                tag = "home_khatma_row",
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                title = "الختمة",
                value = khatmaValue,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DayTile(
                tag = "home_points_row",
                icon = Icons.Outlined.EmojiEvents,
                title = "النقاط",
                value = pointsValue,
                modifier = Modifier.weight(1f),
            )
            if (adhkar != null) {
                DayTile(
                    tag = "home_adhkar_row",
                    icon = Icons.Filled.Favorite,
                    title = adhkar.titleAr,
                    value = adhkar.progressTextAr,
                    modifier = Modifier.weight(1f),
                )
            } else {
                // Keeps the grid a grid: one tile in the row would stretch across the screen.
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DayTile(
    tag: String,
    icon: ImageVector,
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag(tag),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun StatRow(
    tag: String,
    icon: ImageVector,
    title: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.l, vertical = Space.m)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = GoldInk, modifier = Modifier.size(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = InkPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = InkSecondary,
        )
        Text(text = "‹", style = MaterialTheme.typography.titleLarge, color = CreamOutline)
    }
}

/** The day's deed as the row's number: «٠ من ٣٠» when the day carries a counter, else the deed's line. */
private fun deedValue(card: DeedCard): String = when (card) {
    is DeedCard.Today -> card.dayTextAr ?: if (card.done == true) "تم" else "—"
    is DeedCard.NotConnected -> "—"
}

private fun khatmaValue(card: KhatmaCard): String = when (card) {
    is KhatmaCard.Reading -> "${HomeFormat.arabicDigits(card.pagesRead)} من ${HomeFormat.arabicDigits(card.pageCount)}"
    is KhatmaCard.NotConnected -> "—"
}

private fun pointsValue(card: PointsCard): String = when (card) {
    is PointsCard.Earned -> card.totalTextAr
    is PointsCard.NotConnected -> "—"
}
