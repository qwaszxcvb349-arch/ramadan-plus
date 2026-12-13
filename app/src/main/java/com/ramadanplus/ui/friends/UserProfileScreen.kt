package com.ramadanplus.ui.friends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space

/**
 * One person's public profile: name, handle, bio, level, badges, and the two things you can do from
 * here - ask to be a friend, and send a gift.
 *
 * The profile is `GET /users/{id}` and nothing else, which the contract makes the public view: never
 * an email, a phone number or a setting. The screen therefore shows only what that endpoint returns,
 * and says when it could not be read rather than drawing an empty profile.
 *
 * [onOpenChat] takes the person's user id, not a conversation id: this screen never learns a
 * conversation id - the friends endpoints return one only when a request is accepted - and resolving
 * or creating the direct thread belongs to the chat stream, whose ChatWithUserScreen takes a user id
 * and does exactly that. So the button says "المحادثة" and hands over the id it already has.
 */
@Composable
fun UserProfileScreen(
    userId: String,
    onOpenChat: (userId: String) -> Unit,
    onGift: (userId: String) -> Unit,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val model: UserProfileViewModel = viewModel(factory = UserProfileViewModel.Factory(context, userId))
    val state by model.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("user_profile_screen"),
        contentPadding = PaddingValues(
            start = Space.screen,
            end = Space.screen,
            top = Space.stack,
            bottom = Space.section,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        // The same way out the group screen got: a screen reached from a list must not depend on
        // the system back button, which a hidden gesture bar takes away.
        item {
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag("user_profile_back"),
            ) { Text("رجوع") }
        }

        val person = state.user
        if (person != null) {
            item { ScreenHeading(title = person.displayName, subtitle = friendHandleAr(person)) }
            item {
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("user_profile_card")) {
                    Text(
                        text = friendDetailAr(person),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("user_profile_detail"),
                    )
                    person.bio?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Space.xs),
                        )
                    }
                    person.friendsSince?.let {
                        Text(
                            text = "أصدقاء منذ $it",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Space.xs),
                        )
                    }
                    Row(
                        modifier = Modifier.padding(top = Space.sm),
                        horizontalArrangement = Arrangement.spacedBy(Space.s),
                    ) {
                        if (!person.isFriend) {
                            Button(
                                onClick = { model.addFriend() },
                                enabled = !state.busy,
                                modifier = Modifier.testTag("user_profile_add"),
                            ) { Text("أضف صديقًا") }
                        }
                        OutlinedButton(
                            onClick = { onGift(person.id) },
                            modifier = Modifier.testTag("user_profile_gift"),
                        ) { Text("أهدِ هدية") }
                        if (person.isFriend) {
                            OutlinedButton(
                                onClick = { onOpenChat(person.id) },
                                modifier = Modifier.testTag("user_profile_chat"),
                            ) { Text("المحادثة") }
                        }
                    }
                }
            }
        }

        state.messageAr?.let { message ->
            item {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("user_profile_message"),
                )
            }
        }

        if (person == null && state.loading) {
            item {
                Text(
                    text = "جارٍ تحميل الملف…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (person == null && !state.loading && state.messageAr == null) {
            item {
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("user_profile_missing")) {
                    SectionHeading(text = "لا يوجد ملف")
                    Text(
                        text = "لم يصل ملف هذا المستخدم. قد يكون الحساب محذوفًا.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.xs),
                    )
                }
            }
        }
    }
}
