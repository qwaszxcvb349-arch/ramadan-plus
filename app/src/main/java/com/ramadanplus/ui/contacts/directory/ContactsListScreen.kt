package com.ramadanplus.ui.contacts.directory

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ramadanplus.ui.chat.ChatAvatar
import com.ramadanplus.ui.chat.media.MediaLanguage
import com.ramadanplus.ui.groups.GroupsDivider
import com.ramadanplus.ui.groups.GroupsPageBar
import com.ramadanplus.ui.groups.GroupsSearchField
import com.ramadanplus.ui.groups.GroupsSectionHeader
import com.ramadanplus.ui.groups.GroupsSkin
import com.ramadanplus.ui.groups.SkinButton
import com.ramadanplus.ui.groups.groupsColors
import com.ramadanplus.ui.nav.AppDeps

/**
 * §35 C1, C2 and C4 as a page of its own: the alphabetical list of the people this account can
 * message, with a search field over it.
 *
 * The list is `GET /friends`, which is the only people list the server has. That shapes three
 * things the reference draws differently:
 *
 * - there is no contact book and no phone number on any endpoint, so the search finds a name or a
 *   username and the field says so instead of promising a number;
 * - every row is on the app by construction, and the badge is read from the payload rather than
 *   assumed, so a row whose source did not say draws none;
 * - the "about" line is the account's own `bio`. Where there is none the row draws nothing: the
 *   reference's "Hey there! I am using WhatsApp" is WhatsApp's sentence, not this server's.
 *
 * Tapping a row opens the conversation with that person (the shell resolves the direct
 * conversation from a user id, which is idempotent on the server); a long press opens the row's
 * actions. The signature is the screen's whole contract: the four ways out, an optional call
 * starter, and the language. Navigation stays the shell's business, so this file asks for no route.
 *
 * [onStartCall] is null in this build, and the sheet then draws the two call rows as states with
 * the reason. A call rings a conversation and reaches the other phone through a socket no adapter
 * in this app owns yet (`docs/CALLS_ADAPTER_PLAN.md`), so a tap that started one could not make a
 * phone ring. Pass a starter when that path exists and the same rows become buttons.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactsListScreen(
    onBack: (() -> Unit)? = null,
    onOpenChat: (userId: String) -> Unit = {},
    onOpenProfile: (userId: String) -> Unit = {},
    onOpenFriends: () -> Unit = {},
    onStartCall: ((userId: String, video: Boolean) -> Unit)? = null,
    language: MediaLanguage = MediaLanguage.Arabic,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data = remember(context) { AppDeps.data(context) }
    val model = remember(scope) { ContactsListModel(data.friends, scope) }
    LaunchedEffect(model) { model.load() }

    val colors = groupsColors()
    var sheetPerson by remember { mutableStateOf<DirectoryPerson?>(null) }
    val sections = remember(model.people, model.query, language) {
        DirectoryPeople.sections(model.visible, language)
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.canvas)) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = GroupsSkin.screenEdge)) {
            GroupsPageBar(
                title = DirectoryCopy.title(language),
                // Only when this screen was pushed from somewhere. As the جهات الاتصال tab it is a
                // root, and its back control used to leave the whole messaging mode.
                backIcon = if (onBack != null) Icons.AutoMirrored.Outlined.ArrowBack else null,
                backTag = "contacts_list_back",
                onBack = onBack,
            )
            GroupsSearchField(
                value = model.query,
                onValueChange = model::updateQuery,
                placeholder = DirectoryCopy.searchPlaceholder(language),
                tag = "contacts_list_search",
            )
            Spacer(modifier = Modifier.height(8.dp))
            // The phone book first, because in WhatsApp this tab is the address book. It asks for
            // the permission itself, on this screen only, and says no harm done if he declines.
            PhoneBookSection(onOpenConversation = onOpenChat)

            // The screen's own root carries the tag in every state, not only when there are rows:
            // a screen that reports its failure still draws its root, and a test that had to know
            // which state the device was in to find the screen was testing the fixture, not the app.
            Box(modifier = Modifier.weight(1f).testTag("contacts_list")) {
                when {
                    model.loading && model.people.isEmpty() -> DirectoryNotice(
                        title = DirectoryCopy.loading(language),
                        body = null,
                        tag = "contacts_list_loading",
                    )

                    model.error != null && model.people.isEmpty() -> model.error?.let { error ->
                        DirectoryNotice(
                            title = DirectoryCopy.errorTitle(language),
                            body = DirectoryCopy.errorLine(error, language),
                            tag = "contacts_list_error",
                            actionLabel = DirectoryCopy.retry(language),
                            onAction = { model.load() },
                            actionTag = "contacts_list_retry",
                        )
                    }

                    model.people.isEmpty() -> DirectoryNotice(
                        title = DirectoryCopy.emptyTitle(language),
                        body = DirectoryCopy.emptyBody(language),
                        tag = "contacts_list_empty",
                        actionLabel = DirectoryCopy.emptyAction(language),
                        onAction = onOpenFriends,
                        actionTag = "contacts_list_open_friends",
                    )

                    sections.isEmpty() -> DirectoryNotice(
                        title = DirectoryCopy.noMatchTitle(language),
                        body = DirectoryCopy.noMatchBody(language),
                        tag = "contacts_list_no_match",
                    )

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = com.ramadanplus.ui.chat.ChatSurface.listBottomClearance),
                    ) {
                        sections.forEach { section ->
                            // A plain item, not a sticky header: `stickyHeader` for a LazyColumn
                            // lives in a different package depending on the Compose version, and the
                            // one this file imported does not exist in the version the app builds
                            // against. The letter row is a heading; it does not have to follow the
                            // scroll to do its job.
                            item(key = "letter_" + section.letter) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(colors.canvas)
                                        .padding(top = 10.dp, bottom = 4.dp),
                                ) {
                                    GroupsSectionHeader(
                                        text = section.letter,
                                        modifier = Modifier.testTag("contacts_section_" + section.letter),
                                    )
                                }
                            }
                            items(items = section.people, key = { it.id }) { person ->
                                DirectoryRow(
                                    person = person,
                                    language = language,
                                    onClick = { onOpenChat(person.id) },
                                    onLongClick = { sheetPerson = person },
                                )
                                GroupsDivider()
                            }
                        }
                        if (model.hasMore) {
                            item(key = "load_more") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SkinButton(
                                        text = if (model.loadingMore) {
                                            DirectoryCopy.loadingMore(language)
                                        } else {
                                            DirectoryCopy.loadMore(language)
                                        },
                                        onClick = { model.loadMore() },
                                        tag = "contacts_list_more",
                                        filled = false,
                                        enabled = !model.loadingMore,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val person = sheetPerson
        if (person != null) {
            ContactActionsSheet(
                person = person,
                language = language,
                onClose = { sheetPerson = null },
                onMessage = {
                    sheetPerson = null
                    onOpenChat(person.id)
                },
                onViewInfo = {
                    sheetPerson = null
                    onOpenProfile(person.id)
                },
                calls = onStartCall?.let { start ->
                    CallAvailability.Wired { video ->
                        sheetPerson = null
                        start(person.id, video)
                    }
                } ?: CallAvailability.NotWired,
            )
        }
    }
}

/**
 * One person: the picture, the name, the account's own about line, and the badge the server's
 * payload earned. Nothing is drawn where the server sent nothing.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DirectoryRow(
    person: DirectoryPerson,
    language: MediaLanguage,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = groupsColors()
    val name = DirectoryPeople.label(person, DirectoryCopy.unknownName(language))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = GroupsSkin.memberRowPad)
            .testTag("contact_row_" + person.id),
    ) {
        ChatAvatar(
            title = name,
            conversationId = person.id,
            avatarUrl = person.avatarUrl,
            size = GroupsSkin.rowAvatar,
        )
        Column(modifier = Modifier.weight(1f).padding(start = GroupsSkin.rowGap, end = 8.dp)) {
            Text(
                text = name,
                style = TextStyle(fontSize = GroupsSkin.nameSize, fontWeight = FontWeight.SemiBold),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            person.about?.let { about ->
                Text(
                    text = about,
                    style = TextStyle(fontSize = GroupsSkin.rowMetaSize, fontWeight = GroupsSkin.groupMetaWeight),
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp).testTag("contact_about_" + person.id),
                )
            }
        }
        if (person.onApp == true) {
            OnAppBadge(language = language, tag = "contact_on_app_" + person.id)
        }
    }
}

/** The pill that says this person is on the app, in the skin's own surfaces and type. */
@Composable
private fun OnAppBadge(language: MediaLanguage, tag: String) {
    val colors = groupsColors()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .background(colors.surfaceHigh, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .testTag(tag),
    ) {
        Text(
            text = DirectoryCopy.onApp(language),
            style = TextStyle(fontSize = GroupsSkin.microSize),
            color = colors.accentInk,
            maxLines = 1,
        )
    }
}

/**
 * A loading line, an empty state or a failure, in one shape.
 *
 * [body] is null for the loading line, which is a sentence and nothing else. An empty state and a
 * failure are never the same shape: only the failure and the empty list that has somewhere to go
 * carry a button.
 */
@Composable
private fun DirectoryNotice(
    title: String,
    body: String?,
    tag: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTag: String = tag + "_action",
) {
    val colors = groupsColors()
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp).testTag(tag),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = TextStyle(fontSize = GroupsSkin.rowLabelSize, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
        )
        if (body != null) {
            Text(
                text = body,
                style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
                color = colors.secondaryText,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                SkinButton(
                    text = actionLabel,
                    onClick = onAction,
                    tag = actionTag,
                    filled = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
