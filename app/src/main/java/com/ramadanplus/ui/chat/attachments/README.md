# ui/chat/attachments — §32 A1–A3, the attachment sheet

`docs/WHATSAPP_IOS_SKIN.md` §32 draws the sheet on frames 222/223:

- **A1** a sheet from below, rounded top corners, a grab handle above it, a dark scrim over the
  conversation.
- **A2** a 4 by 3 grid: document, camera, gallery / audio, location, contact / poll, event, view once
  / temporary, stickers, GIF. §32 marks the grouping and the order as a **Gap** (the inventory never
  captured the real sheet), so the grid here is the frame's proposal and can be reordered in
  `AttachmentCell`.
- **A3** every cell a 56 square with its glyph inside and its label under it at 11.

## What is live, and what is drawn as a state

Only two of the twelve cells have something behind them in this build:

| cell | tag | what it does |
| --- | --- | --- |
| Gallery | `chat_attach_gallery` | `onPickGallery` — the picture picker the composer's "+" already opened |
| Stickers | `chat_attach_stickers` | `onOpenStickers` — §13 M14's sticker sheet, which already sends |

The other ten are dimmed, take no tap, and the line under the grid says which two work. Each one's
missing piece is named in `AttachmentCells.kt`: no document / audio-file / GIF / contact-card /
location / poll / event message type on the wire (`ChatApi.MEDIA_TYPES` is image, voice, sticker),
no camera capture path in the build, no per-chat disappearing timer, and no `image_once` send path
even though §13 can render one.

## Wiring this into the thread (not done here)

`ChatThreadScreen.kt` is outside this package, so nothing in the sheet is reachable until the thread
opens it. The change is three lines in `ChatThreadContent`:

```kotlin
var attachmentsOpen by remember { mutableStateOf(false) }

// the composer's "+" opens the sheet instead of jumping straight to the picker
onPickImage = { attachmentsOpen = true },

if (attachmentsOpen) {
    AttachmentSheet(
        onPickGallery = {
            attachmentsOpen = false
            onPickImage()            // the existing picker launcher
        },
        onOpenStickers = {
            attachmentsOpen = false
            stickersOpen = true      // the existing sticker sheet state
        },
        onDismiss = { attachmentsOpen = false },
    )
}
```

The sheet draws its own scrim, so it sits over the thread the way §32 A1 draws it and needs no
`Dialog`.
