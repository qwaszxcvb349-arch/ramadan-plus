package com.ramadanplus.ui.chat.media

/** What a long press on a media message may offer (skin §13 M15, §17). */
enum class MediaAction { Reply, Forward, Save, Copy, AddToStickers, Delete, Info }

/**
 * M15: what a view-once message may not do.
 *
 * The report is exact about the shape of this rule: forwarding, saving, copying and turning into a
 * sticker are not in the menu at all for a view-once message, rather than being there and greyed
 * out. A disabled row still tells a person the app thought about it; an absent row tells them it is
 * not a thing this message can do.
 *
 * This lives in code rather than in a screen so the message menu, the open viewer and anything
 * added later ask the same object instead of each keeping its own list.
 */
object MediaActionRules {

    fun forMessage(spec: ChatMediaSpec): List<MediaAction> {
        val actions = mutableListOf(MediaAction.Reply)
        if (!spec.viewOnce) {
            actions += MediaAction.Forward
            if (spec.kind != MediaKind.Sticker) {
                actions += MediaAction.Save
            }
            if (spec.kind == MediaKind.Image) {
                actions += MediaAction.AddToStickers
            }
            if (spec.caption.isNotEmpty()) {
                actions += MediaAction.Copy
            }
        }
        actions += MediaAction.Delete
        actions += MediaAction.Info
        return actions
    }

    fun offers(action: MediaAction, spec: ChatMediaSpec): Boolean = forMessage(spec).contains(action)

    /** The viewer's own menu, which the report says carries none of the sharing rows at all. */
    fun forOpenViewer(spec: ChatMediaSpec): List<MediaAction> =
        if (spec.viewOnce) emptyList() else forMessage(spec)

    /** A sticker is never sent as view-once, so the "١" control is not offered for one. */
    fun offersViewOnce(kind: MediaKind): Boolean = ViewOnceRules.allowsViewOnce(kind)
}
