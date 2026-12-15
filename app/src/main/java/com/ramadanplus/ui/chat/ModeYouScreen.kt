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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
 * The mode's «حسابي».
 *
 * Structure follows the redesign spec main sent at 09:19 - the account card first with its state,
 * then sections grouped by what a row does, and two separate signed-in and signed-out states.
 * Everything else follows this app: the palette is the mode's own (white page, green action, grey
 * secondary) because the spec's navy and gold belong to the religious identity, and a row is drawn
 * only when it leads somewhere that exists.
 *
 * Two spec items are deliberately absent, and the reasons are the tree's:
 *  - the loading state: the account is read from this phone's own storage, so there is no wait to
 *    draw a spinner for, and a spinner that flashes for one frame is worse than none;
 *  - the points and level rows: there is no points read on this screen yet, and a row showing a
 *    zero it has not loaded is the "shows zero while loading" the spec itself forbids.
 */
@Composable
fun ModeYouScreen(
    onOpenAccountInfo: () -> Unit,
    onOpenEmailAccount: () -> Unit,
    onOpenPhoneAccount: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenRewards: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenSignup: () -> Unit,
    onSignOut: (allDevices: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Read on every composition, not remembered: signing out and back in happens on this tab.
    val signedIn = AppDeps.session(context).signedIn()
    // A session is not an account. The card drew «مسجل الدخول» on a guest, because this screen
    // asked the same question the door did: are there tokens. The pill and the signup doors follow
    // the account kind now, so a guest is told the truth - there is no account on this phone yet.
    val phoneAccount = AppDeps.hasPhoneAccount(context)
    val identity = remember(signedIn) { IdentityCache(context).read() }
    var askingToSignOut by remember { mutableStateOf(false) }
    val chat = chatColors()
    val accent = chat.action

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

        // The account card, and the whole point of the redesign: who you are, first, in one place,
        // with the state written on it instead of implied by rows further down.
        ElevatedCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.m, vertical = Space.s)
                .testTag("mode_you_card"),
        ) {
            Column(modifier = Modifier.padding(Space.m)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(ChatSurface.listAvatarFill),
                    ) {
                        if (signedIn && identity?.displayName != null) {
                            Text(
                                text = ChatFormat.initials(identity.displayName),
                                style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Spacer(Modifier.size(Space.m))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (signedIn) {
                                identity?.displayName ?: "حسابك"
                            } else {
                                "أنت غير مسجل الدخول"
                            },
                            style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("mode_you_name"),
                        )
                        Text(
                            text = when {
                                !signedIn -> "اعمل حساب بالمصري: رقمك، وبعده إيميلك، وبعده الكود."
                                identity?.friendCode != null -> "كود الصديق ${identity.friendCode}"
                                identity?.username != null -> "@${identity.username}"
                                else -> "الحساب جاهز على الموبايل ده"
                            },
                            style = TextStyle(fontSize = 14.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp).testTag("mode_you_line"),
                        )
                    }
                    if (phoneAccount) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .padding(horizontal = Space.s, vertical = 4.dp)
                                .testTag("mode_you_state"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "مسجل الدخول",
                                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                color = accent,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                    }
                }

                if (!phoneAccount) {
                    // The signed-out state is its own shape: the sentence that says what an account
                    // is for, then the two doors, both of which lead into the one signup flow.
                    Text(
                        text = "مفيش حساب على الموبايل ده لسه. حساب واحد بيفتح جانب رمضان وجانب الرسائل.",
                        style = TextStyle(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.m).testTag("mode_you_no_account"),
                    )
                    ModeYouButton(
                        label = "إنشاء حساب جديد",
                        tag = "mode_you_signup",
                        filled = true,
                        onClick = onOpenSignup,
                    )
                    ModeYouButton(
                        label = "الدخول برقم الموبايل",
                        tag = "mode_you_signin",
                        filled = false,
                        onClick = onOpenPhoneAccount,
                    )
                }
            }
        }

        ModeYouSection("إدارة الحساب") {
            ModeYouRow("اسم المستخدم وكود الصديق", "mode_you_identity", Icons.Outlined.Person, onOpenAccountInfo)
            ModeYouRow("حساب بالبريد الإلكتروني", "mode_you_email", Icons.Outlined.Email, onOpenEmailAccount)
            ModeYouRow("حساب برقم الموبايل", "mode_you_phone", Icons.Outlined.Phone, onOpenPhoneAccount)
            ModeYouRow("نسخة احتياطية", "mode_you_backup", Icons.Outlined.Backup, onOpenBackup)
            // The two account switches the server keeps, reachable from this tab as well: a person
            // looking for them should not have to switch back to the religious half to find them.
            ModeYouRow("الخصوصية", "mode_you_privacy", Icons.Outlined.Lock, onOpenPrivacy)
            ModeYouRow("المكافآت والنقاط", "mode_you_rewards", Icons.Outlined.Star, onOpenRewards)
        }

        ModeYouSection("المحادثات") {
            ModeYouRow("الإشعارات", "mode_you_notifications", Icons.Outlined.Notifications, onOpenNotifications)
        }

        ModeYouSection("عن التطبيق") {
            ModeYouRow("عن التطبيق والمصادر", "mode_you_about", Icons.Outlined.Info, onOpenAbout)
        }

        if (signedIn) {
            ModeYouSection("الخروج") {
                ModeYouRow(
                    label = "تسجيل الخروج",
                    tag = "mode_you_signout",
                    icon = Icons.Outlined.ExitToApp,
                    onClick = { askingToSignOut = true },
                    danger = true,
                )
            }
        }

        Spacer(Modifier.height(Space.xxl))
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

/** A small caps section label, the way the reference groups settings. */
@Composable
private fun ModeYouSection(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = Space.l)) {
        Text(
            text = title,
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = Space.screen, end = Space.screen, bottom = Space.xs),
        )
        content()
    }
}

/**
 * One row: icon, label, chevron. The icon is the action's colour when the row does something that
 * changes the account (signing out) and the secondary grey when it opens a screen.
 */
@Composable
private fun ModeYouRow(
    label: String,
    tag: String,
    icon: ImageVector,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    val tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Space.screen, vertical = Space.m)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = TextStyle(fontSize = 16.sp),
                color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = Space.m),
            )
        }
        Text(
            text = "‹",
            style = TextStyle(fontSize = 20.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The account card's two buttons: one filled for the main road, one outlined for the second. */
@Composable
private fun ModeYouButton(label: String, tag: String, filled: Boolean, onClick: () -> Unit) {
    val accent = chatColors().action
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Space.s)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (filled) accent else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
            color = if (filled) Color.White else MaterialTheme.colorScheme.onSurface,
        )
    }
}
