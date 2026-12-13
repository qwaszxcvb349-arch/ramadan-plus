package com.ramadanplus.ui.contacts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ramadanplus.ui.chat.media.MediaLanguage
import com.ramadanplus.ui.groups.GlassCircleButton
import com.ramadanplus.ui.groups.GroupsCard
import com.ramadanplus.ui.groups.GroupsDivider
import com.ramadanplus.ui.groups.GroupsNoticeLine
import com.ramadanplus.ui.groups.GroupsSectionHeader
import com.ramadanplus.ui.groups.GroupsSkin
import com.ramadanplus.ui.groups.OutlinedGroupField
import com.ramadanplus.ui.groups.SkinButton
import com.ramadanplus.ui.groups.SkinTextAction
import com.ramadanplus.ui.groups.groupsColors

/**
 * §36 N1 to N4: a new contact (frames 232/233).
 *
 * N1 - close, the title, and "حفظ" at the far end. N2 - the first and last name. N3 - the number
 * section: the country, the number, and an "add field" row. N4 - "add via QR".
 *
 * **Why "حفظ" is drawn and never lights up.** The reference draws Save disabled until the form is
 * usable, and in this build the form is never usable: the service has no contact book, never shares
 * phone numbers, and has no endpoint that adds a person by number (`docs/API_SPECIFICATION.md`:
 * "No phone-number sharing, no contact-book upload"). So the screen draws the reference's own empty
 * state - a blank form with Save disabled - and the line under the bar says why in place, with the
 * route that does work: adding a friend by username or friend code. Nothing here pretends to save a
 * contact, and no field can lead to a save that will not happen.
 *
 * The country picker and the QR row are drawn as states for the same reason: there is no country
 * list in this build and no scanner behind the QR row. Both say so in place rather than opening
 * nothing.
 */
@Composable
fun NewContactScreen(
    onClose: () -> Unit,
    onOpenFriends: () -> Unit,
    language: MediaLanguage = MediaLanguage.Arabic,
) {
    val colors = groupsColors()
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = GroupsSkin.screenEdge)
            .testTag("screen_new_contact"),
    ) {
        // N1: the bar, with the Save the reference draws and this build cannot honour.
        Row(
            modifier = Modifier.fillMaxWidth().height(GroupsSkin.barHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassCircleButton(
                diameter = GroupsSkin.glassCircle,
                tag = "new_contact_close",
                onClick = onClose,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = ContactsCopy.close(language),
                    tint = colors.primaryText,
                    modifier = Modifier.size(GroupsSkin.barGlyph),
                )
            }
            Text(
                text = ContactsCopy.newContactTitle(language),
                style = TextStyle(fontSize = GroupsSkin.barTitleSize, fontWeight = FontWeight.SemiBold),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = GroupsSkin.barInset),
            )
            SkinTextAction(
                text = ContactsCopy.save(language),
                enabled = false,
                tag = "new_contact_save",
                onClick = {},
            )
        }

        // The reason, in place, under the bar it explains.
        GroupsNoticeLine(
            text = ContactsCopy.saveUnavailable(language),
            isError = false,
            tag = "new_contact_save_note",
        )

        // N2: the two names, in one card with a hairline between them.
        GroupsCard(modifier = Modifier.padding(top = 16.dp)) {
            OutlinedGroupField(
                value = firstName,
                onValueChange = { firstName = it },
                placeholder = ContactsCopy.firstName(language),
                tag = "new_contact_first_name",
                modifier = Modifier.padding(vertical = 4.dp),
            )
            GroupsDivider()
            OutlinedGroupField(
                value = lastName,
                onValueChange = { lastName = it },
                placeholder = ContactsCopy.lastName(language),
                tag = "new_contact_last_name",
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }

        // N3: the number section.
        GroupsSectionHeader(
            text = ContactsCopy.numberSection(language),
            modifier = Modifier.padding(top = 20.dp, bottom = 8.dp).testTag("new_contact_number_heading"),
        )
        GroupsCard {
            // The country picker has no list behind it in this build.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("new_contact_country"),
            ) {
                Text(
                    text = ContactsCopy.country(language),
                    style = TextStyle(fontSize = GroupsSkin.rowLabelSize),
                    color = colors.primaryText,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = ContactsCopy.notInBuild(language),
                    style = TextStyle(fontSize = GroupsSkin.microSize),
                    color = colors.tertiaryText,
                    maxLines = 1,
                )
            }
            GroupsDivider()
            OutlinedGroupField(
                value = phone,
                // §34b: a phone number is Latin digits in both languages, so Arabic-Indic digits
                // typed into the field are mapped to their Latin ones as they arrive.
                onValueChange = { typed -> phone = ContactsFormat.normalizePhone(typed) },
                placeholder = ContactsCopy.phonePlaceholder(language),
                tag = "new_contact_phone",
                modifier = Modifier.padding(vertical = 4.dp),
            )
            GroupsDivider()
            // "Add field" is drawn as a state: there is no second field type to add in this build.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("new_contact_add_field"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = colors.tertiaryText,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = ContactsCopy.addField(language),
                    style = TextStyle(fontSize = GroupsSkin.rowLabelSize),
                    color = colors.tertiaryText,
                    maxLines = 1,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                )
                Text(
                    text = ContactsCopy.notInBuild(language),
                    style = TextStyle(fontSize = GroupsSkin.microSize),
                    color = colors.tertiaryText,
                    maxLines = 1,
                )
            }
        }

        // N4: "add via QR". The scanner is another package's screen and this build has no route to
        // it yet, so the row is a state rather than a door that opens nothing.
        GroupsCard(modifier = Modifier.padding(top = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("new_contact_qr"),
            ) {
                QrGlyph(tint = colors.tertiaryText)
                Text(
                    text = ContactsCopy.addViaQr(language),
                    style = TextStyle(fontSize = GroupsSkin.rowLabelSize),
                    color = colors.primaryText,
                    maxLines = 1,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                )
                Text(
                    text = ContactsCopy.notInBuild(language),
                    style = TextStyle(fontSize = GroupsSkin.microSize),
                    color = colors.tertiaryText,
                    maxLines = 1,
                )
            }
        }

        // The route that does work today: the friends screen adds a person by username or code.
        SkinButton(
            text = ContactsCopy.openFriends(language),
            onClick = onOpenFriends,
            tag = "new_contact_open_friends",
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 24.dp),
            filled = false,
        )
    }
}

/** N4's mark: three finder squares and a few modules, drawn rather than imported. */
@Composable
private fun QrGlyph(tint: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val stroke = Stroke(width = 1.6.dp.toPx())
        val square = size.width * 0.34f
        val corners = listOf(
            Offset(0f, 0f),
            Offset(size.width - square, 0f),
            Offset(0f, size.height - square),
        )
        for (corner in corners) {
            drawRect(color = tint, topLeft = corner, size = Size(square, square), style = stroke)
        }
        val module = size.width * 0.10f
        val marks = listOf(
            Offset(size.width * 0.58f, size.height * 0.58f),
            Offset(size.width * 0.76f, size.height * 0.58f),
            Offset(size.width * 0.58f, size.height * 0.76f),
            Offset(size.width * 0.84f, size.height * 0.84f),
        )
        for (mark in marks) {
            drawRect(color = tint, topLeft = mark, size = Size(module, module))
        }
    }
}
