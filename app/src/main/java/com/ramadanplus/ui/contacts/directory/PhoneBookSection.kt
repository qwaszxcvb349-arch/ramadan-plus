package com.ramadanplus.ui.contacts.directory

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.contacts.PhoneBook
import com.ramadanplus.data.contacts.PhoneBookPerson
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.launch

/**
 * The phone's own address book, at the top of جهات الاتصال.
 *
 * In WhatsApp that tab is the address book, and his reference is iPhone WhatsApp, so the tab reads
 * the phone book (main, 14 December). Three rules:
 *
 * - the permission is asked for here and nowhere else, after a line that says what it is for. Never
 *   at launch, never at sign-in.
 * - saying no is a real answer. The card closes, the tab keeps the people the service knows, and
 *   nothing else in the app changes.
 * - tapping a person opens a conversation by their number through the service's lookup, which is the
 *   same route the green + uses. Nothing claims a person is on RAMADAN+ before they answer: a number
 *   the service does not know says so.
 */
@Composable
fun PhoneBookSection(
    onOpenConversation: (userId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val book = remember(context) { PhoneBook(context) }
    var granted by remember { mutableStateOf(book.canRead()) }
    var declined by remember { mutableStateOf(false) }
    var people by remember { mutableStateOf<List<PhoneBookPerson>>(emptyList()) }
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // Which of these numbers the service knows, from one batch call for the whole address book.
    var matched by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        granted = allowed
        declined = !allowed
    }

    LaunchedEffect(granted) {
        if (!granted) return@LaunchedEffect
        val read = book.read()
        people = read
        val numbers = read.flatMap { it.numbers }.distinct()
        if (numbers.isEmpty()) return@LaunchedEffect
        // One call, not one per person: the route takes up to 300 numbers and six calls a minute,
        // and a loop would either hammer the limit or show a partial answer as the whole truth.
        val answer = AppDeps.phoneAuth(context).matchContacts(numbers)
        if (answer is DataResult.Success) {
            matched = answer.value.matches.associate { it.phone to it.userId }
        }
    }

    if (!granted) {
        if (declined) return
        // A card with an edge, and one filled action: the ask is the screen's main job while it is
        // up, and two plain text links read as part of the empty state behind them (main, 14 Dec).
        Card(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .testTag("phone_book_ask"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "جهات اتصالك على الموبايل تظهر هنا. عشان نقراها محتاجين إذن منك، " +
                        "والأرقام مش بتخرج من التليفون.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { ask.launch(Manifest.permission.READ_CONTACTS) },
                    modifier = Modifier.fillMaxWidth().testTag("phone_book_allow"),
                ) { Text("اسمح بالوصول") }
                TextButton(
                    onClick = { declined = true },
                    modifier = Modifier.fillMaxWidth().testTag("phone_book_not_now"),
                ) { Text("مش دلوقتي") }
            }
        }
        return
    }

    if (people.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(
            text = "من دفتر التليفون",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp).testTag("phone_book_header"),
        )
        problem?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("phone_book_problem"),
            )
        }
        LazyColumn(modifier = Modifier.heightIn(max = 260.dp).testTag("phone_book_list")) {
            items(people.take(60), key = { it.numbers.first() }) { person ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !busy) {
                            val number = person.numbers.firstOrNull() ?: return@clickable
                            // Known from the batch call: open the conversation straight away, with
                            // no second request and no guessing.
                            matched[number]?.let { userId ->
                                onOpenConversation(userId)
                                return@clickable
                            }
                            busy = true
                            problem = null
                            scope.launch {
                                val chat = AppDeps.data(context).chat
                                when (val answer = chat.lookupByPhone(number)) {
                                    is DataResult.Success -> {
                                        busy = false
                                        onOpenConversation(answer.value.userId)
                                    }
                                    is DataResult.Failure -> {
                                        busy = false
                                        problem = when (answer.error) {
                                            is DataError.NotFound ->
                                                "مفيش حساب على رمضان بلس بالرقم ده لحد دلوقتي."
                                            is DataError.Unauthorized, is DataError.TokenExpired ->
                                                "لسه مفيش حساب على الموبايل ده."
                                            else -> "مقدرتش أدور على الرقم ده دلوقتي."
                                        }
                                    }
                                }
                            }
                        }
                        .padding(vertical = 10.dp)
                        .testTag("phone_book_row"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = person.name.ifBlank { person.numbers.first() },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (person.numbers.any { matched.containsKey(it) }) {
                            Text(
                                text = "على رمضان بلس",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}
