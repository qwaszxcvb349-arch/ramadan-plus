package com.ramadanplus.ui.friends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
 * The requests on their own page: who is asking to be a friend, and who I have asked.
 *
 * The friends screen shows the same incoming requests inline, because a request buried one screen
 * deep is a request nobody answers. This page exists for the route in the contract, and it reads the
 * same endpoints - it does not keep a second copy of anything.
 *
 * Accepting is what creates the direct conversation, so the accept path hands the new conversation id
 * to [onOpenChat]: the person answered a request and the next thing they want is the thread.
 */
@Composable
fun FriendRequestsScreen(
    onOpenChat: (conversationId: String) -> Unit,
    onOpenProfile: (userId: String) -> Unit,
) {
    val context = LocalContext.current
    val model: FriendsViewModel = viewModel(factory = FriendsViewModel.Factory(context))
    val state by model.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("friend_requests_screen"),
        contentPadding = PaddingValues(
            start = Space.screen,
            end = Space.screen,
            top = Space.stack,
            bottom = Space.section,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        item {
            ScreenHeading(
                title = "طلبات الصداقة",
                subtitle = "قبول الطلب ينشئ محادثة بينكما، ورفضه لا يخبر صاحبه بشيء.",
            )
        }

        state.messageAr?.let { message ->
            item {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.messageIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("friend_requests_message"),
                )
            }
        }

        if (state.view.incoming.isNotEmpty()) {
            item { SectionHeading(text = "بانتظار موافقتك") }
            items(state.view.incoming, key = { it.id }) { request ->
                RequestRow(
                    request = request,
                    busy = state.busy == request.id,
                    onAccept = { model.accept(request.id) { conversationId -> conversationId?.let(onOpenChat) } },
                    onDecline = { model.decline(request.id) },
                    onOpenProfile = onOpenProfile,
                )
            }
        }

        if (state.view.outgoing.isNotEmpty()) {
            item { SectionHeading(text = "طلبات أرسلتها", modifier = Modifier.padding(top = Space.section)) }
            items(state.view.outgoing, key = { it.id }) { request ->
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("friend_requests_outgoing_${request.id}")) {
                    Text(
                        text = requestNameAr(request),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "بانتظار الموافقة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (state.view.incoming.isEmpty() && state.view.outgoing.isEmpty() && !state.loading) {
            item {
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("friend_requests_empty")) {
                    Text(
                        text = "لا توجد طلبات.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "لا أحد يطلب صداقتك الآن، ولا طلب لك معلّق.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.xs),
                    )
                }
            }
        }
    }
}
