# ui/chat/media - skin section 13 (chat media)

Section 13 of `WHATSAPP_IOS_SKIN` is video messages, view-once, and the sticker sheet. This package
is that section and nothing else: it draws a media bubble, holds the phone's half of the view-once
rule, and draws the attachment preview and the sticker sheet. It does not own the thread, the
composer or the message menu, and it does not edit any of them.

## What is here

| File | What it is | Doc rows |
| --- | --- | --- |
| `MediaGeometry.kt` | every number, with its row, and the media bubble's shape | M1, M3, M4, M5, M7, M9, M13 |
| `MediaStrings.kt` | the words, Arabic and English | M9, M11, M12, M13, M14, §34 |
| `ChatMediaSpec.kt` | what a media row needs, and the wire types | all |
| `ViewOnceLedger.kt` | what the phone remembers about an opened message, and the rules | M10, M11, M12, validity |
| `MediaBitmaps.kt` | decoding, a video's first frame, a video's length, temp files | M4, M5 |
| `BubbleVideoPlayer.kt` | the in-bubble player, over a `TextureView` | M5, M6 |
| `MediaParts.kt` | the scrim, the meta line, the read tick, the "١" marker, the play disc, the length pill, the loading rectangle | M3, M4, M5, M9 |
| `ChatMediaBubble.kt` | the one call the thread makes: picture, video, sticker, sealed, opened | M1-M12 |
| `ViewOnceViewer.kt` | the full-screen one-time window, with `FLAG_SECURE` on that window only | M10, M11, M15 |
| `PendingMediaPreview.kt` | the chosen file above the field, with the "١" toggle and cancel | M13 |
| `StickerSheetPanel.kt` | the sheet, its tiles, and the sticker icon for the bar | M14 |
| `MediaActionRules.kt` | what a view-once message may not do | M15 |

## How the thread calls it

```kotlin
val spec = ChatMediaSpec.of(bubble, ledger, System.currentTimeMillis())
if (spec != null) {
    ChatMediaBubble(spec = spec, load = onLoadMedia, ledger = ledger, onOpened = viewModel::viewOnceOpened)
} else {
    // the existing text bubble
}
```

`ChatMediaBubble` also draws the viewer and records the open, so a screen does not have to own that
state. `onOpened` is where the server report belongs: when the server has a route for "this was
opened", call it there.

## The server contract this is built against (live, confirmed 13 Dec)

1. **Types.** `video`, `image_once`, `video_once` are live next to `image` and `sticker`. The thread
   copies `type` into `bubble.kind`, so these strings are the whole contract;
   `ChatApi.MEDIA_TYPES` has to accept them and `sendMedia(type = ChatMediaTypes.sendType(kind, viewOnce))`.
   A once-type wrapped around the wrong file kind is refused with `422 view_once_type_mismatch`, and
   that is drawn as "الملف مش متاح" with no retry.
2. **No preview, by design.** Uploading with `kind=image_once` seals the file and answers
   `url: null`; the sealed row has no url, no bytes and no dimensions. There is no server-side
   blurred preview and there will not be one. So the sealed body is `SealedMediaPlaceholder`: a
   block with the file's kind glyph, nothing fetched, nothing blurred, nothing guessed.
3. **The sender's receipt is `view_once`, not `message.read`.** The message carries
   `view_once.state` (`unopened` to `opened`) and `view_once.receipt = { opened_at, opened_by }`, and
   the socket emits `message.view_once_opened` with `{conversation_id, message_id, user_id,
   opened_at}`. `ViewOnceServerState.read(json)` and `ViewOnceOpenedEvent.read(json)` parse both.
   The row says "اتفتحت" only when `opened_at` is there; with read receipts off it stays unopened and
   that is correct, not a missing update.
4. **The refusals.** `410 view_once_already_opened` closes the viewer and leaves the row opened;
   `422 view_once_type_mismatch` shows the unavailable line. `ViewOnceRefusals` tells them apart
   from every other failure, and a terminal failure never offers a retry that cannot work.
5. **The open is enforced on the server.** This package draws the states that rule produces.

## Wiring this package does not do, because the files are not mine

- `ui/chat/ChatThreadScreen.kt`: replace the `hasPicture` branch with `ChatMediaBubble`; replace the
  sticker branch (which draws `ChatPicture` + `BubbleFooter`) with the same call; add `video` to the
  picker (`GetContent` with `"image/*"` only picks pictures today); show `PendingMediaPreview` above
  the composer once a file is chosen.
- `ui/chat/ChatSurface.kt`: `ChatComposerRow` has no sticker button. M14 needs one in the
  attachments bar; `StickerSheetTrigger` is that control.
- `ui/chat/MessageActionSheet.kt`: ask `MediaActionRules.forMessage(spec)` instead of always drawing
  forward and copy, so a view-once message offers neither.
- `data/model/Models.kt`: `Message` has no `view_once` object, so `ViewOnceServerState.read(json)`
  has nothing to read yet. One field, `viewOnce: ViewOnceServerState? = ViewOnceServerState.read(json)`,
  is what `ChatMediaSpec.of(..., server = ...)` needs.
- `data/chat/ChatEvents.kt`: add `"message.view_once_opened" -> ViewOnceOpenedEvent.read(data)` and a
  `ChatEvent.ViewOnceOpened` case, so the sender's row flips without a reload.
- `ui/chat/ChatMedia.kt`: its `StickerSheet` draws four text buttons and is drawn above the composer
  permanently. `StickerSheetPanel` replaces it; `ChatMedia.kt` also still needs its `ChatPicture` for
  non-§13 uses if any remain.
- `data/api/ChatApi.kt`: the three types above, and a view-once flag on send.
- `ui/chat/ChatState.kt`: a `createdAt` instant on `ChatBubble` would let the fourteen-day validity
  come from the message instead of from the first time this phone drew the row. The ledger stands in
  until then.

## Not done, and said plainly

- **Nothing here was compiled.** The box this was written on has Java 11 and no Android SDK, so
  `gradlew` cannot start; CI is the first compiler this code meets.
- **No unit tests.** The pure parts (`ChatMediaTypes`, `ViewOnceRules`, `MediaCaption`,
  `MediaActionRules`, `MediaStrings.duration`) deserve JVM tests in
  `app/src/test/java/com/ramadanplus/ui/chat/media/`, which is outside the one directory this
  worker was allowed to touch. The rules are written as pure functions so those tests are a file of
  asserts, not a refactor.
- **M10 against the M11-M13 correction, settled by the server.** The correction says the sealed row
  carries a thumbnail; M10 says no picture and no loading; the server sends neither a url nor a
  preview for a sealed file. The placeholder is what is drawn, and the correction's thumbnail cannot
  exist until a preview field does.
- **The play glyph does not flip in English.** It means forward in time, like the play control the
  voice row already draws, not forward in the sentence.
- **The sticker sheet is the app's four bundled stickers.** M14 asks for a sheet of its own, which
  this is; it does not add a pack.
