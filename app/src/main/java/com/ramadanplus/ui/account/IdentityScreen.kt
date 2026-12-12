package com.ramadanplus.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.RamadanPlusData
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.media.MediaQuota
import com.ramadanplus.data.media.MediaTypes
import com.ramadanplus.data.model.User
import com.ramadanplus.data.net.ServerMessages
import com.ramadanplus.ui.media.AvatarCircle
import com.ramadanplus.ui.media.AvatarControls
import com.ramadanplus.ui.media.AvatarRules
import com.ramadanplus.ui.media.mediaIdFromUrl
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * What a person needs before anyone can find them: a username, and the code they hand out.
 *
 * This screen exists because of a gap nobody noticed until two phones tried to test chat with each
 * other: every path into the friends screen asks for a username, a friend code or a user id, and a
 * fresh install showed none of the three. The account existed and had a code; the person holding the
 * phone had no way to read it. Nothing here invents an identity - the username is the server's to
 * accept and the code is the server's to assign - the screen only lets them be seen and said aloud.
 */
object UsernameRules {

    const val MIN = 3
    const val MAX = 20

    /**
     * What is wrong with [input], or null when it can be sent.
     *
     * Deliberately the conservative half of what the server allows: lowercase Latin letters, digits
     * and the underscore. The server is the authority and its refusal is shown to the person, so a
     * name that passes here and is refused there is a sentence on the screen, not a silent failure.
     * Arabic usernames are a product decision, not something this screen should decide by accident.
     */
    fun problem(input: String): String? {
        val name = input.trim()
        if (name.isEmpty()) return "اكتب اسم المستخدم"
        if (name.length < MIN) return "الاسم لازم يكون $MIN حروف على الأقل"
        if (name.length > MAX) return "الاسم لازم يكون $MAX حرف على الأكثر"
        if (!name.all { it in 'a'..'z' || it in '0'..'9' || it == '_' }) {
            return "حروف إنجليزية صغيرة وأرقام و _ بس"
        }
        if (name.first() in '0'..'9') return "الاسم ما يبدأش برقم"
        if (name.first() == '_' || name.last() == '_') return "الاسم ما يبدأش ولا ينتهي بـ _"
        return null
    }

    /** The name as the server should receive it: trimmed and lowercased, never as typed. */
    fun normalise(input: String): String = input.trim().lowercase()
}

/** The two facts this screen shows, and what happened to the last attempt to change them. */
data class IdentityState(
    val loading: Boolean = true,
    val username: String? = null,
    val friendCode: String? = null,
    val displayName: String = "",
    val bio: String = "",
    val busy: Boolean = false,
    val problem: String? = null,
    val saved: Boolean = false,
    val profileSaved: Boolean = false,
    val failed: String? = null,
    /** The picture the server last confirmed, read through the session rather than publicly. */
    val avatarUrl: String? = null,
    val avatarBusy: Boolean = false,
    val avatarMessage: String? = null,
    val avatarMessageIsError: Boolean = false,
)

