package com.ramadanplus.ui.communities

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What a communities or a channel page is made of, and the one door the screens read it through.
 *
 * The app server has no communities and no channels endpoints yet: `docs/API_SPECIFICATION.md` has
 * neither word in it, and `docs/SHELL_STATUS.md` counts both surfaces as NOT STARTED. So the screens
 * are written against [CommunitiesSource] and the only implementation that ships today is
 * [CommunitiesSource.Unavailable], which answers every call with the honest failure the screens then
 * draw. Nothing here invents a community, a channel, an update or a follower count: when a list is
 * empty because the server said so it draws the reference's empty state, and when the read failed it
 * says which failure it was.
 */

/** One community, as a list row and as the page's own header need it. */
data class CommunitySummary(
    val id: String,
    val name: String,
    val memberCount: Int,
    val groupCount: Int,
    val avatarUrl: String? = null,
)

/** One of a community's groups: the row under "الجروبات" (doc §29 H4). */
data class CommunityGroupRow(
    val id: String,
    val name: String,
    val memberCount: Int,
    /** The conversation the row opens, when the server gives one; null draws the row without a tap. */
    val conversationId: String? = null,
)

/** A community's page (doc §29, 218/219). */
data class CommunityPage(
    val summary: CommunitySummary,
    val groups: List<CommunityGroupRow>,
    /** The announcements channel is the community's own; only an admin sees the send action (§29 H3). */
    val announcementsChannelId: String? = null,
    val viewerIsAdmin: Boolean = false,
)

/** One channel, as the guide's rows and the channel's header need it. */
data class ChannelSummary(
    val id: String,
    val name: String,
    val followerCount: Int,
    val verified: Boolean = false,
    val followed: Boolean = false,
    val avatarUrl: String? = null,
)

/** §35 K2: the two reactions the reference draws on an update. */
enum class ChannelReactionKind { Heart, Like }

data class ChannelReaction(val kind: ChannelReactionKind, val count: Int)

/** §35 K3: a link preview - the domain above, the link's own title below. */
data class ChannelLinkPreview(
    val domain: String,
    val title: String,
    val imageUrl: String? = null,
)

/** One update on a channel: text, maybe a picture, its reactions, and when it was posted. */
data class ChannelUpdate(
    val id: String,
    val text: String,
    val atMillis: Long,
    val imageUrl: String? = null,
    val reactions: List<ChannelReaction> = emptyList(),
    val link: ChannelLinkPreview? = null,
)

/** A channel's own screen and its info page (doc §35 230/231, §38 248/249). */
data class ChannelPage(
    val summary: ChannelSummary,
    val description: String = "",
    val publicChannel: Boolean = true,
    val muted: Boolean = false,
    /** §38 C2: whether the reader's own profile shows to this channel's followers. */
    val profileHidden: Boolean = true,
    val updates: List<ChannelUpdate> = emptyList(),
)

/** §29 K3: the four filters the guide's chips carry, in the reference's order. */
enum class ChannelFilter { Explore, MostActive, Popular, New }

/** One screen's read, as a value: "empty" and "we could not ask" are different screens. */
sealed interface ReadState<out T> {
    data object Loading : ReadState<Nothing>
    data class Ready<T>(val value: T) : ReadState<T>
    data class Failed(val error: DataError) : ReadState<Nothing>
}

fun <T> DataResult<T>.asReadState(): ReadState<T> = when (this) {
    is DataResult.Success -> ReadState.Ready(value)
    is DataResult.Failure -> ReadState.Failed(error)
}

/**
 * Everything these five screens can ask the server for.
 *
 * One method per fact, each answering with the data layer's own [DataResult] so a failure keeps its
 * wire code. A real implementation belongs in `data/api` beside the other APIs, which this stream
 * does not own; until then the screens are drawn against this interface and the integrator wires
 * whichever implementation exists.
 */
interface CommunitiesSource {

    suspend fun communities(): DataResult<List<CommunitySummary>>

    suspend fun community(communityId: String): DataResult<CommunityPage>

    suspend fun createCommunity(name: String, description: String): DataResult<CommunitySummary>

    suspend fun channels(filter: ChannelFilter, query: String): DataResult<List<ChannelSummary>>

    suspend fun channel(channelId: String): DataResult<ChannelPage>

    suspend fun createChannel(name: String, description: String): DataResult<ChannelSummary>

    /** §38 F2: following is what the sheet explains before it happens, so consent is part of it. */
    suspend fun follow(channelId: String): DataResult<Unit>

    suspend fun unfollow(channelId: String): DataResult<Unit>

    suspend fun setMuted(channelId: String, muted: Boolean): DataResult<Unit>

    suspend fun reportChannel(channelId: String): DataResult<Unit>

