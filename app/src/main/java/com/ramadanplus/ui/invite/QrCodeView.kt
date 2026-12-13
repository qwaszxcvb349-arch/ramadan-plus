package com.ramadanplus.ui.invite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * The QR symbol for [text], drawn module by module.
 *
 * It draws nothing when the text does not fit a version 10 symbol - [QrCode.versionFor] is the
 * question a screen asks first, so a card is never left with an empty square in it. The quiet zone
 * is part of the drawing rather than padding around it: four light modules on every side is what a
 * camera needs to find the symbol at all, and a caller that padded instead would be guessing.
 */
@Composable
fun QrCodeView(
    text: String,
    tag: String,
    description: String,
    modifier: Modifier = Modifier,
    dark: Color = InviteSkin.qrDark,
    light: Color = InviteSkin.qrLight,
) {
    val code = remember(text) { QrCode.encode(text) } ?: return
    Box(
        modifier = modifier
            .background(light)
            .semantics { contentDescription = description }
            .testTag(tag),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // The symbol plus its quiet zone, in modules, so the grid stays square whatever the
            // caller's size is.
            val modules = code.size + QUIET_ZONE * 2
            val module = size.minDimension / modules
            val left = (size.width - module * modules) / 2f
            val top = (size.height - module * modules) / 2f
            for (row in 0 until code.size) {
                for (column in 0 until code.size) {
                    if (!code.isDark(row, column)) continue
                    drawRect(
                        color = dark,
                        topLeft = Offset(
                            x = left + (column + QUIET_ZONE) * module,
                            y = top + (row + QUIET_ZONE) * module,
                        ),
                        // A hair over one module, so two neighbours never show a seam between them.
                        size = Size(module + 0.5f, module + 0.5f),
                    )
                }
            }
        }
    }
}

/** ISO/IEC 18004: four light modules on every side. */
private const val QUIET_ZONE = 4
