package com.ramadanplus.ui.quran

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.api.QuranApi
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.PublicUser
import kotlinx.coroutines.launch

/**
 * Sharing one verse, or the place he is reading, with a friend or a group.
 *
 * Two routes, and the screen offers both because they answer different needs: the server route
 * writes a `quran_position` message into the conversation, which the friend sees in RAMADAN CHAT;
 * the system share sheet hands the same words to any app on the phone and needs no account.
 *
 * A refusal is drawn as its own line with the reason - a share to someone who is no longer a
 * friend comes back `forbidden` - rather than a spinner that never resolves.
 */
@Composable
fun QuranShareScreen(
    surah: Int,
    ayah: Int,
    surahName: String,
    ayahText: String,
    page: Int?,
    quran: QuranApi,
    friends: FriendsApi,
    groups: GroupsApi,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var friendList by remember { mutableStateOf<List<PublicUser>>(emptyList()) }
    var groupList by remember { mutableStateOf<List<Group>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        (friends.friends() as? DataResult.Success)?.let { friendList = it.value.items }
        (groups.mine() as? DataResult.Success)?.let { groupList = it.value.items }
    }

    fun send(toUserId: String? = null, groupId: String? = null, done: String) {
        if (sending) return
        sending = true
        status = null
        scope.launch {
            val result = quran.sharePosition(surah, ayah, toUserId = toUserId, groupId = groupId)
            status = when (result) {
                is DataResult.Success -> done
                is DataResult.Failure -> QuranShareText.errorLabel(result.error)
            }
            sending = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())
            .testTag("screen_quran_share"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("share_back")) { Text("رجوع") }
            Text(
                text = QuranShareText.TITLE,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Text(
            text = "$surahName · آية ${ArabicText.digits(ayah)}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        Text(
            text = ayahText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = 8.dp).testTag("share_ayah_text"),
        )
        Button(
            onClick = { sharePlainText(context, QuranShareText.message(surahName, ayah, ayahText, page)) },
            modifier = Modifier.fillMaxWidth().testTag("share_plain"),
        ) {
            Text(QuranShareText.SHARE_ANYWHERE)
        }
        status?.let { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 8.dp).testTag("share_status"),
            )
        }
        SectionHeading(text = "الأصدقاء", modifier = Modifier.padding(top = 12.dp))
        if (friendList.isEmpty()) {
            Text(
                text = QuranShareText.NO_FRIENDS,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        friendList.forEach { friend ->
            val name = friend.displayName.ifBlank { friend.username?.let { "@$it" } ?: "صديق" }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { send(toUserId = friend.id, done = QuranShareText.sentToFriend(name)) }
                    .padding(vertical = 12.dp)
                    .testTag("share_friend_${friend.id}"),
            ) {
                Text(text = name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
        SectionHeading(text = "المجموعات", modifier = Modifier.padding(top = 12.dp))
        if (groupList.isEmpty()) {
            Text(
                text = QuranShareText.NO_GROUPS,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        groupList.forEach { group ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { send(groupId = group.id, done = QuranShareText.sentToGroup(group.name)) }
                    .padding(vertical = 12.dp)
                    .testTag("share_group_${group.id}"),
            ) {
                Text(text = group.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
    }
}
