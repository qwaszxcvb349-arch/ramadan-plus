package com.ramadanplus.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.SyncApi
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.launch

/**
 * الخصوصية: the two switches the server really keeps, and nothing it does not.
 *
 * `phone_visible_to_friends` and `read_receipts` are account settings, not phone settings: they live
 * on `me.settings`, they follow the account to another phone, and the server is what enforces them.
 * So each switch shows the value the server last confirmed, and only moves once the server has taken
 * the change - a switch that flips before the answer is a switch that lies when the answer is no.
 *
 * A setting the server has never written is drawn as unknown rather than off: off is a choice the
 * person made, and this screen must not invent one.
 */
@Composable
fun PrivacyScreen(
    onBack: () -> Unit,
    /**
     * The settings client, or null for the app's own.
     *
     * The parameter exists so a device test can watch what this screen sends without a server: the
     * two switches are the whole screen, and a row that claims they are saved needs a test that
     * flips them and reads back the call. Nothing on screen changes either way.
     */
    syncApiOverride: SyncApi? = null,
) {
    val context = LocalContext.current
    val syncApi = syncApiOverride ?: remember(context) { AppDeps.syncApi(context) }
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var phoneVisible by remember { mutableStateOf<Boolean?>(null) }
    var readReceipts by remember { mutableStateOf<Boolean?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        when (val answer = syncApi.sync()) {
            is DataResult.Success -> {
                phoneVisible = answer.value.settings?.phoneVisibleToFriends
                readReceipts = answer.value.settings?.readReceipts
                loading = false
            }
            is DataResult.Failure -> {
                failed = "مش قادر أقرا إعدادات حسابك دلوقتي. جرّب تاني."
                loading = false
            }
        }
    }

    fun save(phone: Boolean? = null, receipts: Boolean? = null) {
        busy = true
        scope.launch {
            when (syncApi.updatePrivacy(phoneVisibleToFriends = phone, readReceipts = receipts)) {
                is DataResult.Success -> {
                    // Only the value the server took moves on screen.
                    if (phone != null) phoneVisible = phone
                    if (receipts != null) readReceipts = receipts
                    failed = null
                }
                is DataResult.Failure -> failed = "السيرفر مارضيش يحفظ التغيير. جرّب تاني."
            }
            busy = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Space.screen)
            .testTag("screen_privacy"),
        verticalArrangement = Arrangement.spacedBy(Space.stack),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("الخصوصية", style = MaterialTheme.typography.titleLarge)
            androidx.compose.material3.TextButton(
                onClick = onBack,
                modifier = Modifier.testTag("privacy_back"),
            ) { Text("رجوع") }
        }

        when {
            loading -> Text(
                text = "بقرا إعدادات حسابك…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("privacy_loading"),
            )
            failed != null -> Text(
                text = failed.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("privacy_failed"),
            )
        }

        PrivacySwitch(
            title = "رقمي يبان لأصدقائي",
            detail = "لما تقفله، رقمك مش بيظهر لأي حد في التطبيق. الإعداد محفوظ في حسابك، " +
                "فبيفضل زي ما هو على أي جهاز تدخل منه.",
            checked = phoneVisible,
            enabled = !busy && !loading,
            tag = "privacy_phone_visible",
            onChange = { save(phone = it) },
        )

        PrivacySwitch(
            title = "إشعار قراءة الرسائل",
            detail = "لما تقفله، اللي بيكلمك مش بيشوف علامتين القراءة. الرسايل نفسها بتوصل زي ما هي.",
            checked = readReceipts,
            enabled = !busy && !loading,
            tag = "privacy_read_receipts",
            onChange = { save(receipts = it) },
        )

        Text(
            text = "الاتنين إعدادات حساب على السيرفر، والشاشة دي بتغيّرهم بـ PATCH /me/settings. " +
                "مين يشوف حالتك بيتظبط من شاشة حالتي، لأنه إعداد حالات مش إعداد حساب.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("privacy_note"),
        )
    }
}

/**
 * One setting, with the three states a setting really has: on, off, and not known yet.
 *
 * A null value draws the switch off but disabled, with the line under it saying the server has not
 * answered - so the person never reads a default as their own choice.
 */
@Composable
private fun PrivacySwitch(
    title: String,
    detail: String,
    checked: Boolean?,
    enabled: Boolean,
    tag: String,
    onChange: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = checked == true,
                onCheckedChange = { onChange(it) },
                enabled = enabled && checked != null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.testTag("${tag}_switch"),
            )
        }
        Text(
            text = if (checked == null) "لسه مقروش من السيرفر." else detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp).testTag("${tag}_detail"),
        )
    }
}
