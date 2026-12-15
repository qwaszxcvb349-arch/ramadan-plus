package com.ramadanplus.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ramadanplus.core.design.GlassBarSurface
import com.ramadanplus.core.model.TopDestination
import com.ramadanplus.ui.assistant.AssistantScreen
import com.ramadanplus.ui.duas.DuaScreen
import com.ramadanplus.ui.chat.ChatListScreen
import com.ramadanplus.ui.notifications.NotificationsScreen
import com.ramadanplus.ui.chat.ChatModeTheme
import com.ramadanplus.ui.chat.ModeYouScreen
import com.ramadanplus.ui.chat.ChatSurface
import com.ramadanplus.ui.chat.chatColors
import com.ramadanplus.ui.chat.ChatThreadScreen
import com.ramadanplus.ui.chat.ChatWithUserScreen
import com.ramadanplus.ui.extras.ExtrasRoutes
import com.ramadanplus.ui.extras.extrasGraph
import com.ramadanplus.ui.friends.FriendsScreen
import com.ramadanplus.ui.friends.UserProfileScreen
import com.ramadanplus.ui.gifts.GiftSendScreen
import com.ramadanplus.ui.gifts.GiftsScreen
import com.ramadanplus.ui.groups.GroupDetailScreen
import com.ramadanplus.ui.groups.GroupsScreen
import com.ramadanplus.ui.home.HomeScreen
import com.ramadanplus.ui.nav.AppDeps
import com.ramadanplus.ui.nav.Routes
import kotlinx.coroutines.launch
import com.ramadanplus.ui.quran.QuranScreen
import com.ramadanplus.ui.rewards.BadgesScreen
import com.ramadanplus.ui.rewards.CertificatesScreen
import com.ramadanplus.ui.rewards.FramesScreen
import com.ramadanplus.ui.rewards.PointsHistoryScreen
import com.ramadanplus.ui.rewards.RewardsScreen
import com.ramadanplus.ui.rewards.TitlesScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity

/** One slot of the bottom bar: what it draws and what it does. */
private data class BottomBarSlot(
    val tag: String,
    val icon: ImageVector,
    val labelAr: String,
    val selected: Boolean,
    val onClick: () -> Unit,
)

/**
 * The whole app in one bar.
 *
 * The pill behind the selected icon is sized to its own slot rather than to Material's fixed 64dp,
 * and the label is one line that shrinks rather than wraps: seven destinations on a narrow phone
 * have to share what five used to have.
 */
