package com.ramadanplus.ui.invite

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.communities.CommunitiesBar
import com.ramadanplus.ui.communities.CommunitiesColors
import com.ramadanplus.ui.communities.CommunitiesCopy
import com.ramadanplus.ui.communities.CommunitiesScaffold
import com.ramadanplus.ui.communities.CommunitiesType
import com.ramadanplus.ui.communities.RowChevron
import com.ramadanplus.ui.communities.communitiesColors

/**
 * §37 Q1-Q3 (frames 238/239): the QR scanner.
 *
 * The frame is drawn as the reference draws it - a dark camera area, an open-cornered frame and a
 * scan line - and the camera itself is not: this build declares no `CAMERA` permission and carries
 * no decoder, so the sentence inside the frame says exactly that instead of showing a black square
 * that pretends to be a viewfinder. What does work is the code: the person's own code is a tap away,
 * and a code they already hold can be typed.
 */
@Composable
fun QrScanScreen(
    onClose: () -> Unit,
    onOpenMyCode: () -> Unit,
    onEnterCode: (() -> Unit)? = null,
    onScannedCode: ((String) -> Unit)? = null,
) {
    val colors = communitiesColors()
    val copy = InviteCopy.current()
    val type = CommunitiesType(copy.arabic)
    val shared = CommunitiesCopy(copy.arabic)

    CommunitiesScaffold(
        colors = colors,
        tag = "invite_scan",
        bar = {
            CommunitiesBar(
                colors = colors,
                copy = shared,
                type = type,
                title = copy.scanQr,
                onBack = onClose,
                backTag = "invite_scan_close",
                leading = Icons.Outlined.Close,
            )
        },
    ) {
        // §37 Q1: the camera is real now. A code read out of the frame goes to the same place a
        // typed one goes - onScannedCode if the caller gave one, otherwise the type-it row - so a
        // scan and a paste cannot end up in two different handlers.
        var scanNote by remember { mutableStateOf<String?>(null) }
        CameraPanel(
            colors = colors,
            type = type,
            copy = copy,
            onCode = { code ->
                val trimmed = code.trim()
                if (trimmed.isNotEmpty()) {
                    if (onScannedCode != null) onScannedCode(trimmed) else onEnterCode?.invoke()
                }
            },
            onUnavailable = { sentence -> scanNote = sentence },
            note = scanNote,
        )

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = InviteSkin.screenEdge),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            Text(
                text = copy.scanGuide,
                style = TextStyle(fontSize = type.secondary),
                color = colors.secondaryText,
                modifier = Modifier.padding(top = Space.m).testTag("invite_scan_guide"),
            )
            ScanAction(
                title = copy.gallery,
                subtitle = copy.galleryOff,
                icon = Icons.Outlined.PhotoLibrary,
                enabled = false,
                colors = colors,
                type = type,
                tag = "invite_scan_gallery",
                onClick = null,
            )
            ScanAction(
                title = copy.myCode,
                subtitle = null,
                icon = Icons.Outlined.Person,
                enabled = true,
                colors = colors,
                type = type,
                tag = "invite_scan_my_code",
                onClick = onOpenMyCode,
            )
            if (onEnterCode != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(InviteSkin.touch)
                        .clickable(onClick = onEnterCode)
                        .testTag("invite_scan_type_code"),
                ) {
                    Text(
                        text = copy.typeInstead,
                        style = TextStyle(fontSize = type.control, fontWeight = FontWeight.Medium),
                        color = colors.accent,
                    )
                }
            }
            Spacer(Modifier.height(Space.xl))
        }
    }
}

/**
 * §37 Q2: the dark area with the open-cornered frame and the scan line, and the sentence that says
 * the camera behind it is not wired in this build.
 */
@Composable
private fun CameraPanel(
    colors: CommunitiesColors,
    type: CommunitiesType,
    copy: InviteCopy,
    onCode: (String) -> Unit,
    onUnavailable: (String) -> Unit,
    note: String?,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(InviteSkin.scanPanel)
            .background(InviteSkin.cameraGround)
            .testTag("invite_scan_camera"),
        contentAlignment = Alignment.Center,
    ) {
        // The camera draws underneath, the frame and the scan line over it.
        QrCameraScanner(
            onCode = onCode,
            onUnavailable = onUnavailable,
            modifier = Modifier.fillMaxSize(),
        )
        Box(modifier = Modifier.size(InviteSkin.scanFrame)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val arm = InviteSkin.cornerArm.toPx()
                val stroke = InviteSkin.cornerStroke.toPx()
                val corner = colors.accent
                val right = size.width
                val bottom = size.height
                // Four open corners. A frame that closes on all four sides would read as a picture;
                // the reference leaves the corners open so the eye reads it as a viewfinder.
                openCorner(Offset(0f, 0f), Offset(arm, 0f), Offset(0f, arm), corner, stroke)
                openCorner(Offset(right, 0f), Offset(right - arm, 0f), Offset(right, arm), corner, stroke)
                openCorner(Offset(0f, bottom), Offset(arm, bottom), Offset(0f, bottom - arm), corner, stroke)
                openCorner(
                    Offset(right, bottom),
                    Offset(right - arm, bottom),
                    Offset(right, bottom - arm),
                    corner,
                    stroke,
                )
                // The scan line the reference draws across the middle of the frame.
                drawLine(
                    color = colors.accent.copy(alpha = 0.75f),
                    start = Offset(arm / 2f, bottom / 2f),
                    end = Offset(right - arm / 2f, bottom / 2f),
                    strokeWidth = InviteSkin.scanLine.toPx(),
                )
            }
            // The sentence stays only while it is true: a refused permission, or a phone with no
            // camera. With the camera running it is not drawn at all.
            if (note != null) {
                Text(
                    text = note,
                style = TextStyle(fontSize = type.secondary),
                color = Color(0xFFE9EDEF),
                textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = Space.xl)
                        .testTag("invite_scan_camera_note"),
                )
            }
        }
    }
}

/**
 * One of §37 Q3's two actions, as a row on the page.
 *
 * [enabled] is not decoration: the gallery entry needs a decoder this build does not carry, so it is
 * drawn inert with the reason underneath rather than as a button that opens a dead end.
 */
@Composable
private fun ScanAction(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    enabled: Boolean,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
    onClick: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(InviteSkin.cornerCard)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, shape)
            .then(
                if (enabled && onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .padding(horizontal = Space.l, vertical = Space.m)
            .testTag(tag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) colors.iconInk else colors.tertiaryText,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(Space.m))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(fontSize = type.rowName, fontWeight = FontWeight.Medium),
                color = if (enabled) colors.primaryText else colors.tertiaryText,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = TextStyle(fontSize = type.secondary),
                    color = colors.secondaryText,
                    modifier = Modifier.padding(top = Space.xxs),
                )
            }
        }
        if (enabled) RowChevron(colors = colors)
    }
}

/** One open corner of §37 Q2's frame: two arms from the same point, with a rounded end. */
private fun DrawScope.openCorner(
    at: Offset,
    alongX: Offset,
    alongY: Offset,
    color: Color,
    stroke: Float,
) {
    drawLine(color, at, alongX, strokeWidth = stroke, cap = StrokeCap.Round)
    drawLine(color, at, alongY, strokeWidth = stroke, cap = StrokeCap.Round)
}
