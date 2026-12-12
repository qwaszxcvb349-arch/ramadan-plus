package com.ramadanplus.ui.quran

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ramadanplus.core.quran.QuranRepository
import com.ramadanplus.playback.QuranPlaybackHolder

/**
 * الآيات أثناء الاستماع - the verse on its own, while it is being recited.
 *
 * The reader already marks the ayah that is playing, which is what a person reading along needs. This
 * is the other half of the prompt's row: one verse, large, with nothing else on the screen, for
 * somebody listening rather than following a page - driving, walking, with the phone face up.
 *
 * Every value it draws comes from the player's own state. The two arrows ask the player for the
 * neighbouring ayah of the same surah with the same reciter, so moving through the run here and
 * moving through it in the reader are the same playback, not two of them. With nothing playing it
 * says so instead of showing an empty verse, and offers the way back to the reader.
 */
@Composable
fun ListeningScreen(
    repository: QuranRepository,
    onOpenReader: () -> Unit,
    onBack: () -> Unit,
) {
    val playback = QuranPlaybackHolder.playback
    val state by playback.state.collectAsStateWithLifecycle()
    val current = state.ayah
    val surahName = remember(current?.surah, repository) {
        current?.let { ayah ->
            repository.surahs().firstOrNull { it.number == ayah.surah }?.nameAr ?: "سورة ${ayah.surah}"
        }
    }
    val ayahs = remember(current?.surah, repository) {
        current?.let { repository.ayahs(it.surah) }.orEmpty()
    }
    val index = ayahs.indexOfFirst { it.number == current?.number }

    fun playNeighbour(step: Int) {
        // Read the ayah from the player rather than from this composition: the index captured here
        // goes stale as soon as the run moves on within the same surah, and a stale index made the
        // arrow play the verse it had already played.
        val playing = playback.state.value.ayah
        val reciter = playback.currentReciter ?: return
        val from = if (playing == null) -1 else ayahs.indexOfFirst { it.number == playing.number }
        val ayah = ayahs.getOrNull(from + step) ?: return
        playback.play(reciter, ayah.surah, ayah)
    }

    // Moving through the run from here has to be the same run the player is on. Without these the
    // player keeps whatever callbacks the last screen set, so "next" here could continue in another
    // surah; and they are taken away again when this screen goes.
    val handlersOwner = remember { Any() }
    DisposableEffect(handlersOwner) {
        onDispose { playback.clearHandlers(handlersOwner) }
    }
    LaunchedEffect(ayahs, current?.surah) {
        if (ayahs.isEmpty()) return@LaunchedEffect
        playback.setHandlers(
            owner = handlersOwner,
            next = { playNeighbour(1) },
            previous = { playNeighbour(-1) },
            finished = { playNeighbour(1) },
            nextAyah = { ayah ->
                val at = ayahs.indexOfFirst { it.number == ayah.number }
                ayahs.getOrNull(at + 1)
            },
        )
    }

    // The verse takes the middle of the screen and the controls sit under it: a listening screen with
    // everything stacked at the top leaves the bottom half empty, which is what the first device
    // frame showed. A long ayah still scrolls inside its own area rather than pushing the controls
    // off the screen.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("screen_listening"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("listening_back")) {
                Text("رجوع")
            }
            TextButton(onClick = onOpenReader, modifier = Modifier.testTag("listening_open_reader")) {
                Text("افتح المصحف")
            }
        }

        if (current == null) {
            Text(
                text = "لا يوجد استماع الآن",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("listening_empty"),
            )
            Text(
                text = "افتح المصحف، اختر سورة وقارئًا، ثم شغّل. ستعرض هذه الشاشة الآية التي تُتلى وحدها.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        Text(
            text = "$surahName · الآية ${current.number}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("listening_header"),
        )

        Box(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = current.text,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 28.dp)
                            .testTag("listening_ayah"),
                    )
                }
            }
        }

        if (state.durationMs > 0) {
            LinearProgressIndicator(
                progress = { (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().testTag("listening_progress"),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            TextButton(
                onClick = { playNeighbour(-1) },
                enabled = index > 0,
                modifier = Modifier.testTag("listening_previous"),
            ) { Text("السابقة") }

            TextButton(
                onClick = {
                    when {
                        state.isPlaying -> playback.pause()
                        state.isPaused -> playback.resume()
                        // Nothing playing: restart the verse on the screen rather than a button that
                        // does nothing when the state is idle or failed.
                        else -> playNeighbour(0)
                    }
                },
                modifier = Modifier.testTag("listening_play_pause"),
            ) { Text(if (state.isPlaying) "إيقاف مؤقت" else "تشغيل") }

            TextButton(
                onClick = { playNeighbour(1) },
                enabled = index >= 0 && index < ayahs.lastIndex,
                modifier = Modifier.testTag("listening_next"),
            ) { Text("التالية") }
        }

        state.notice?.let { notice ->
            Text(
                text = notice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
