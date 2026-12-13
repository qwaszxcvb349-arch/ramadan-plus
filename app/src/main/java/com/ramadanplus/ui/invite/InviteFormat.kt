package com.ramadanplus.ui.invite

import com.ramadanplus.ui.groups.GroupsFormat

/**
 * The small rules behind the four §37 screens, kept out of the composables so they can be checked
 * on the JVM instead of by looking at a screen.
 *
 * Two identifiers already exist in this app and neither is invented here:
 *
 *  - the **join code** on a group (`Group.joinCode`, six characters from
 *    `ABCDEFGHJKLMNPQRSTUVWXYZ23456789`), which `ui/groups` already shows, normalises and shares;
 *  - the **friend code** on an account (`GET /me/friend-code`, the contract's own example is
 *    `RM7K2Q`), which the identity screen already shows.
 *
 * The link is the shape §37 gives it - our own domain, `ramadan.plus/j/...`, never WhatsApp's - with
 * the group's join code at the end. Normalising and grouping a code is the rule `GroupsFormat`
 * already owns, so it is called rather than copied: two copies of a bidi rule drift, and the copy
 * that drifts is the one that shuffles a code someone is reading across a room.
 */
object InviteFormat {

    /** §37 I1: the invite link is on our domain, and `j` is the join segment. */
    const val LINK_PREFIX = "https://ramadan.plus/j/"

    /** `GET /me/friend-code` issues codes with this prefix; the contract's example is `RM7K2Q`. */
    const val FRIEND_CODE_PREFIX = "RM"

    /** Upper-case letters and digits only, with Arabic-Indic digits read as their value. */
    fun normalize(raw: String): String = GroupsFormat.normalizeJoinCode(raw)

    /** The code in groups of three, for reading across a room: `B4JN2M` becomes `B4J N2M`. */
    fun grouped(raw: String): String = GroupsFormat.formatJoinCode(raw)

    /** The grouped code inside left-to-right isolates, so an Arabic line cannot reorder it. */
    fun isolatedCode(raw: String): String = GroupsFormat.isolatedJoinCode(raw)

    /**
     * The invite link for a group's join code, or null when there is no code to put in it.
     *
     * Null rather than a link with an empty tail: `ramadan.plus/j/` on its own would send somebody
     * to a page that cannot join anything.
     */
    fun inviteLink(joinCode: String?): String? {
        val code = normalize(joinCode.orEmpty())
        return if (code.isEmpty()) null else LINK_PREFIX + code
    }

    /**
     * What the QR on the "my code" screen carries.
     *
     * The friend code itself and nothing else. A code short enough to fit a small, easy-to-scan
     * symbol is the whole point of the picture, and the app has no deep link for a friend code, so a
     * made-up URL path would be a link nothing answers.
     */
    fun friendCodePayload(friendCode: String?): String? =
        normalize(friendCode.orEmpty()).takeIf { it.isNotEmpty() }

    /** Whether a scanned or typed string is shaped like one of the app's friend codes. */
    fun looksLikeFriendCode(raw: String): Boolean {
        val code = normalize(raw)
        return code.length == 6 && code.startsWith(FRIEND_CODE_PREFIX)
    }

    /**
     * The words the share sheet carries for a group invitation: the group, the code to type, and the
     * link. Both identifiers go out because the link is what a person forwards, and the code is what
     * the app actually accepts today.
     */
    fun shareInviteText(arabic: Boolean, groupName: String, link: String, joinCode: String): String {
        val code = grouped(joinCode)
        return if (arabic) {
            "انضم لمجموعة «$groupName» على رمضان بلس.\n" +
                "كود الانضمام: $code\n" +
                "اللينك: $link"
        } else {
            "Join the group \"$groupName\" on Ramadan+.\n" +
                "Join code: $code\n" +
                "Link: $link"
        }
    }

    /** The words the share sheet carries for a friend code. */
    fun shareFriendText(arabic: Boolean, displayName: String, friendCode: String): String {
        val code = grouped(friendCode)
        val name = displayName.trim().ifEmpty { if (arabic) "حسابي" else "my account" }
        return if (arabic) {
            "ضيفني على رمضان بلس بكود الصديق: $code ($name)"
        } else {
            "Add me on Ramadan+ with my friend code: $code ($name)"
        }
    }

    /**
     * §37 G3's search over the groups a person manages: by name only, and everyone while the field
     * is empty. The role is not matched, because a search for "مشرف" would then return every group
     * instead of one.
     */
    fun <T> filterByName(items: List<T>, query: String, name: (T) -> String): List<T> {
        val needle = query.trim()
        if (needle.isEmpty()) return items
        return items.filter { name(it).contains(needle, ignoreCase = true) }
    }
}
