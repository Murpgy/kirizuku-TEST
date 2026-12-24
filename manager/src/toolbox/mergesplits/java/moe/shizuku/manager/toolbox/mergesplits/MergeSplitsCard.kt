package moe.shizuku.manager.toolbox.mergesplits

import android.content.Context
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.ui.component.PillButton
import moe.shizuku.manager.ui.component.SegmentedCard

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MergeSplitsCard(archive: File, displayName: String) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val device = remember(context) { DeviceProfile.current(context) }

    var splits by remember(archive.path) { mutableStateOf<List<SplitEntry>>(emptyList()) }
    var mode by remember(archive.path) { mutableStateOf(MergeMode.DeviceOnly) }
    var selected by remember(archive.path) { mutableStateOf<Set<String>>(emptySet()) }
    var advancedOpen by rememberSaveable(archive.path) { mutableStateOf(false) }
    var stage by remember { mutableStateOf<MergeStage?>(null) }

    LaunchedEffect(archive.path) {
        val found =
            withContext(Dispatchers.IO) {
                runCatching { SplitMerger.inspectSplits(archive, device) }.getOrDefault(emptyList())
            }
        splits = found
        selected = SplitMerger.defaultSelection(found, mode)
    }

    val saveLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/vnd.android.package-archive"),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            val chosen = selected
            stage = MergeStage.Extracting
            scope.launch {
                val error =
                    runMergeAndSave(
                        context = context,
                        archive = archive,
                        chosen = chosen,
                        uri = uri,
                        onStage = { stage = it },
                    )
                stage = null
                val message =
                    if (error == null) {
                        resources.getString(R.string.install_merge_done)
                    } else {
                        resources.getString(R.string.install_merge_failed, error)
                    }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }

    if (splits.isEmpty()) return

    val suggestedName = displayName.substringBeforeLast('.') + "-merged.apk"
    val busy = stage != null

    SegmentedCard {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.install_merge_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.install_merge_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == MergeMode.DeviceOnly,
                    enabled = !busy,
                    onClick = {
                        mode = MergeMode.DeviceOnly
                        selected = SplitMerger.defaultSelection(splits, MergeMode.DeviceOnly)
                    },
                    label = { Text(stringResource(R.string.install_merge_mode_device)) },
                )
                FilterChip(
                    selected = mode == MergeMode.Universal,
                    enabled = !busy,
                    onClick = {
                        mode = MergeMode.Universal
                        selected = SplitMerger.defaultSelection(splits, MergeMode.Universal)
                    },
                    label = { Text(stringResource(R.string.install_merge_mode_universal)) },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().clickable { advancedOpen = !advancedOpen }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.install_merge_advanced, selected.size, splits.size),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector =
                        if (advancedOpen) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                )
            }

            if (advancedOpen) {
                SplitSelectionList(
                    splits = splits,
                    selected = selected,
                    busy = busy,
                    onToggle = { name, checked -> selected = if (checked) selected - name else selected + name },
                )
            }

            val currentStage = stage
            if (currentStage != null) {
                MergeProgressRow(currentStage)
            } else {
                PillButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = selected.isNotEmpty(),
                    onClick = { saveLauncher.launch(suggestedName) },
                ) {
                    Text(stringResource(R.string.install_merge_save))
                }
            }
        }
    }
}

@Composable
private fun SplitSelectionList(
    splits: List<SplitEntry>,
    selected: Set<String>,
    busy: Boolean,
    onToggle: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        splits.forEach { split ->
            val checked = split.name in selected
            val sizeText = Formatter.formatShortFileSize(context, split.sizeBytes)
            val note =
                when {
                    split.isBase -> stringResource(R.string.install_merge_base)
                    split.matchesDevice -> "$sizeText · ${stringResource(R.string.install_merge_device_match)}"
                    else -> sizeText
                }
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .clickable(enabled = !busy && !split.isBase) { onToggle(split.name, checked) }
                        .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = checked,
                    enabled = !busy && !split.isBase,
                    onCheckedChange = null,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = split.name.substringAfterLast('/'),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MergeProgressRow(stage: MergeStage) {
    val labelRes =
        when (stage) {
            MergeStage.Extracting -> R.string.install_merge_extracting
            MergeStage.Merging -> R.string.install_merge_merging
            MergeStage.Signing -> R.string.install_merge_signing
        }
    Row(verticalAlignment = Alignment.CenterVertically) {
        LoadingIndicator()
        Spacer(modifier = Modifier.width(12.dp))
        Text(stringResource(labelRes))
    }
}

private suspend fun runMergeAndSave(
    context: Context,
    archive: File,
    chosen: Set<String>,
    uri: android.net.Uri,
    onStage: (MergeStage) -> Unit,
): String? {
    val workDir = File(context.cacheDir, "split-merge-${System.currentTimeMillis()}")
    val mergedFile = File(context.cacheDir, "merged-${System.currentTimeMillis()}.apk")
    return try {
        withContext(Dispatchers.IO) {
            SplitMerger.merge(archive, chosen, mergedFile, workDir, onStage)
            writeToUri(context, uri, mergedFile)
        }
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        e.message ?: e.javaClass.simpleName
    } catch (e: IllegalStateException) {
        e.message ?: e.javaClass.simpleName
    } catch (e: IllegalArgumentException) {
        e.message ?: e.javaClass.simpleName
    } catch (e: SecurityException) {
        e.message ?: e.javaClass.simpleName
    } catch (e: GeneralSecurityException) {
        e.message ?: e.javaClass.simpleName
    } finally {
        mergedFile.delete()
    }
}

private fun writeToUri(context: Context, uri: android.net.Uri, source: File) {
    val output = context.contentResolver.openOutputStream(uri) ?: error("Could not open output file")
    output.use { out -> source.inputStream().use { input -> input.copyTo(out) } }
}