    /**
     * The state the app can honestly draw today: the server has no such endpoints, so every call
     * reports `not_configured` with the operation it did not attempt, which is the same error the
     * rest of the app uses when there is nothing to call.
     */
    object Unavailable : CommunitiesSource {
        private fun missing(operation: String): DataResult<Nothing> =
            DataResult.Failure(DataError.NotConfigured(operation))

        override suspend fun communities(): DataResult<List<CommunitySummary>> =
            missing("communities.list")

        override suspend fun community(communityId: String): DataResult<CommunityPage> =
            missing("communities.get")

        override suspend fun createCommunity(name: String, description: String): DataResult<CommunitySummary> =
            missing("communities.create")

        override suspend fun channels(filter: ChannelFilter, query: String): DataResult<List<ChannelSummary>> =
            missing("channels.list")

        override suspend fun channel(channelId: String): DataResult<ChannelPage> =
            missing("channels.get")

        override suspend fun createChannel(name: String, description: String): DataResult<ChannelSummary> =
            missing("channels.create")

        override suspend fun follow(channelId: String): DataResult<Unit> = missing("channels.follow")

        override suspend fun unfollow(channelId: String): DataResult<Unit> = missing("channels.unfollow")

        override suspend fun setMuted(channelId: String, muted: Boolean): DataResult<Unit> =
            missing("channels.mute")

        override suspend fun reportChannel(channelId: String): DataResult<Unit> = missing("channels.report")
    }
}

/**
 * One screen's reads and writes, held as Compose state.
 *
 * A plain class rather than a view model on purpose: it needs no session, no factory and no lifecycle
 * of its own, and the screens that use it are the only owners of what it holds. `busy` is one flag
 * for one action at a time, because a second tap on "متابعة" while the first is still out would
 * otherwise ask the server twice.
 */
class CommunitiesStore(
    private val source: CommunitiesSource,
    private val scope: CoroutineScope,
) {
    var communities by mutableStateOf<ReadState<List<CommunitySummary>>>(ReadState.Loading)
        private set
    var community by mutableStateOf<ReadState<CommunityPage>>(ReadState.Loading)
        private set
    var channels by mutableStateOf<ReadState<List<ChannelSummary>>>(ReadState.Loading)
        private set
    var channel by mutableStateOf<ReadState<ChannelPage>>(ReadState.Loading)
        private set

    /** The last action's failure, drawn as a line on the page and cleared by the next action. */
    var actionError by mutableStateOf<DataError?>(null)
        private set

    /** True while one write is in flight, so the control that started it can disable itself. */
    var busy by mutableStateOf(false)
        private set

    fun clearActionError() {
        actionError = null
    }

    fun loadCommunities() {
        scope.launch {
            communities = ReadState.Loading
            communities = source.communities().asReadState()
        }
    }

    fun loadCommunity(communityId: String) {
        scope.launch {
            community = ReadState.Loading
            community = source.community(communityId).asReadState()
        }
    }

    fun loadChannels(filter: ChannelFilter, query: String) {
        scope.launch {
            channels = ReadState.Loading
            channels = source.channels(filter, query).asReadState()
        }
    }

    fun loadChannel(channelId: String) {
        scope.launch {
            channel = ReadState.Loading
            channel = source.channel(channelId).asReadState()
        }
    }

    fun createCommunity(name: String, description: String, onCreated: (String) -> Unit) {
        scope.launch {
            busy = true
            when (val result = source.createCommunity(name, description)) {
                is DataResult.Success -> onCreated(result.value.id)
                is DataResult.Failure -> actionError = result.error
            }
            busy = false
        }
    }

    fun createChannel(name: String, description: String, onCreated: (String) -> Unit) {
        scope.launch {
            busy = true
            when (val result = source.createChannel(name, description)) {
                is DataResult.Success -> onCreated(result.value.id)
                is DataResult.Failure -> actionError = result.error
            }
            busy = false
        }
    }

    fun follow(channelId: String, onDone: () -> Unit = {}) = act({ source.follow(channelId) }, onDone)

    fun unfollow(channelId: String, onDone: () -> Unit = {}) = act({ source.unfollow(channelId) }, onDone)

    fun setMuted(channelId: String, muted: Boolean, onDone: () -> Unit = {}) =
        act({ source.setMuted(channelId, muted) }, onDone)

    fun reportChannel(channelId: String, onDone: () -> Unit = {}) =
        act({ source.reportChannel(channelId) }, onDone)

    private fun act(call: suspend () -> DataResult<Unit>, onDone: () -> Unit) {
        scope.launch {
            busy = true
            actionError = null
            when (val result = call()) {
                is DataResult.Success -> onDone()
                is DataResult.Failure -> actionError = result.error
            }
            busy = false
        }
    }
}
