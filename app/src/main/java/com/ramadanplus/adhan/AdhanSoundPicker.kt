package com.ramadanplus.adhan

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * The adhan sound: the three recordings that ship in the app, then the person's own file, then the
 * phone's own alarm.
 *
 * One choice, stored once, read by both the prayer notification and the in-app player, so what the
 * picker auditions is what rings at Fajr. The line under the list is the honest one about the file
 * the person adds: it stays on this phone.
 */
@Composable
fun AdhanSoundSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { AdhanSettingsStore(context) }
    val player = remember { AdhanPlayer(context) }
    var stored by remember { mutableStateOf(store.loadSound()) }
    var messageAr by remember { mutableStateOf<String?>(null) }
    var auditioning by remember { mutableStateOf(false) }

    val resolved = resolveAdhanSound(
        stored = stored,
        exists = AdhanSoundFiles::exists,
        sizeOf = AdhanSoundFiles::sizeOf,
    )

    DisposableEffect(Unit) {
        onDispose { player.stop() }
    }

    fun choose(sound: AdhanSound) {
        player.stop()
        auditioning = false
        stored = sound
        store.saveSound(sound)
        messageAr = resolveAdhanSound(sound, AdhanSoundFiles::exists, AdhanSoundFiles::sizeOf).fellBackAr
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val copied = AdhanSoundFiles.copyIn(context, uri)
            val path = copied.getOrNull()
            if (path != null) {
                choose(AdhanSound.Own(path))
                messageAr = null
            } else {
                val error = copied.exceptionOrNull() as? AdhanFileError
                messageAr = error?.messageAr ?: AdhanFileError.Unreadable.messageAr
            }
        }
    }

    AdhanSoundSectionContent(
        stored = stored,
        resolved = resolved,
        auditioning = auditioning,
        messageAr = messageAr,
        onChoose = ::choose,
        onPickOwn = { picker.launch(arrayOf("audio/*")) },
        onAudition = {
            if (auditioning) {
                player.stop()
                auditioning = false
            } else {
                val played = player.play(resolved.sound)
                auditioning = played.isSuccess
                if (played.isFailure) {
                    messageAr = (played.exceptionOrNull() as? AdhanFileError)?.messageAr
                        ?: AdhanFileError.Unplayable.messageAr
                }
            }
        },
        modifier = modifier,
    )
}

/** The same section without a store or a player, so a fixed state can be drawn and photographed. */
@Composable
fun AdhanSoundSectionContent(
    stored: AdhanSound,
    resolved: ResolvedSound,
    auditioning: Boolean,
    messageAr: String?,
    onChoose: (AdhanSound) -> Unit,
    onPickOwn: () -> Unit,
    onAudition: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (key in AdhanSound.bundledKeys) {
            SoundRow(
                label = bundledAdhanNameAr(key),
                selected = stored is AdhanSound.Bundled && stored.key == key,
                tag = "adhan_sound_$key",
                onClick = { onChoose(AdhanSound.Bundled(key)) },
            )
        }

        SoundRow(
            label = when (stored) {
                is AdhanSound.Own -> "أذانك: ${stored.path.substringAfterLast('/')}"
                else -> "أذانك من ملف على الموبايل"
            },
            selected = stored is AdhanSound.Own,
            tag = "adhan_sound_own",
            onClick = onPickOwn,
        )

        SoundRow(
            label = "صوت المنبه في الموبايل",
            selected = stored is AdhanSound.SystemAlarm,
            tag = "adhan_sound_system",
            onClick = { onChoose(AdhanSound.SystemAlarm) },
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onAudition, modifier = Modifier.testTag("adhan_sound_audition")) {
                Text(text = if (auditioning) "إيقاف" else "اسمع الصوت")
            }
            Text(
                text = if (auditioning) "بيتشغّل دلوقتي" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        messageAr?.let { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("adhan_sound_message"),
            )
        }

        Text(
            text = "الملف اللي بتضيفه بيفضل على الموبايل ده، ومش بيتبعت لأي مكان.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp).testTag("adhan_sound_private_note"),
        )
    }
}

@Composable
private fun SoundRow(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).testTag(tag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
