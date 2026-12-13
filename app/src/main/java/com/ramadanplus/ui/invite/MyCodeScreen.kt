package com.ramadanplus.ui.invite

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.communities.CommunitiesBar
import com.ramadanplus.ui.communities.CommunitiesCopy
import com.ramadanplus.ui.communities.CommunitiesNotice
import com.ramadanplus.ui.communities.CommunitiesScaffold
import com.ramadanplus.ui.communities.CommunitiesType
import com.ramadanplus.ui.communities.QuietAction
import com.ramadanplus.ui.communities.communitiesColors
import com.ramadanplus.ui.media.AvatarCircle
import com.ramadanplus.ui.nav.AppDeps

/**
 * §37 Q3's «الرمز بتاعي»: the person's own code, drawn as a QR for another phone's camera and as
 * text for the phone that has no camera to point at it.
 *
 * The symbol carries the friend code itself, which is the identifier the app already has
 * (`GET /me/friend-code`), not a new one and not an invented link: a code short enough to fit a
 * small symbol is the point of the picture, and the app has no deep link for a friend code.
 */
@Composable
fun MyCodeScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val colors = communitiesColors()
    val copy = InviteCopy.current()
    val type = CommunitiesType(copy.arabic)
    val shared = CommunitiesCopy(copy.arabic)
    val scope = rememberCoroutineScope()
    val media = remember(context) { AppDeps.media(context) }
    val model = remember(context) { MyCodeModel(AppDeps.data(context).accounts, scope) }
    var copied by remember(model.friendCode) { mutableStateOf(false) }

    LaunchedEffect(model) { model.load() }

    CommunitiesScaffold(
        colors = colors,
        tag = "invite_my_code",
        bar = {
            CommunitiesBar(
                colors = colors,
                copy = shared,
                type = type,
                title = copy.myCodeTitle,
                onBack = onClose,
                backTag = "invite_my_code_close",
                leading = Icons.Outlined.Close,
            )
        },
    ) {
        val code = model.friendCode
        val payload = InviteFormat.friendCodePayload(code)

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = InviteSkin.screenEdge),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AvatarCircle(
                url = model.avatarUrl,
                media = media,
                size = InviteSkin.avatarHero,
                fallbackText = model.displayName,
                tag = "invite_my_code_avatar",
            )
            if (model.displayName.isNotBlank()) {
                Text(
                    text = model.displayName,
                    style = TextStyle(fontSize = type.title, fontWeight = FontWeight.SemiBold),
                    color = colors.primaryText,
                    modifier = Modifier.padding(top = Space.sm).testTag("invite_my_code_name"),
                )
            }
            model.username?.let { username ->
                Text(
                    text = "@$username",
                    style = TextStyle(fontSize = type.secondary),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = Space.xxs).testTag("invite_my_code_username"),
                )
            }

            when {
                model.loading -> Text(
                    text = copy.loading,
                    style = TextStyle(fontSize = type.secondary),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = Space.xl).testTag("invite_my_code_loading"),
                )

                model.failed != null -> CommunitiesNotice(
                    text = copy.errorLabel(model.failed!!),
                    isError = true,
                    colors = colors,
                    type = type,
                    tag = "invite_my_code_failed",
                    retryLabel = copy.retry,
                    onRetry = { model.load() },
                )

                payload == null -> Text(
                    text = copy.noFriendCode,
                    style = TextStyle(fontSize = type.secondary),
                    color = colors.secondaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Space.xl).testTag("invite_my_code_missing"),
                )

                else -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(top = Space.xl)
                            .size(InviteSkin.qrCard)
                            .background(InviteSkin.qrLight, RoundedCornerShape(InviteSkin.cornerCard))
                            .testTag("invite_my_code_qr_card"),
                    ) {
                        QrCodeView(
                            text = payload,
                            tag = "invite_my_code_qr",
                            description = code.orEmpty(),
                            modifier = Modifier.size(InviteSkin.qrSymbol),
                        )
                    }
                    if (QrCode.versionFor(payload) == null) {
                        Text(
                            text = copy.codeNotDrawable,
                            style = TextStyle(fontSize = type.micro),
                            color = colors.secondaryText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = Space.sm),
                        )
                    }
                    SelectionContainer {
                        Text(
                            text = InviteFormat.isolatedCode(code.orEmpty()),
                            style = TextStyle(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 4.sp,
                            ),
                            color = colors.primaryText,
                            modifier = Modifier.padding(top = Space.l).testTag("invite_my_code_text"),
                        )
                    }
                    Text(
                        text = copy.myCodePurpose,
                        style = TextStyle(fontSize = type.secondary),
                        color = colors.secondaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = Space.sm).testTag("invite_my_code_purpose"),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Space.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = Space.s),
                    ) {
                        QuietAction(
                            text = if (copied) copy.copied else copy.copyCode,
                            onClick = {
                                InviteClipboard.copy(
                                    context = context,
                                    label = copy.copyCode,
                                    text = InviteFormat.grouped(code.orEmpty()),
                                )
                                copied = true
                            },
                            colors = colors,
                            type = type,
                            tag = "invite_my_code_copy",
                        )
                        QuietAction(
                            text = copy.shareCode,
                            onClick = {
                                sharePlainText(
                                    context = context,
                                    chooserTitle = copy.shareFriendTitle,
                                    body = InviteFormat.shareFriendText(
                                        arabic = copy.arabic,
                                        displayName = model.displayName,
                                        friendCode = code.orEmpty(),
                                    ),
                                )
                            },
                            colors = colors,
                            type = type,
                            tag = "invite_my_code_share",
                        )
                    }
                    Spacer(Modifier.height(Space.xl))
                }
            }
        }
    }
}
