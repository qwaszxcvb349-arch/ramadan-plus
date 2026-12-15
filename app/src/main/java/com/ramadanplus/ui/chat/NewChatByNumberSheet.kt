package com.ramadanplus.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.LookupPerson
import kotlinx.coroutines.launch

/**
 * A conversation by number: the green + used to open جهات الاتصال, which lists only people the
 * service already matched. His order (14 December): the + is the way in by number, so this takes a
 * number, asks the service who it belongs to, and opens the conversation with that person.
 *
 * Nothing is invented here. A number the service does not know says so; it does not become a
 * placeholder person with an empty thread. The conversation itself is opened by the existing
 * conversation screen, which posts the direct-conversation route with the id this sheet resolves.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun NewChatByNumberSheet(
    lookup: suspend (String) -> DataResult<LookupPerson>,
    onOpenConversation: (String) -> Unit,
    onDismiss: () -> Unit,
    /**
     * The sheet's other two doors (spec §2.4). Null means the caller has nowhere to send them, and
     * then the row is not drawn: a creation row that opens nothing is the dead control this app does
     * not ship. A «حلقة قرآن» row is in the spec and is not here, because a circle is not an object
     * this build has.
     */
    onNewGroup: (() -> Unit)? = null,
    onOpenContacts: (() -> Unit)? = null,
) {
    var typed by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    // testTagsAsResourceId again, because this sheet is a dialog: it draws in a window of its own,
    // and the property the shell sets on its own root does not reach into another window. Without
    // it every tag in here is invisible to a uiautomator dump, which is how the 18:23 device run
    // tapped the green +, photographed this sheet open, and then reported "the number sheet did
    // not open" - the sheet was on screen and its field had no name the harness could read.
    Card(
        modifier = Modifier.fillMaxWidth().padding(20.dp)
            .semantics { testTagsAsResourceId = true }
            .testTag("new_chat_sheet"),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "محادثة جديدة", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            if (onNewGroup != null) {
                TextButton(
                    onClick = { onNewGroup() },
                    modifier = Modifier.fillMaxWidth().testTag("new_chat_group"),
                ) { Text("محادثة جماعية جديدة") }
            }
            if (onOpenContacts != null) {
                TextButton(
                    onClick = { onOpenContacts() },
                    modifier = Modifier.fillMaxWidth().testTag("new_chat_contacts"),
                ) { Text("جهات الاتصال") }
            }
            Text(text = "أو اكتب رقم الموبايل اللي عايز تكلمه.")
            OutlinedTextField(
                value = typed,
                onValueChange = {
                    typed = it
                    problem = null
                },
                singleLine = true,
                label = { Text("الرقم") },
                modifier = Modifier.fillMaxWidth().testTag("new_chat_number"),
            )
            problem?.let {
                Text(
                    text = it,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("new_chat_error"),
                )
            }
            Button(
                enabled = !busy && typed.count { it.isDigit() } >= 8,
                onClick = {
                    busy = true
                    problem = null
                    scope.launch {
                        when (val answer = lookup(e164Of(typed))) {
                            is DataResult.Success -> {
                                busy = false
                                onOpenConversation(answer.value.userId)
                            }
                            is DataResult.Failure -> {
                                busy = false
                                problem = when (answer.error) {
                                    is DataError.NotFound -> "مفيش حساب بالرقم ده."
                                    is DataError.Unauthorized, is DataError.TokenExpired ->
                                        "لسه مفيش حساب على الموبايل ده. اعمل حساب برقمك الأول."
                                    else -> "مقدرتش أوصل للرقم ده دلوقتي. جرّب تاني."
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("new_chat_go"),
            ) { Text(if (busy) "بيدور..." else "افتح المحادثة") }
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("new_chat_cancel")) {
                Text("إلغاء")
            }
        }
    }
}

/**
 * What the field's digits mean as an E.164 number.
 *
 * Egypt is the app's default and the number people type here is a local one: 01012345678 becomes
 * +201012345678. A number typed with its country code is taken as it is. This is a guard for the
 * request body, not a validator that pretends to know every country's plan.
 */
internal fun e164Of(typed: String): String {
    val digits = typed.filter { it.isDigit() }
    val hadPlus = typed.trimStart().startsWith("+")
    return when {
        hadPlus -> "+$digits"
        digits.startsWith("00") -> "+" + digits.drop(2)
        digits.startsWith("20") && digits.length >= 11 -> "+$digits"
        digits.startsWith("0") && digits.length == 11 -> "+20" + digits.drop(1)
        else -> "+$digits"
    }
}
