package com.ramadanplus.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * النسخة الاحتياطية: one file out, one file back in, with no server in between.
 *
 * Why it exists: a phone that has to be wiped - because the app was signed with a different key, or
 * because it was replaced - used to take the khatma progress, the adhkar counters, the deeds, the
 * bookmarks and every setting with it. The file is plain JSON, so it can also be read by a person.
 *
 * The two ends are the system's own file picker (`ACTION_CREATE_DOCUMENT` and `ACTION_OPEN_DOCUMENT`),
 * so the app never needs a storage permission and the person chooses where the file lives - a Drive
 * folder, a Downloads folder, or a memory card.
 */
@Composable
fun BackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { BackupStore(context) }
    var status by remember { mutableStateOf<String?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val export = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            failure = null
            val snapshot = withContext(Dispatchers.IO) { store.snapshot() }
            val text = BackupFormat.encode(snapshot, System.currentTimeMillis())
            val wrote = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                        ?: error("the file could not be opened")
                }
            }
            busy = false
            if (wrote.isSuccess) {
                status = "تم حفظ النسخة: ${BackupFormat.describe(snapshot)}."
            } else {
                failure = "مش قادر أكتب الملف. جرّب مكان تاني."
            }
        }
    }

    val import = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            failure = null
            status = null
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().toString(Charsets.UTF_8)
                    } ?: error("the file could not be read")
                    val snapshot = BackupFormat.decode(text)
                    snapshot to store.restore(snapshot)
                }
            }
            busy = false
            result.fold(
                onSuccess = { (snapshot, written) ->
                    status = "تمت الاستعادة: $written قيمة من ${snapshot.stores.size} ملف."
                },
                onFailure = { error ->
                    failure = when (error) {
                        is BackupFormat.BackupException -> error.message
                        else -> "مش قادر أقرأ الملف ده. تأكد إنه نسخة من رمضان بلس."
                    }
                },
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
            .testTag("screen_backup"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "نسخة احتياطية",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "النسخة بتشمل كل اللي محفوظ على الجهاز: تقدم الختمة وآخر موضع، وعدادات الأذكار " +
                "والمفضلة، والأعمال والنقاط، والعلامات والملاحظات، وإعدادات المواقيت والأذان، " +
                "والورد والمنظم. الملف نص عادي وتقدر تحفظه في أي مكان تختاره.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = {
                val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                    .format(java.util.Date())
                export.launch("ramadan-plus-backup-$today.json")
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().testTag("backup_export"),
        ) { Text(if (busy) "لحظة…" else "صدّر نسخة") }
        OutlinedButton(
            onClick = { import.launch(arrayOf("application/json", "text/plain", "*/*")) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().testTag("backup_import"),
        ) { Text("استعد من ملف") }
        status?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("backup_status"))
        }
        failure?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("backup_failure"))
        }
        Text(
            text = "الاستعادة بتحط القيم اللي في الملف، وما بتمسحش حاجة اتسجلت بعد تاريخ النسخة.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onBack, modifier = Modifier.testTag("backup_back")) { Text("رجوع") }
    }
}
