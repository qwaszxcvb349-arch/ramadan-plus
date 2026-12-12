package com.ramadanplus.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ramadanplus.core.model.TopDestination
import com.ramadanplus.ui.assistant.AssistantScreen
import com.ramadanplus.ui.duas.DuaScreen
import com.ramadanplus.ui.chat.ChatListScreen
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
import androidx.compose.material3.Surface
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
private fun RamadanBottomBar(destinations: List<BottomBarSlot>) {
    // Seven destinations do not fit across a phone at his font scale, and he asked for all seven
    // rather than a group or shortened labels: so the row scrolls by hand, every slot keeps a
    // comfortable fixed width with its label intact, and the selected one is brought into view when
    // a screen is opened from anywhere else.
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val slotWidth = 76.dp
    val selectedIndex = destinations.indexOfFirst { it.selected }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex < 0) return@LaunchedEffect
        val slotPx = with(density) { slotWidth.toPx() }
        val target = (selectedIndex * slotPx - slotPx).toInt().coerceAtLeast(0)
        scroll.animateScrollTo(target)
    }
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scroll)
                .navigationBarsPadding()
                .padding(horizontal = 2.dp, vertical = 6.dp)
                .testTag("bottom_bar"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEach { slot ->
                val tint = if (slot.selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Column(
                    modifier = Modifier
                        .width(slotWidth)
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
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                } else {
                                    Color.Transparent
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(slot.icon, contentDescription = slot.labelAr, tint = tint, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = slot.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

private fun iconFor(destination: TopDestination): ImageVector = when (destination) {
    TopDestination.Home -> Icons.Filled.Home
    TopDestination.Quran -> Icons.Filled.List
    TopDestination.Worship -> Icons.Filled.Star
    TopDestination.Challenges -> Icons.Filled.CheckCircle
    TopDestination.Account -> Icons.Filled.Person
    TopDestination.Friends -> Icons.Filled.Face
    TopDestination.Assistant -> Icons.Filled.Favorite
}

/**
 * Navigation shell: five top-level destinations behind a bottom bar. The Water Glass treatment
 * of the bar and the 3D ornaments are design work for the next step, not faked here.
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
    // One call, once: the player needs a context to ask the system for audio focus, and this is the
    // first place in the app where one exists. Nothing else about playback starts here.
    androidx.compose.runtime.LaunchedEffect(appContext) {
        com.ramadanplus.playback.QuranPlaybackHolder.playback.attach(appContext)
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

    val routeNow = currentRoute?.route
    val showAssistantButton = routeNow == TopDestination.Home.route ||
        routeNow == TopDestination.Worship.route ||
        routeNow == TopDestination.Challenges.route ||
        routeNow == TopDestination.Account.route

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // A bar of our own rather than NavigationBar.
            //
            // With seven slots on a 411dp phone each one is about 59dp wide, and Material's selected
            // indicator is 64dp: the pill of the first and last slot is drawn past the screen edge
            // and reads as a clipped control - which is exactly what the assistant slot looked like
            // in the device screenshots. This draws a pill that fits inside its own slot, so seven
            // destinations can share the bar without any of them being cut.
            RamadanBottomBar(
                destinations = TopDestination.entries.map { destination ->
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
                },
            )
        },
        // The assistant floats, as the prompt asks, and the bar goes back to its own five: with
        // seven slots the bar was carrying two destinations the prompt puts elsewhere (the
        // conversations live on the account tab). It is hidden on the Quran tab because that is
        // where the player bar lives, and a floating button over a player's controls is the exact
        // overlap that made the first version of this button a bug; it is hidden on its own screen
        // because a button that opens the screen you are on does nothing.
        floatingActionButton = {
            if (showAssistantButton) {
                // Round, not an extended pill. The pill was drawn as a wide label and it covered a
                // whole line of whatever it floated over - a prayer time on the timetable, the
                // words of the daily duaa on the home. A round button covers the corner of one card
                // instead, and its content description is the name the pill used to print.
                FloatingActionButton(
                    onClick = { navController.navigate(Routes.Assistant) { launchSingleTop = true } },
                    modifier = Modifier.testTag("fab_assistant"),
                ) {
                    Icon(Icons.Filled.Face, contentDescription = "المساعد")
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
                    onOpenCards = { navController.navigate(Routes.GreetingCards) { launchSingleTop = true } },
                    onOpenFamily = { navController.navigate(Routes.FamilyHub) { launchSingleTop = true } },
                    onOpenWird = { navController.navigate(Routes.Wird) { launchSingleTop = true } },
                    onOpenRewards = { navController.navigate(Routes.Rewards) { launchSingleTop = true } },
                    onOpenEmailAccount = { navController.navigate(Routes.EmailAccount) { launchSingleTop = true } },
                    onOpenBackup = { navController.navigate(Routes.Backup) { launchSingleTop = true } },
                    onSignOut = {
                        // The server is told first, inside AppDeps.signOut; the tokens are cleared
                        // whether or not it answers, and the tab is left on the home screen rather
                        // than on a page that belongs to an account that has just ended.
                        scope.launch {
                            AppDeps.signOut(appContext)
                            navController.navigate(TopDestination.Home.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                )
            }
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
                )
            }
            // الحالات: a status for a day, read from the server's own endpoints - the tray, the
            // rings and the expiry are all its answers, and the phone only marks what was opened.
            composable(Routes.Statuses) {
                com.ramadanplus.ui.statuses.StatusesScreen(onBack = { navController.popBackStack() })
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
                )
            }

            // Groups. Detail hands the group's own conversation id to chat; it creates nothing.
            composable(Routes.Groups) {
                GroupsScreen(
                    onOpenGroup = { groupId ->
                        navController.navigate(Routes.groupDetail(groupId)) { launchSingleTop = true }
                    },
                )
            }
            composable(
                route = Routes.GroupDetailPattern,
                arguments = listOf(navArgument(Routes.Args.GroupId) { type = NavType.StringType }),
            ) { entry ->
                val groupId = entry.arguments?.getString(Routes.Args.GroupId).orEmpty()
                GroupDetailScreen(
                    groupId = groupId,
                    onOpenChat = { conversationId ->
                        navController.navigate(Routes.chatThread(conversationId)) { launchSingleTop = true }
                    },
                )
            }

            // RAMADAN CHAT.
            composable(Routes.ChatList) {
                ChatListScreen(
                    onOpenThread = { conversationId ->
                        navController.navigate(Routes.chatThread(conversationId)) { launchSingleTop = true }
                    },
                    onOpenFriends = { navController.navigate(Routes.Friends) { launchSingleTop = true } },
                )
            }
            composable(
                route = Routes.ChatThreadPattern,
                arguments = listOf(navArgument(Routes.Args.ConversationId) { type = NavType.StringType }),
            ) { entry ->
                val conversationId = entry.arguments?.getString(Routes.Args.ConversationId).orEmpty()
                ChatThreadScreen(conversationId = conversationId)
            }
            composable(
                route = Routes.ChatWithUserPattern,
                arguments = listOf(navArgument(Routes.Args.UserId) { type = NavType.StringType }),
            ) { entry ->
                val userId = entry.arguments?.getString(Routes.Args.UserId).orEmpty()
                ChatWithUserScreen(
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
                    userId = userId,
                    onSent = { navController.popBackStack() },
                )
            }

            // Your own username and friend code, which is what makes you findable at all.
            composable(Routes.Identity) {
                com.ramadanplus.ui.account.IdentityScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.EmailAccount) {
                com.ramadanplus.ui.account.EmailAccountScreen(onBack = { navController.popBackStack() })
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
            extrasGraph(onNavigate = { route ->
                navController.navigate(route) { launchSingleTop = true }
            })
        }
    }
}