class IdentityViewModel(
    private val data: RamadanPlusData,
    private val media: MediaApi,
) : ViewModel() {

    private val _state = MutableStateFlow(IdentityState())
    val state: StateFlow<IdentityState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, failed = null)
            when (val answer = data.accounts.me()) {
                is DataResult.Success -> {
                    val user: User = answer.value.user
                    _state.value = IdentityState(
                        loading = false,
                        username = user.username?.takeIf { it.isNotBlank() },
                        friendCode = user.friendCode?.takeIf { it.isNotBlank() },
                        displayName = user.displayName,
                        bio = user.bio.orEmpty(),
                        avatarUrl = user.avatarUrl,
                    )
                }
                is DataResult.Failure -> _state.value = _state.value.copy(
                    loading = false,
                    failed = com.ramadanplus.data.net.ServerMessages.arabicFor(answer.error)
                        ?: "مش قادر أجيب بيانات حسابك دلوقتي. جرّب تاني لما يكون فيه إنترنت.",
                )
            }
        }
    }

    /**
     * Checks the name, asks the server whether it is free, and saves it.
     *
     * The availability call is skipped when the name is the one the account already has: asking the
     * server whether you may keep your own name answers "no" and would refuse a save that changes
     * nothing.
     */
    fun save(input: String) {
        val name = UsernameRules.normalise(input)
        val problem = UsernameRules.problem(name)
        if (problem != null) {
            _state.value = _state.value.copy(problem = problem, saved = false)
            return
        }
        if (name == _state.value.username) {
            _state.value = _state.value.copy(problem = null, saved = true)
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(
                busy = true, problem = null, saved = false, profileSaved = false, failed = null,
            )
            when (val free = data.accounts.usernameAvailable(name)) {
                is DataResult.Success -> if (!free.value) {
                    _state.value = _state.value.copy(
                        busy = false,
                        problem = "الاسم ده محجوز. جرّب اسم تاني.",
                    )
                    return@launch
                }
                is DataResult.Failure -> {
                    _state.value = _state.value.copy(
                        busy = false,
                        failed = "مش قادر أتأكد إن الاسم متاح. جرّب تاني.",
                    )
                    return@launch
                }
            }
            when (val saved = data.accounts.setUsername(name)) {
                is DataResult.Success -> _state.value = _state.value.copy(
                    busy = false,
                    username = saved.value.username ?: name,
                    friendCode = saved.value.friendCode ?: _state.value.friendCode,
                    saved = true,
                )
                is DataResult.Failure -> _state.value = _state.value.copy(
                    busy = false,
                    problem = refusal(saved.error),
                )
            }
        }
    }

    /**
     * Saves the name people see and the one line under it.
     *
     * The username is what makes a person findable; this is what they are called once they are
     * found, and the prompt asks for both. The server is the authority on what it accepted, so the
     * screen shows what came back rather than what was typed.
     */
    fun saveProfile(displayName: String, bio: String) {
        val name = displayName.trim()
        if (name.isEmpty()) {
            _state.value = _state.value.copy(problem = "الاسم ما ينفعش يكون فاضي.", saved = false)
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(
                busy = true, problem = null, saved = false, profileSaved = false, failed = null,
            )
            when (val answer = data.accounts.updateProfile(
                displayName = name,
                bio = bio.trim().takeIf { it.isNotBlank() },
            )) {
                is DataResult.Success -> _state.value = _state.value.copy(
                    busy = false,
                    displayName = answer.value.displayName,
                    bio = answer.value.bio.orEmpty(),
                    profileSaved = true,
                )
                is DataResult.Failure -> _state.value = _state.value.copy(
                    busy = false,
                    failed = "مش قادر أحفظ الاسم دلوقتي. جرّب تاني.",
                )
            }
        }
    }

    /**
     * Uploads a picture and makes it the account's.
     *
     * Three steps in the only order that cannot lose the old picture: upload the new file, patch its
     * id in, and only then delete the old file. If any step fails, the account still has a picture.
     */
    fun changeAvatar(bytes: ByteArray, declaredMime: String?) {
        AvatarRules.problem(bytes, declaredMime)?.let { problem ->
            _state.value = _state.value.copy(avatarMessage = problem, avatarMessageIsError = true)
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(avatarBusy = true, avatarMessage = null, avatarMessageIsError = false)
            val uploaded = when (val answer = media.upload(
                kind = MediaTypes.IMAGE,
                mimeType = MediaTypes.sniff(bytes) ?: "image/jpeg",
                fileName = AvatarRules.fileNameFor(bytes),
                bytes = bytes,
            )) {
                is DataResult.Success -> answer.value
                is DataResult.Failure -> {
                    _state.value = _state.value.copy(
                        avatarBusy = false,
                        avatarMessage = MediaQuota.arabicFor(answer.error)
                            ?: ServerMessages.arabicFor(answer.error)
                            ?: "مش قادر أرفع الصورة دلوقتي. جرّب تاني.",
                        avatarMessageIsError = true,
                    )
                    return@launch
                }
            }
            val previous = mediaIdFromUrl(_state.value.avatarUrl)
            when (val saved = data.accounts.setAvatar(uploaded.id)) {
                is DataResult.Success -> {
                    _state.value = _state.value.copy(
                        avatarBusy = false,
                        avatarUrl = saved.value.avatarUrl ?: uploaded.url,
                        avatarMessage = "تم. صورتك اتغيرت.",
                        avatarMessageIsError = false,
                    )
                    // The old file is only now unreferenced; a failure here leaves a file behind,
                    // never a broken picture, so it is reported as nothing at all.
                    previous?.takeIf { it != uploaded.id }?.let { media.delete(it) }
                }
                is DataResult.Failure -> {
                    // The upload landed but was not attached: delete it so a refused picture does
                    // not quietly eat the account's quota.
                    media.delete(uploaded.id)
                    _state.value = _state.value.copy(
                        avatarBusy = false,
                        avatarMessage = MediaQuota.arabicFor(saved.error)
                            ?: "مش قادر أحفظ الصورة دلوقتي. جرّب تاني.",
                        avatarMessageIsError = true,
                    )
                }
            }
        }
    }

    /** Removes the picture, and only then the file behind it. */
    fun removeAvatar() {
        val previous = mediaIdFromUrl(_state.value.avatarUrl)
        viewModelScope.launch {
            _state.value = _state.value.copy(avatarBusy = true, avatarMessage = null, avatarMessageIsError = false)
            when (val saved = data.accounts.setAvatar(null)) {
                is DataResult.Success -> {
                    _state.value = _state.value.copy(
                        avatarBusy = false,
                        avatarUrl = null,
                        avatarMessage = "الصورة اتشالت.",
                        avatarMessageIsError = false,
                    )
                    previous?.let { media.delete(it) }
                }
                is DataResult.Failure -> _state.value = _state.value.copy(
                    avatarBusy = false,
                    avatarMessage = "مش قادر أشيل الصورة دلوقتي. جرّب تاني.",
                    avatarMessageIsError = true,
                )
            }
        }
    }

    /** What the server said, in words, rather than a generic "something went wrong". */
    private fun refusal(error: DataError): String = when (error) {
        is DataError.Validation -> "السيرفر رفض الاسم: ${error.reason}"
        is DataError.Conflict -> "الاسم ده محجوز."
        is DataError.Unauthorized -> "محتاج تسجّل دخول تاني."
        else -> "مش قادر أحفظ الاسم دلوقتي. جرّب تاني."
    }

    companion object {
        fun factory(data: RamadanPlusData, media: MediaApi) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                IdentityViewModel(data, media) as T
        }
    }
}

