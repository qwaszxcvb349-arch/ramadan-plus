package com.ramadanplus.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.account.IdentityCache
import com.ramadanplus.ui.nav.AppDeps

/**
 * The mode's own «حسابي»: a profile row and a short list of settings, the way a messaging app draws
 * it, instead of the religious account screen.
 *
 * Main's words, after comparing the two side by side: the religious account tab is "a long
 * explanatory paragraph, «حسابك / متعلق بحساب على الموبايل ده / احذف حسابي», then gold chevron rows",
 * and it is "the single biggest mismatch in the mode". The religious screen stays exactly as it is
 * for the religious side; this is the mode's own.
 *
 * Two rules are kept from the rest of the project: a row is drawn only when it leads somewhere that
 * exists, and a signed-out tab says there is no account yet and offers the way to make one, rather
 * than telling a person who never signed in that their session expired.
 */
@Composable
fun ModeYouScreen(
    onOpenAccountInfo: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSignup: () -> Unit,
    onSignOut: (allDevices: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Read on every composition, not remembered: signing out and back in happens on this tab, and a
    // remembered answer would keep drawing a profile for an account that has already ended.
    val signedIn = AppDeps.session(context).signedIn()
    val identity = remember(signedIn) { IdentityCache(context).read() }
    var askingToSignOut by remember { mutableStateOf(false) }
    val chat = chatColors()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("screen_mode_you"),
    ) {
        Text(
            text = "حسابي",
            style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = Space.screen, end = Space.screen, top = Space.l),
        )

        // The profile row: picture, name, and the one line that identifies the account to a friend.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = signedIn, onClick = onOpenAccountInfo)
                .padding(horizontal = Space.screen, vertical = Space.l)
                .testTag("mode_you_profile"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(ChatSurface.listAvatarFill),
            ) {
                Text(
                    text = ChatFormat.initials(identity?.displayName ?: ""),
                    style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
                    color = androidx.compose.ui.graphics.Color.White,
                )
            }
            Spacer(Modifier.size(Space.m))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (signedIn) (identity?.displayName ?: "حسابك") else "لسه مفيش حساب",
                    style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("mode_you_name"),
                )
                Text(
                    text = when {
                        !signedIn -> "سجّل رقمك، وسجل دخولك، وتقدر تكلم أي حد عنده التطبيق."
                        identity?.friendCode != null -> "كود الصديق ${identity.friendCode}"
                        identity?.username != null -> "@${identity.username}"
                        else -> "الحساب جاهز على الموبايل ده"
                    },
                    style = TextStyle(fontSize = 14.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Space.xxs).testTag("mode_you_line"),
                )
            }
        }

        if (!signedIn) {
            // The honest signed-out state: no account has ever existed on this phone, so the door is
            // signup, not "sign in again".
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Space.screen)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(Space.m)
                    .testTag("mode_you_no_account"),
            ) {
                Column {
                    Text(
                        text = "مفيش حساب على الموبايل ده لسه",
                        style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "اكتب رقمك، وهيوصلك كود، وبعدها تقدر تحادث أي حد عنده التطبيق.",
                        style = TextStyle(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.xxs),
                    )
                    Text(
                        text = "سجّل حسابك",
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        color = chat.action,
                        modifier = Modifier
                            .padding(top = Space.s)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenSignup)
                            .testTag("mode_you_signup"),
                    )
                }
            }
            Spacer(Modifier.height(Space.l))
        }

        ModeYouRow("الحساب", "mode_you_account", onOpenAccountInfo)
        ModeYouRow("الإشعارات", "mode_you_notifications", onOpenNotifications)
        ModeYouRow("النسخ الاحتياطي", "mode_you_backup", onOpenBackup)
        if (signedIn) {
            ModeYouRow("تسجيل الخروج", "mode_you_signout", { askingToSignOut = true })
        }
        Spacer(Modifier.height(Space.xxl))
        // The same clearance the other four tabs keep, so the last row can finish above the bar.
        Spacer(Modifier.height(ChatSurface.listBottomClearance))
    }

    if (askingToSignOut) {
        AlertDialog(
            onDismissRequest = { askingToSignOut = false },
            title = { Text("تسجيل الخروج؟") },
            text = { Text("تقدمك في الختمة والأذكار والنقاط يبقى مع حسابك.") },
            confirmButton = {
                TextButton(
                    onClick = { askingToSignOut = false; onSignOut(false) },
                    modifier = Modifier.testTag("mode_you_signout_this"),
                ) { Text("الجهاز ده") }
            },
            dismissButton = {
                Column {
                    TextButton(
                        onClick = { askingToSignOut = false; onSignOut(true) },
                        modifier = Modifier.testTag("mode_you_signout_all"),
                    ) { Text("كل الأجهزة") }
                    TextButton(onClick = { askingToSignOut = false }) { Text("إلغاء") }
                }
            },
        )
    }
}

/** One settings row: a label and a chevron, no card, the way the reference draws the list. */
@Composable
private fun ModeYouRow(label: String, tag: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Space.screen, vertical = Space.m)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 16.sp),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "‹",
            style = TextStyle(fontSize = 20.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
