package com.ramadanplus.ui.chat.attachments

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The twelve cells of the attachment sheet, in the order skin §32 A2 lists them.
 *
 * §32 marks the grouping and the order as a **Gap** - the inventory records that the sheet's real
 * visual grouping, icon order and whether Event/AI images appear were never captured - so the grid
 * below is the frame's proposal, and this file is where it can be reordered in one place.
 *
 * [available] is not a design choice, it is what the build can actually send. Each cell that is
 * false names the missing piece of the app rather than a missing screen: the server accepts three
 * media types (`image`, `voice`, `sticker` in `ChatApi.MEDIA_TYPES`), this build has no camera
 * capture path, and the API contract says outright that there is no phone-number sharing, no
 * contact-book upload and no location on the server (`docs/API_SPECIFICATION.md`). A cell that
 * could only fail is drawn dimmed and is not tappable, exactly as `UnavailableTag` marks a row that
 * opens nothing.
 */
enum class AttachmentCell(val tag: String, val available: Boolean) {

    /** No document type on the wire: `sendMedia` accepts image, voice and sticker only. */
    Document("chat_attach_document", available = false),

    /**
     * No camera capture in this build. The app takes pictures through the system picker, which is
     * the Gallery cell; a camera circle that opened the gallery would be a control that lies about
     * what it does.
     */
    Camera("chat_attach_camera", available = false),

    /** The picture picker the composer's "+" already opens. */
    Gallery("chat_attach_gallery", available = true),

    /**
     * An audio *file* is not a message type here. Voice notes are recorded from the composer's mic
     * and sent as `voice`, so this cell would be a second, dead door to a thing that has one.
     */
    Audio("chat_attach_audio", available = false),

    /** The server carries no location messages. */
    Location("chat_attach_location", available = false),

    /** No contact-card message type, and no contact book on the server. */
    Contact("chat_attach_contact", available = false),

    /** No polls endpoint. */
    Poll("chat_attach_poll", available = false),

    /** No events endpoint. */
    Event("chat_attach_event", available = false),

    /**
     * §13 draws view-once messages and this build can render them, but sending one needs an
     * `image_once` type the send path does not carry yet (`ChatApi` has no such constant). Drawing
     * the cell as live would promise a sealed send that arrives as an ordinary photo.
     */
    ViewOnce("chat_attach_view_once", available = false),

    /** The disappearing timer is a group setting on the server, not a per-chat one, and not here. */
    Temporary("chat_attach_temporary", available = false),

    /** §13 M14: the app's own sticker sheet, which already exists and already sends. */
    Stickers("chat_attach_stickers", available = true),

    /** No GIF search, and no GIF message type. */
    Gif("chat_attach_gif", available = false),
}

/**
 * §32 A1 and A3's numbers, each next to the row it came from.
 *
 * A value the doc states is the doc's. A value it does not state is marked CHOSEN and taken from
 * the app's 4-unit grid (§8), so a reviewer can replace it without hunting for where it came from.
 */
object AttachmentSheetSpec {

    /** A3: every cell is a 56 square. */
    val cell: Dp = 56.dp

    /** CHOSEN (grid 16): the square's radius. The doc gives the size, not the corner. */
    val cellRadius: Dp = 16.dp

    /** A3: the label under the cell is 11. */
    val labelSize: TextUnit = 11.sp

    /** A2: a 4 by 3 grid, so twelve cells fill four columns over three rows. */
    const val columns: Int = 4

    /** CHOSEN (grid 16 and 20): the gaps between rows, and the one under the handle. */
    val rowGap: Dp = 16.dp
    val handleGap: Dp = 20.dp

    /** CHOSEN: the grab handle - a 36 by 4 pill, which is the shape the app's sheets use. */
    val handleWidth: Dp = 36.dp
    val handleHeight: Dp = 4.dp

    /** CHOSEN (grid 20): the top corners of the sheet, matching the add-member sheet of §36 A1. */
    val sheetRadius: Dp = 20.dp

    /** CHOSEN (grid 8): the gap between a cell and its label. */
    val labelGap: Dp = 8.dp

    /** A3: the glyph inside the cell, at the 24 the doc uses for a tab icon. */
    val glyph: Dp = 24.dp
}