/**
 * The identity screen: your username, your friend code, and the words to give someone so they can
 * add you.
 */
@Composable
fun IdentityScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val media = remember(context) { AppDeps.media(context) }
    val viewModel: IdentityViewModel = viewModel(
        factory = IdentityViewModel.factory(AppDeps.data(context), media),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    var typed by remember { mutableStateOf("") }

    androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.load() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
            .testTag("screen_identity"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (onBack != null) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("identity_back")) {
                Text("رجوع")
            }
        }
        Text(
            text = "اسم المستخدم وكود الصديق",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "بالاتنين دول حد يقدر يلاقيك ويضيفك. الاسم تختاره إنت، والكود بيديهولك رمضان بلس.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (state.loading) {
            Row(
                modifier = Modifier.fillMaxWidth().testTag("identity_loading"),
                horizontalArrangement = Arrangement.Center,
            ) { CircularProgressIndicator() }
            return@Column
        }

        val failed = state.failed
        if (failed != null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Text(
                    text = failed,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp).testTag("identity_failed"),
                )
            }
            TextButton(onClick = { viewModel.load() }, modifier = Modifier.testTag("identity_retry")) {
                Text("جرّب تاني")
            }
        }

        // The picture, beside the name: it is what a friend sees in the list before they read
        // anything. Read through the session, because a media URL is not public.
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("صورتك", style = MaterialTheme.typography.titleSmall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AvatarCircle(
                        url = state.avatarUrl,
                        media = media,
                        size = 64.dp,
                        fallbackText = state.displayName,
                        tag = "identity_avatar",
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        AvatarControls(
                            currentUrl = state.avatarUrl,
                            busy = state.avatarBusy,
                            message = state.avatarMessage,
                            messageIsError = state.avatarMessageIsError,
                            onPick = { uri -> readPicture(context, uri) { bytes, mime -> viewModel.changeAvatar(bytes, mime) } },
                            onRemove = { viewModel.removeAvatar() },
                            tagPrefix = "identity_avatar",
                        )
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = state.username?.let { "@$it" } ?: "لسه مفيش اسم مستخدم",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("identity_username_value"),
                )
                Text(
                    text = state.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("كود الصديق", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = state.friendCode ?: "لسه مش موجود",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.testTag("identity_friend_code"),
                )
                val code = state.friendCode
                if (code != null) {
                    TextButton(
                        onClick = { clipboard.setText(AnnotatedString(code)) },
                        modifier = Modifier.testTag("identity_copy_code"),
                    ) { Text("انسخ الكود") }
                }
                Text(
                    text = "ابعت الكود لصاحبك، وهو يضيفك بيه من شاشة الأصدقاء.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // The name people see and the line under it, beside the username: the prompt asks for all
        // three on this screen, and only the username is about being found. These two are about being
        // recognised once somebody has found you.
        var name by remember(state.displayName) { mutableStateOf(state.displayName) }
        var bio by remember(state.bio) { mutableStateOf(state.bio) }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("اسمك ونبذتك", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("الاسم اللي يظهر للناس") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("identity_display_name_field"),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(140) },
                    label = { Text("نبذة قصيرة") },
                    modifier = Modifier.fillMaxWidth().testTag("identity_bio_field"),
                )
                Button(
                    onClick = { viewModel.saveProfile(name, bio) },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth().testTag("identity_save_profile"),
                ) { Text(if (state.busy) "جارٍ الحفظ" else "احفظ") }
                if (state.profileSaved) {
                    Text(
                        text = "تم الحفظ.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("identity_profile_saved"),
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (state.username == null) "اختار اسم المستخدم" else "غيّر اسم المستخدم",
                    style = MaterialTheme.typography.titleSmall,
                )
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it.take(UsernameRules.MAX) },
                    label = { Text("مثال: ahmed_95") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                    modifier = Modifier.fillMaxWidth().testTag("identity_username_field"),
                )
                val problem = state.problem
                if (problem != null) {
                    Text(
                        text = problem,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("identity_problem"),
                    )
                }
                if (state.saved) {
                    Text(
                        text = "اتحفظ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("identity_saved"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.busy) {
                        CircularProgressIndicator(modifier = Modifier.padding(end = 12.dp))
                    }
                    Button(
                        onClick = { viewModel.save(typed) },
                        enabled = !state.busy && typed.isNotBlank(),
                        modifier = Modifier.testTag("identity_save"),
                    ) { Text("احفظ") }
                }
            }
        }
    }
}

/**
 * Reads the one picture the system picker handed over, and nothing else.
 *
 * The photo picker gives a URI, not bytes, and the read can fail - the file can be gone, or a
 * provider can refuse - so a failure is a sentence on the screen rather than a crash.
 */
private fun readPicture(
    context: android.content.Context,
    uri: android.net.Uri,
    onBytes: (ByteArray, String?) -> Unit,
) {
    try {
        val mime = context.contentResolver.getType(uri)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null) {
            onBytes(ByteArray(0), mime)
        } else {
            onBytes(bytes, mime)
        }
    } catch (failure: Exception) {
        onBytes(ByteArray(0), null)
    }
}
