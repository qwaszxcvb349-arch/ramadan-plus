package com.ramadanplus.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ramadanplus.core.model.TopDestination
import com.ramadanplus.ui.quran.QuranScreen

private fun iconFor(destination: TopDestination): ImageVector = when (destination) {
    TopDestination.Home -> Icons.Filled.Home
    TopDestination.Quran -> Icons.Filled.List
    TopDestination.Worship -> Icons.Filled.Star
    TopDestination.Challenges -> Icons.Filled.CheckCircle
    TopDestination.Account -> Icons.Filled.Person
}

/**
 * Navigation shell: five top-level destinations behind a bottom bar, with the smart
 * assistant as a floating button (spec Phase 2). The Water Glass treatment of the bar
 * and the 3D ornaments are design work for the next step, not faked here.
 */
@Composable
fun RamadanPlusApp(initialQuranSurah: Int? = null) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination

    // A deep link that names a surah opens the Quran tab on that surah.
    androidx.compose.runtime.LaunchedEffect(initialQuranSurah) {
        if (initialQuranSurah != null) {
            navController.navigate(TopDestination.Quran.route) { launchSingleTop = true }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                TopDestination.entries.forEach { destination ->
                    val selected = currentRoute?.hierarchy?.any { it.route == destination.route } == true
                    NavigationBarItem(
                        modifier = Modifier.testTag("tab_${destination.route}"),
                        selected = selected,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(iconFor(destination), contentDescription = null) },
                        label = { Text(destination.labelAr) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                modifier = Modifier.testTag("fab_assistant"),
                onClick = { /* Phase 14: opens the Ramadan assistant. */ },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Filled.Face, contentDescription = "المساعد الذكي")
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopDestination.Home.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(TopDestination.Home.route) { HomeScreen() }
            composable(TopDestination.Quran.route) { QuranScreen(initialSurah = initialQuranSurah) }
            composable(TopDestination.Worship.route) { WorshipScreen() }
            composable(TopDestination.Challenges.route) { ChallengesScreen() }
            composable(TopDestination.Account.route) { AccountScreen() }
        }
    }
}