@Composable
private fun RamadanBottomBar(whatsAppSurface: Boolean, destinations: List<BottomBarSlot>) {
    // Every slot shares the width equally, and nothing sits outside the screen.
    //
    // The row used to be a hand-scrolled list of fixed 76dp slots. On a 393dp phone seven of those
    // are 532dp, so the sixth destination was half off the edge and the seventh - the «واتساب» door
    // into the messaging mode - was entirely off it. Ahmed measured that on a real frame: five icons,
    // a clipped sliver, and no way into the mode at all. A bar whose last slot cannot be reached is
    // not a bar with a scrolling quirk; it is a destination that does not exist.
    //
    // Equal weights instead: each slot gets 1/n of the row, the label shrinks to fit one line, and
    // the whole bar is on screen at every width.
    // The bar's own glass: a gradient between the two papers the app draws on, and one gold hairline
    // at the top edge. Nothing about the layout changes - the row below is the same row, in the same
    // place, at the same size - which is the condition for touching the look while he is reviewing it.
    val barChrome = if (whatsAppSurface) chatColors().chrome else null
    val bar: @Composable (content: @Composable () -> Unit) -> Unit = { content ->
        if (barChrome != null) {
            Box(modifier = Modifier.fillMaxWidth().background(barChrome)) { content() }
        } else {
            GlassBarSurface { content() }
        }
    }
    bar {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 2.dp, vertical = 6.dp)
                .testTag("bottom_bar"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEach { slot ->
                // §5: the active slot is the accent green, everything else the grey the doc names.
                // The bar keeps the app's own seven-slot, hand-scrolled row - that layout is his, not
                // the reference's - and takes the reference's sizes and colours.
                val tint = if (slot.selected) {
                    if (whatsAppSurface) chatColors().action else MaterialTheme.colorScheme.primary
                } else {
                    if (whatsAppSurface) ChatSurface.tabInactive else MaterialTheme.colorScheme.onSurfaceVariant
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = slot.onClick)
                        .padding(vertical = 4.dp)
                        .testTag(slot.tag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = 34.dp, max = 44.dp)
                            .height(24.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (slot.selected) {
                                    // The pill behind the active slot follows the bar's own surface.
                                    // On the mode's white bar a cream pill was the last gold left on
                                    // a messaging screen; the reference draws it in the accent green.
                                    (if (whatsAppSurface) chatColors().action else MaterialTheme.colorScheme.primary)
                                        .copy(alpha = 0.18f)
                                } else {
                                    Color.Transparent
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(slot.icon, contentDescription = slot.labelAr, tint = tint, modifier = Modifier.size(ChatSurface.tabIcon))
                    }
                    Text(
                        text = slot.labelAr,
                        style = TextStyle(fontSize = ChatSurface.tabLabel, fontWeight = FontWeight.Medium),
                        color = tint,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun iconFor(destination: TopDestination): ImageVector = when (destination) {
    TopDestination.Home -> Icons.Outlined.Home
    TopDestination.Quran -> Icons.Outlined.List
    TopDestination.Worship -> Icons.Outlined.Star
    TopDestination.Challenges -> Icons.Outlined.CheckCircle
    TopDestination.Account -> Icons.Outlined.Person
    TopDestination.Friends -> Icons.Outlined.Face
    // Not the heart: the adhkar row on the home screen uses a heart for dhikr, and one glyph cannot
    // mean two different things on the same app. The assistant gets the robot face.
    TopDestination.Assistant -> Icons.Outlined.SmartToy
}

/** The icon for a route the WhatsApp bar shows, which is not a [TopDestination]. */
private fun iconForRoute(route: String): ImageVector = when (route) {
    com.ramadanplus.ui.nav.Routes.Statuses -> Icons.Outlined.CheckCircle
    com.ramadanplus.ui.nav.Routes.Calls -> Icons.Outlined.Face
    com.ramadanplus.ui.nav.Routes.ContactsList -> Icons.Outlined.Person
    com.ramadanplus.ui.nav.Routes.ChatList -> Icons.Outlined.List
    else -> Icons.Outlined.Home
}

/**
 * Navigation shell: five top-level destinations behind a bottom bar. The Water Glass treatment of
 * the bar is drawn by [GlassBarSurface]; the 3D ornaments are still design work for a later step and
 * are not faked here.
 *
 * The assistant button that used to float here is gone until Phase 14 gives it something to do:
 * a button that does nothing when tapped is a placeholder, and it also sat on top of the
 * playback bar's controls.
 */
@Composable
fun RamadanPlusApp(
    initialQuranSurah: Int? = null,
    initialQuranAyah: Int? = null,
    initialQuranPage: Int? = null,
    initialWorship: Boolean = false,
    initialConversation: String? = null,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination
    // Signing out is a suspend call that ends a session on the server and on this phone, so it needs
    // a scope that outlives the tap and a context that is not the account tab's.
    val scope = rememberCoroutineScope()
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    // Which half of the shell is on screen. One root state, not two stacks: the routes are the same
    // routes, and what changes is the bar and the exit control. It is remembered across process
    // death, and an unreadable value falls back to the religious side rather than to the mode.
    var appMode by remember {
        mutableStateOf(com.ramadanplus.ui.nav.AppModeStore.read(appContext))
    }
    // Read here, in the shell's own body, and not only inside the bottom bar's lambda.
    //
    // The first version read the mode only inside `bottomBar = { ... }`, and on a real phone tapping
    // «واتساب» changed the state and nothing on screen: the bar is composed inside the scaffold's own
    // subcomposition, so a state read that happens only there is not guaranteed to re-run the shell
    // that draws it. Reading it once in the body subscribes the whole shell, which is what a mode
    // switch has to do anyway - the bar, the back handler and the exit all change together.
    val currentMode = appMode
    // The religious destination to come back to. Kept as the route rather than the back stack entry:
    // entering the mode must not lose where the person was on the other side.
    var religiousRoute by remember { mutableStateOf(TopDestination.Home.route) }
    // One call, once: the player needs a context to ask the system for audio focus, and this is the
    // first place in the app where one exists. Nothing else about playback starts here.
    androidx.compose.runtime.LaunchedEffect(appContext) {
        com.ramadanplus.playback.QuranPlaybackHolder.playback.attach(appContext)
    }

    // The ringing channel, opened once the app has a shell and kept open for as long as the process
    // lives. Without this line the calls socket only started when a calls surface asked for it, so a
    // cold start that never opened the calls tab could not ring at all - the gap Hermes flagged when
    // it built the socket. It is started here rather than in a screen because a ring has to arrive
    // on whatever screen the person happens to be on.
    androidx.compose.runtime.LaunchedEffect(appContext) {
        runCatching { com.ramadanplus.ui.nav.AppDeps.calls(appContext).resume() }
    }

    // A deep link that names a surah opens the Quran tab on that surah.
    androidx.compose.runtime.LaunchedEffect(initialQuranSurah, initialQuranPage) {
        if (initialQuranSurah != null || initialQuranPage != null) {
            navController.navigate(TopDestination.Quran.route) { launchSingleTop = true }
        }
    }
    // The adhan notification opens the prayer times, not just the app.
    androidx.compose.runtime.LaunchedEffect(initialWorship) {
        if (initialWorship) {
            navController.navigate(TopDestination.Worship.route) { launchSingleTop = true }
        }
    }
    // A message notification carries the conversation it is about, so tapping it opens that thread
    // rather than the home screen. The thread route takes the id as an argument, so nothing else
    // has to be resolved here; a stale id lands on the thread screen, which reports the failure.
    androidx.compose.runtime.LaunchedEffect(initialConversation) {
        val conversationId = initialConversation
        if (!conversationId.isNullOrBlank()) {
            navController.navigate(Routes.chatThread(conversationId)) { launchSingleTop = true }
        }
    }

    // The system back button inside the mode. At a WhatsApp top-level screen it leaves the mode and
    // returns to the religious side rather than closing the app - the one place where back must not
    // exit, and the thing the navigation map calls out by name.
    androidx.activity.compose.BackHandler(
        enabled = currentMode == com.ramadanplus.ui.nav.AppMode.WhatsApp &&
            com.ramadanplus.ui.nav.WhatsAppTab.forRoute(currentRoute?.route) != null,
    ) {
        appMode = com.ramadanplus.ui.nav.AppMode.Religious
        com.ramadanplus.ui.nav.AppModeStore.write(appContext, appMode)
        navController.navigate(religiousRoute) {
            popUpTo(Routes.ChatList) { inclusive = false }
            launchSingleTop = true
        }
    }

    androidx.compose.runtime.LaunchedEffect(currentRoute?.route) {
        val route = currentRoute?.route
        if (currentMode == com.ramadanplus.ui.nav.AppMode.Religious && route != null &&
            TopDestination.fromRoute(route) != null
        ) {
            religiousRoute = route
        }
    }

    Scaffold(
        // The mode sits on a messaging app's own paper, not on the religious app's cream: the
        // approved render is white by day and near-black at night, and a chat list on cream does not
        // read as a chat app. The rows already draw the chat chrome; this is the page behind them.
        containerColor = if (appMode == com.ramadanplus.ui.nav.AppMode.WhatsApp) {
            // The render's own paper, taken from the two approved skins: white by day, the near-black
            // of the night skin after dark. chatColors().wallpaper is the chat's wallpaper, which is
            // a shade of the app's cream, and a device frame showed it reading as beige behind a list.
            if (androidx.compose.foundation.isSystemInDarkTheme()) Color(0xFF0B141A) else Color(0xFFFFFFFF)
        } else {
            MaterialTheme.colorScheme.background
        },
        bottomBar = {
            // A bar of our own rather than NavigationBar.
            //
            // With seven slots on a 411dp phone each one is about 59dp wide, and Material's selected
            // indicator is 64dp: the pill of the first and last slot is drawn past the screen edge
            // and reads as a clipped control - which is exactly what the assistant slot looked like
            // in the device screenshots. This draws a pill that fits inside its own slot, so seven
            // destinations can share the bar without any of them being cut.
            // §11 governs §5: the WhatsApp palette stops at the WhatsApp surfaces. So the bar takes
            // the reference's green-on-grey while a chat, group or friends screen is the one on
            // screen, and the app's own colours everywhere else. One bar, following the screen it
            // sits under, rather than two bars that swap.
            val whatsAppSurface = currentRoute?.hierarchy?.any { entry ->
                entry.route == Routes.ChatList ||
                    entry.route == Routes.Groups ||
                    entry.route == Routes.Friends ||
                    entry.route == Routes.Communities ||
                    entry.route == Routes.ChannelsGuide ||
                    entry.route == Routes.Calls ||
                    entry.route?.startsWith("chats/") == true ||
                    entry.route?.startsWith("groups/") == true ||
                    entry.route?.startsWith("communities/") == true ||
                    entry.route?.startsWith("channels/") == true
            } == true
            if (currentMode == com.ramadanplus.ui.nav.AppMode.WhatsApp) {
                // The messaging bar: five slots, and the exit control in the last one so it is on
                // every WhatsApp top-level screen without any screen having to draw it.
                val waDestinations = com.ramadanplus.ui.nav.WhatsAppTab.entries.map { tab ->
                    BottomBarSlot(
                        tag = tab.tag,
                        icon = iconForRoute(tab.route),
                        labelAr = tab.labelAr,
                        selected = currentRoute?.route == tab.route,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(Routes.ChatList) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                } + BottomBarSlot(
                    tag = "wa_exit",
                    icon = androidx.compose.material.icons.Icons.AutoMirrored.Outlined.ArrowBack,
                    // «خروج» read as signing out, next to a real «تسجيل الخروج» row inside حسابي.
                    // What this slot does is go back to the religious side and leave the session
                    // alone (it sets AppMode.Religious and navigates to the religious home), so it
                    // is named after where it goes.
                    labelAr = "رمضان",
                    selected = false,
                    onClick = {
                        appMode = com.ramadanplus.ui.nav.AppMode.Religious
                        com.ramadanplus.ui.nav.AppModeStore.write(appContext, appMode)
                        navController.navigate(religiousRoute) {
                            popUpTo(Routes.ChatList) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                )
                RamadanBottomBar(whatsAppSurface = true, destinations = waDestinations)
            } else {
            RamadanBottomBar(
                whatsAppSurface = whatsAppSurface,
                // الأصدقاء is not a bar slot: he asked for it out of the bar, and the page keeps
                // its own door from the chat list's empty state («افتح الأصدقاء») and from the
                // account tab. The bar shows what he reaches for, not everything that exists.
                destinations = TopDestination.entries
                    .filter { it != TopDestination.Friends }
                    .map { destination ->
                    BottomBarSlot(
                        tag = "tab_${destination.route}",
                        icon = iconFor(destination),
                        labelAr = destination.labelAr,
                        selected = currentRoute?.hierarchy?.any { it.route == destination.route } == true,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                } + BottomBarSlot(
                    // The door into the mode. It is a slot of its own rather than a setting: he asked
                    // for a bottom-bar icon labelled «واتساب», and the whole point is that it is one
                    // tap from wherever the person already is.
                    tag = "tab_whatsapp",
                    icon = androidx.compose.material.icons.Icons.Outlined.Chat,
                    labelAr = "واتساب",
                    selected = false,
                    onClick = {
                        appMode = com.ramadanplus.ui.nav.AppMode.WhatsApp
                        com.ramadanplus.ui.nav.AppModeStore.write(appContext, appMode)
                        // His first-run flow: tapping واتساب with no account shows sign-in by phone
                        // number, and signing in lands straight in the messaging UI.
                        // A guest session is not an account. Before 14 December this asked
                        // signedIn(), a guest answered yes, and the door opened a conversation
                        // list for someone who had never signed in.
                        val signedIn = AppDeps.hasPhoneAccount(appContext)
                        navController.navigate(
                            if (signedIn) {
                                com.ramadanplus.ui.nav.WhatsAppTab.landing.route
                            } else {
                                // The number, not a welcome screen: tapping the messaging tab has
                                // to say "sign in with your number", and the number is the account.
                                Routes.OnboardingPhone
                            },
                        ) { launchSingleTop = true }
                    },
                ),
            )
            }
        },
        // Nothing floats over the religious screens: the assistant used to be a disc in this corner,
        // sitting on whatever card was under it, which is a large part of why he called the screens
        // messy. The one exception is the chat list, where he asked for exactly this: «الزرار الأخضر
        // اللي بتبقى تحت» - the green button underneath. It sits at the bottom corner the way a
        // messaging app puts its new-chat button, and it opens جهات الاتصال, which is the road to a
        // conversation.
        floatingActionButton = {
            val onChatList = currentRoute?.hierarchy?.any { it.route == Routes.ChatList } == true
            if (onChatList) {
                // His order, 14 December: the + is the way in by number. It opens the number sheet
                // rather than جهات الاتصال, which lists only people the service already matched.
                var showNewChat by androidx.compose.runtime.remember {
                    androidx.compose.runtime.mutableStateOf(false)
                }
                androidx.compose.material3.FloatingActionButton(
                    onClick = { showNewChat = true },
                    // A circle, not Material's rounded square: the silhouette is how a new-chat
                    // control is recognised, and he asked for the button a messaging app draws.
                    shape = androidx.compose.foundation.shape.CircleShape,
                    containerColor = chatColors().action,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("chat_list_new_chat"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "محادثة جديدة",
                    )
                }
                if (showNewChat) {
                    androidx.compose.ui.window.Dialog(onDismissRequest = { showNewChat = false }) {
                        com.ramadanplus.ui.chat.NewChatByNumberSheet(
                            lookup = { e164 -> AppDeps.data(appContext).chat.lookupByPhone(e164) },
                            onOpenConversation = { userId ->
                                showNewChat = false
                                navController.navigate(Routes.chatWithUser(userId)) {
                                    launchSingleTop = true
                                }
                            },
                            onDismiss = { showNewChat = false },
                            // The two doors the sheet carries besides the number: a group to create,
                            // and the directory. Both already exist as screens, so neither row is a
                            // promise the app cannot keep.
                            onNewGroup = {
                                showNewChat = false
                                navController.navigate(Routes.Groups) { launchSingleTop = true }
                            },
                            onOpenContacts = {
                                showNewChat = false
                                navController.navigate(Routes.ContactsList) { launchSingleTop = true }
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopDestination.Home.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(TopDestination.Home.route) {
                HomeScreen(
                    onOpenFriends = { navController.navigate(Routes.Friends) { launchSingleTop = true } },
                    onOpenAccount = {
                        navController.navigate(TopDestination.Account.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            composable(TopDestination.Quran.route) { QuranScreen(initialSurah = initialQuranSurah, initialAyah = initialQuranAyah, initialPage = initialQuranPage) }
            composable(TopDestination.Worship.route) { WorshipScreen() }
            composable(TopDestination.Challenges.route) { ChallengesScreen() }
            composable(TopDestination.Account.route) {
                ChatModeTheme(enabled = appMode == com.ramadanplus.ui.nav.AppMode.WhatsApp) {
                AccountScreen(
                    onOpenAssistant = {
                        navController.navigate(Routes.Assistant) { launchSingleTop = true }
                    },
                    onOpenFriends = { navController.navigate(Routes.Friends) { launchSingleTop = true } },
                    onOpenGroups = { navController.navigate(Routes.Groups) { launchSingleTop = true } },
                    onOpenChat = { navController.navigate(Routes.ChatList) { launchSingleTop = true } },
                    onOpenGifts = { navController.navigate(Routes.Gifts) { launchSingleTop = true } },
                    onOpenExtras = {
                        navController.navigate(ExtrasRoutes.Hub) { launchSingleTop = true }
                    },
                    onOpenIdentity = { navController.navigate(Routes.Identity) { launchSingleTop = true } },
                    onOpenPrivacy = { navController.navigate(Routes.Privacy) { launchSingleTop = true } },
                    onOpenCards = { navController.navigate(Routes.GreetingCards) { launchSingleTop = true } },
                    onOpenFamily = { navController.navigate(Routes.FamilyHub) { launchSingleTop = true } },
                    onOpenWird = { navController.navigate(Routes.Wird) { launchSingleTop = true } },
                    onOpenRewards = { navController.navigate(Routes.Rewards) { launchSingleTop = true } },
                    onOpenEmailAccount = { navController.navigate(Routes.EmailAccount) { launchSingleTop = true } },
                    onOpenOnboarding = { navController.navigate(Routes.Onboarding) { launchSingleTop = true } },
                    onOpenBackup = { navController.navigate(Routes.Backup) { launchSingleTop = true } },
                    onSignOut = { allDevices: Boolean ->
                        // The server is told first, inside AppDeps.signOut; the tokens are cleared
                        // whether or not it answers, and the tab is left on the home screen rather
                        // than on a page that belongs to an account that has just ended.
                        scope.launch {
                            AppDeps.signOut(appContext, allDevices)
                            navController.navigate(TopDestination.Home.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                )
            
                }}
            // The assistant sits outside the five tabs: it is reached from the account tab and it
            // is the only feature here that needs a session, which the screen itself reports.
            composable(Routes.Assistant) {
                AssistantScreen(
                    onBack = { navController.popBackStack() },
                    onOpenDuas = { navController.navigate(Routes.Duas) { launchSingleTop = true } },
                )
            }

            // The Ramadan duas: the readable half of the corpus the assistant draws on, bundled so
            // it opens at iftar on a phone with no connection.
            composable(Routes.Duas) {
                DuaScreen(onBack = { navController.popBackStack() })
            }

            // Friends. Accepting a request is what creates the thread, so that path hands chat the
            // conversation id; the profile only ever has a user id and hands that to chat instead.
            composable(Routes.Friends) {
                FriendsScreen(
                    onOpenChat = { conversationId ->
                        navController.navigate(Routes.chatThread(conversationId)) { launchSingleTop = true }
                    },
                    onOpenProfile = { userId ->
                        navController.navigate(Routes.userProfile(userId)) { launchSingleTop = true }
                    },
                    onOpenStatuses = { navController.navigate(Routes.Statuses) { launchSingleTop = true } },
                    onBack = { navController.popBackStack() },
                )
            }
            // الحالات: a status for a day, read from the server's own endpoints - the tray, the
            // rings and the expiry are all its answers, and the phone only marks what was opened.
            composable(Routes.Statuses) {
                ChatModeTheme(enabled = appMode == com.ramadanplus.ui.nav.AppMode.WhatsApp) {
                com.ramadanplus.ui.statuses.StatusesScreen(
                    onBack = { navController.popBackStack() },
                    onOpenMyStatus = {
                        navController.navigate(Routes.MyStatus) { launchSingleTop = true }
                    },
                )
            
                }}
            composable(Routes.MyStatus) {
                com.ramadanplus.ui.statuses.MyStatusScreen(onBack = { navController.popBackStack() })
            }
            // §29: communities and channels. The static "new" routes are registered before the
            // {id} patterns on purpose: a pattern registered first would read "new" as an id.
            composable(Routes.Communities) {
                com.ramadanplus.ui.communities.CommunitiesScreen(
                    onOpenCommunity = { id ->
                        navController.navigate(Routes.community(id)) { launchSingleTop = true }
                    },
                    onNewCommunity = {
                        navController.navigate(Routes.NewCommunity) { launchSingleTop = true }
                    },
                    onOpenChannels = {
                        navController.navigate(Routes.ChannelsGuide) { launchSingleTop = true }
                    },
                    // The screen had no exit control at all: its onBack is nullable and the graph
                    // passed nothing, so on gesture navigation it read as a trap. Found in
                    // docs/NAVIGATION_MAP.md and fixed here.
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.NewCommunity) {
                com.ramadanplus.ui.communities.NewCommunityScreen(
                    onBack = { navController.popBackStack() },
                    onCreated = { id ->
                        navController.navigate(Routes.community(id)) { launchSingleTop = true }
                    },
                )
            }
            composable(
                route = Routes.CommunityPattern,
                arguments = listOf(navArgument(Routes.Args.CommunityId) { type = NavType.StringType }),
            ) { entry ->
                com.ramadanplus.ui.communities.CommunityScreen(
                    communityId = entry.arguments?.getString(Routes.Args.CommunityId).orEmpty(),
                    onOpenChat = { conversationId ->
                        navController.navigate(Routes.chatThread(conversationId)) { launchSingleTop = true }
                    },
                    onBack = { navController.popBackStack() },
                )
            }
            // §37: invites, my code, and adding groups.
            composable(Routes.InviteScan) {
                com.ramadanplus.ui.invite.QrScanScreen(
                    onClose = { navController.popBackStack() },
                    onOpenMyCode = {
                        navController.navigate(Routes.InviteMyCode) { launchSingleTop = true }
                    },
                )
            }
            composable(Routes.InviteMyCode) {
                com.ramadanplus.ui.invite.MyCodeScreen(onClose = { navController.popBackStack() })
            }
            composable(Routes.InviteAddGroups) {
                com.ramadanplus.ui.invite.AddGroupsScreen(onClose = { navController.popBackStack() })
            }
            composable(
                route = Routes.InviteGroupPattern,
                arguments = listOf(navArgument("groupId") { type = NavType.StringType }),
            ) { entry ->
                com.ramadanplus.ui.invite.InviteMembersScreen(
                    groupId = entry.arguments?.getString("groupId").orEmpty(),
                    onClose = { navController.popBackStack() },
                )
            }
            // §32 / §36: a conversation's contact info, and a new contact.
            composable(
                route = Routes.ContactInfoPattern,
                arguments = listOf(navArgument(Routes.Args.ConversationId) { type = NavType.StringType }),
            ) { entry ->
                com.ramadanplus.ui.contacts.ContactInfoScreen(
                    conversationId = entry.arguments?.getString(Routes.Args.ConversationId).orEmpty(),
                    onBack = { navController.popBackStack() },
                    onOpenChat = { conversationId ->
                        navController.navigate(Routes.chatThread(conversationId)) { launchSingleTop = true }
                    },
                )
            }
            composable(Routes.NewContact) {
                com.ramadanplus.ui.contacts.NewContactScreen(
                    onClose = { navController.popBackStack() },
                    onOpenFriends = { navController.navigate(Routes.Friends) { launchSingleTop = true } },
                )
            }
            composable(Routes.Calls) {
                ChatModeTheme(enabled = appMode == com.ramadanplus.ui.nav.AppMode.WhatsApp) {
                com.ramadanplus.ui.calls.CallsTabScreen(
                    onBack = { navController.popBackStack() },
                    gateway = androidx.compose.runtime.remember(appContext) {
                        AppDeps.calls(appContext)
                    },
                    onOpenNewCall = {
                        navController.navigate(Routes.NewCall) { launchSingleTop = true }
                    },
                    onOpenDetails = { info ->
                        navController.navigate(Routes.callDetails(info.id)) { launchSingleTop = true }
                    },
                )
            
                }}
            composable(Routes.NewCall) {
                com.ramadanplus.ui.calls.NewCallScreen(
                    onBack = { navController.popBackStack() },
                    gateway = androidx.compose.runtime.remember(appContext) {
                        AppDeps.calls(appContext)
                    },
                    onOpenGroup = { navController.navigate(Routes.Groups) { launchSingleTop = true } },
                    onCallStarted = { navController.popBackStack() },
                )
            }
            composable(
                route = Routes.CallDetailsPattern,
                arguments = listOf(navArgument(Routes.Args.CallId) { type = NavType.StringType }),
            ) { entry ->
                com.ramadanplus.ui.calls.CallDetailsScreen(
                    callId = entry.arguments?.getString(Routes.Args.CallId).orEmpty(),
                    gateway = androidx.compose.runtime.remember(appContext) {
                        AppDeps.calls(appContext)
                    },
                    onBack = { navController.popBackStack() },
                    onOpenThread = { conversationId ->
                        navController.navigate(Routes.chatThread(conversationId)) { launchSingleTop = true }
                    },
                    onCallStarted = { navController.popBackStack() },
                )
            }
            composable(Routes.ChannelsGuide) {
                com.ramadanplus.ui.communities.ChannelsGuideScreen(
                    onOpenChannel = { id ->
                        navController.navigate(Routes.channel(id)) { launchSingleTop = true }
                    },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.NewChannel) {
                com.ramadanplus.ui.communities.NewChannelScreen(
                    onBack = { navController.popBackStack() },
                    onCreated = { id ->
                        navController.navigate(Routes.channel(id)) { launchSingleTop = true }
                    },
                )
            }
            composable(
                route = Routes.ChannelPattern,
                arguments = listOf(navArgument(Routes.Args.ChannelId) { type = NavType.StringType }),
            ) { entry ->
                val channelId = entry.arguments?.getString(Routes.Args.ChannelId).orEmpty()
                com.ramadanplus.ui.communities.ChannelScreen(
                    channelId = channelId,
                    onOpenInfo = {
                        navController.navigate(Routes.channelInfo(channelId)) { launchSingleTop = true }
                    },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = Routes.ChannelInfoPattern,
                arguments = listOf(navArgument(Routes.Args.ChannelId) { type = NavType.StringType }),
            ) { entry ->
                com.ramadanplus.ui.communities.ChannelInfoScreen(
                    channelId = entry.arguments?.getString(Routes.Args.ChannelId).orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = Routes.UserProfilePattern,
                arguments = listOf(navArgument(Routes.Args.UserId) { type = NavType.StringType }),
            ) { entry ->
                val userId = entry.arguments?.getString(Routes.Args.UserId).orEmpty()
                UserProfileScreen(
                    userId = userId,
                    onOpenChat = { id ->
                        navController.navigate(Routes.chatWithUser(id)) { launchSingleTop = true }
                    },
                    onGift = { id ->
                        navController.navigate(Routes.giftSend(id)) { launchSingleTop = true }
                    },
                    onBack = { navController.popBackStack() },
                )
            }

            // Groups. Detail hands the group's own conversation id to chat; it creates nothing.
            composable(Routes.Groups) {
                GroupsScreen(
                    onOpenGroup = { groupId ->
                        navController.navigate(Routes.groupDetail(groupId)) { launchSingleTop = true }
                    },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = Routes.GroupDetailPattern,
                arguments = listOf(navArgument(Routes.Args.GroupId) { type = NavType.StringType }),
            ) { entry ->
                val groupId = entry.arguments?.getString(Routes.Args.GroupId).orEmpty()
                GroupDetailScreen(
                    groupId = groupId,
                    onBack = { navController.popBackStack() },
                    onOpenChat = { conversationId ->
                        navController.navigate(Routes.chatThread(conversationId)) { launchSingleTop = true }
                    },
                )
            }

            // RAMADAN CHAT.
            // The accounts flow. It closes back to wherever it was opened from, and a verified
            // code ends it by itself: the flow never shows a success screen for a route that did
            // not answer.
            composable(Routes.Onboarding) {
                com.ramadanplus.ui.onboarding.OnboardingFlowScreen(
                    onClose = { navController.popBackStack() },
                    onSignedIn = { navController.popBackStack() },
                )
            }
            composable(Routes.OnboardingPhone) {
                com.ramadanplus.ui.onboarding.OnboardingFlowScreen(
                    onClose = { navController.popBackStack() },
                    // This route is the door's: the person tapped واتساب with no account, and the
                    // comment on that slot says signing in lands straight in the messaging UI.
                    // Popping back would land them on the religious home instead - the door's whole
                    // promise broken one screen after it was made - so the flow is replaced by the
                    // chats tab rather than popped.
                    onSignedIn = {
                        navController.navigate(com.ramadanplus.ui.nav.WhatsAppTab.landing.route) {
                            popUpTo(Routes.OnboardingPhone) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    startAtPhone = true,
                )
            }
            // The contacts directory: every person, in letter sections, with the actions sheet.
            // It is the Contacts slot of the messaging bar, and it is also reachable from the chat
            // list's menu, so it is a destination of its own rather than a sheet.
            // The mode's own «حسابي»: a profile row and a short settings list, not the religious
            // account screen. Wrapped in the mode's palette like the other mode screens.
            composable(Routes.AboutCredits) {
                com.ramadanplus.ui.about.AboutScreen(
                    page = com.ramadanplus.ui.about.AboutPage.Credits,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.ModeYou) {
                ChatModeTheme(enabled = appMode == com.ramadanplus.ui.nav.AppMode.WhatsApp) {
                    ModeYouScreen(
                        onOpenAccountInfo = {
                            navController.navigate(Routes.EmailAccount) { launchSingleTop = true }
                        },
                        onOpenEmailAccount = {
                            navController.navigate(Routes.EmailAccount) { launchSingleTop = true }
                        },
                        onOpenPhoneAccount = {
                            navController.navigate(Routes.Onboarding) { launchSingleTop = true }
                        },
                        onOpenBackup = {
                            navController.navigate(Routes.Backup) { launchSingleTop = true }
                        },
                        onOpenPrivacy = {
                            navController.navigate(Routes.Privacy) { launchSingleTop = true }
                        },
                        onOpenRewards = {
                            navController.navigate(Routes.Rewards) { launchSingleTop = true }
                        },
                        onOpenNotifications = {
                            navController.navigate(Routes.Notifications) { launchSingleTop = true }
                        },
                        onOpenAbout = {
                            navController.navigate(Routes.AboutCredits) { launchSingleTop = true }
                        },
                        onOpenSignup = {
                            navController.navigate(Routes.Onboarding) { launchSingleTop = true }
                        },
                        onSignOut = { allDevices: Boolean ->
                            scope.launch {
                                AppDeps.signOut(appContext, allDevices)
                                navController.navigate(Routes.ModeYou) { launchSingleTop = true }
                            }
                        },
                    )
                }
            }
            composable(Routes.ContactsList) {
                ChatModeTheme(enabled = appMode == com.ramadanplus.ui.nav.AppMode.WhatsApp) {
                com.ramadanplus.ui.contacts.directory.ContactsListScreen(
                    // A tab root has nothing behind it. When the religious side pushes this screen
                    // there is, and the control is drawn.
                    onBack = if (appMode == com.ramadanplus.ui.nav.AppMode.WhatsApp) {
                        null
                    } else {
                        { navController.popBackStack() }
                    },
                    onOpenChat = { userId ->
                        navController.navigate(Routes.chatWithUser(userId)) { launchSingleTop = true }
                    },
                    onOpenProfile = { userId ->
                        navController.navigate(Routes.userProfile(userId)) { launchSingleTop = true }
                    },
                    onOpenFriends = { navController.navigate(Routes.Friends) { launchSingleTop = true } },
                )
            
                }}
            // A conversation's media, links and documents. The screen pages the conversation's own
            // messages and filters them on the phone, because the contract has no media route; it
            // says how many messages it read and offers to read older ones.
            composable(
                route = Routes.MediaSearchPattern,
                arguments = listOf(navArgument(Routes.Args.ConversationId) { type = NavType.StringType }),
            ) { entry ->
                com.ramadanplus.ui.contacts.directory.MediaSearchScreen(
                    conversationId = entry.arguments?.getString(Routes.Args.ConversationId).orEmpty(),
                    onBack = { navController.popBackStack() },
                    onOpenMessage = { conversationId, _ ->
                        navController.navigate(Routes.chatThread(conversationId)) { launchSingleTop = true }
                    },
                )
            }
            composable(Routes.ChatList) {
                ChatModeTheme(enabled = appMode == com.ramadanplus.ui.nav.AppMode.WhatsApp) {
                ChatListScreen(
                    onOpenThread = { conversationId ->
                        navController.navigate(Routes.chatThread(conversationId)) { launchSingleTop = true }
                    },
                    onOpenFriends = { navController.navigate(Routes.Friends) { launchSingleTop = true } },
                    onOpenNotifications = {
                        navController.navigate(Routes.Notifications) { launchSingleTop = true }
                    },
                    onOpenCommunities = {
                        navController.navigate(Routes.Communities) { launchSingleTop = true }
                    },
                    onOpenInvites = {
                        navController.navigate(Routes.InviteScan) { launchSingleTop = true }
                    },
                    onOpenContacts = {
                        navController.navigate(Routes.ContactsList) { launchSingleTop = true }
                    },
                    onWhatsAppPaper = appMode == com.ramadanplus.ui.nav.AppMode.WhatsApp,
                    onOpenNewContact = {
                        navController.navigate(Routes.NewContact) { launchSingleTop = true }
                    },
                )
            
                }}
            // §19: the in-app notifications screen. Its own route, so closing it returns to whatever
            // was underneath rather than to the list by hand.
            composable(Routes.Notifications) {
                NotificationsScreen(
                    onOpenConversation = { conversationId ->
                        navController.navigate(Routes.chatThread(conversationId)) { launchSingleTop = true }
                    },
                    onClose = { navController.popBackStack() },
                )
            }
            composable(
                route = Routes.ChatThreadPattern,
                arguments = listOf(navArgument(Routes.Args.ConversationId) { type = NavType.StringType }),
            ) { entry ->
                val conversationId = entry.arguments?.getString(Routes.Args.ConversationId).orEmpty()
                ChatThreadScreen(
                    conversationId = conversationId,
                    onOpenCalls = {
                        navController.navigate(Routes.Calls) { launchSingleTop = true }
                    },
                    onOpenContactInfo = {
                        navController.navigate(Routes.contactInfo(conversationId)) { launchSingleTop = true }
                    },
                )
            }
            composable(
                route = Routes.ChatWithUserPattern,
                arguments = listOf(navArgument(Routes.Args.UserId) { type = NavType.StringType }),
            ) { entry ->
                val userId = entry.arguments?.getString(Routes.Args.UserId).orEmpty()
                ChatWithUserScreen(
                    onBack = { navController.popBackStack() },
                    userId = userId,
                    onOpenThread = { conversationId ->
                        // The resolution screen is done once the thread is open: leaving it on the
                        // back stack would put a "opening the chat" panel behind the chat itself.
                        navController.navigate(Routes.chatThread(conversationId)) {
                            popUpTo(Routes.ChatWithUserPattern) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }

            // Rewards. The hub and the four lists under it read one endpoint; each screen asks for
            // itself so a deep link or a back-stack restore never depends on the hub having run.
            composable(Routes.Rewards) {
                RewardsScreen(
                    onOpenBadges = { navController.navigate(Routes.RewardsBadges) { launchSingleTop = true } },
                    onOpenCertificates = { navController.navigate(Routes.RewardsCertificates) { launchSingleTop = true } },
                    onOpenTitles = { navController.navigate(Routes.RewardsTitles) { launchSingleTop = true } },
                    onOpenFrames = { navController.navigate(Routes.RewardsFrames) { launchSingleTop = true } },
                    onOpenHistory = { navController.navigate(Routes.PointsHistory) { launchSingleTop = true } },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.RewardsBadges) {
                BadgesScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.RewardsCertificates) {
                CertificatesScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.RewardsTitles) {
                TitlesScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.RewardsFrames) {
                FramesScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.PointsHistory) {
                PointsHistoryScreen(onBack = { navController.popBackStack() })
            }

            // Gifts. Sending is its own screen so the catalogue and the note are not a dialog.
            composable(Routes.Gifts) {
                GiftsScreen(
                    onBack = { navController.popBackStack() },
                    onSendTo = { userId ->
                        navController.navigate(Routes.giftSend(userId)) { launchSingleTop = true }
                    },
                    onOpenFriends = { navController.navigate(Routes.Friends) { launchSingleTop = true } },
                )
            }
            composable(
                route = Routes.GiftSendPattern,
                arguments = listOf(navArgument(Routes.Args.UserId) { type = NavType.StringType }),
            ) { entry ->
                val userId = entry.arguments?.getString(Routes.Args.UserId).orEmpty()
                GiftSendScreen(
                    onBack = { navController.popBackStack() },
                    userId = userId,
                    onSent = { navController.popBackStack() },
                )
            }

            // الخصوصية: the two switches the server keeps, reachable from the account tab.
            composable(Routes.Privacy) {
                com.ramadanplus.ui.account.PrivacyScreen(onBack = { navController.popBackStack() })
            }
            // Your own username and friend code, which is what makes you findable at all.
            composable(Routes.Identity) {
                com.ramadanplus.ui.account.IdentityScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.EmailAccount) {
                com.ramadanplus.ui.account.EmailAccountScreen(
                    onBack = { navController.popBackStack() },
                    onCreateAccount = {
                        navController.navigate(Routes.Onboarding) { launchSingleTop = true }
                    },
                )
            }
            composable(Routes.Backup) {
                com.ramadanplus.ui.backup.BackupScreen(onBack = { navController.popBackStack() })
            }

            // Phase 13 extras B: greeting cards, the family hub and the wird plan. Its voice
            // assistant is deliberately not registered - the assistant stream owns voice, and two
            // microphones behind two rows is one row too many.
            composable(Routes.GreetingCards) {
                com.ramadanplus.ui.extrasb.GreetingCardsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.FamilyHub) {
                com.ramadanplus.ui.extrasb.FamilyHubScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.Wird) {
                com.ramadanplus.ui.extrasb.WirdScreen(onBack = { navController.popBackStack() })
            }

            // The six Phase 13 extras. One call registers all seven routes, and each screen's own
            // back goes through the stack like every other non-tab screen here.
            extrasGraph(
                onNavigate = { route ->
                    navController.navigate(route) { launchSingleTop = true }
                },
                onBack = { navController.popBackStack() },
            )
        }
    }
}
