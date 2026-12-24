package moe.shizuku.manager.toolbox.mergesplits

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.ui.component.BarNavigation
import moe.shizuku.manager.ui.component.BarTitle
import moe.shizuku.manager.ui.component.PillButton
import moe.shizuku.manager.ui.component.ScreenTopBar
import moe.shizuku.manager.ui.component.ScrollingList
import moe.shizuku.manager.ui.component.SegmentedCard
import moe.shizuku.manager.ui.component.SegmentedListItem

private data class ChosenArchive(val file: File, val displayName: String)

@Composable
fun MergeSplitsScreen(bottomPadding: Dp, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var chosen by remember { mutableStateOf<ChosenArchive?>(null) }

    DisposableEffect(Unit) {
        onDispose { chosen?.file?.delete() }
    }

    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val name = queryDisplayName(context, uri)
                if (!SplitMerger.isSplitArchive(name)) {
                    Toast.makeText(context, R.string.merge_splits_choose_hint, Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val copied =
                    try {
                        withContext(Dispatchers.IO) { copyToCache(context, uri) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        showMergeError(context, e)
                        return@launch
                    } catch (e: IllegalStateException) {
                        showMergeError(context, e)
                        return@launch
                    } catch (e: SecurityException) {
                        showMergeError(context, e)
                        return@launch
                    }
                chosen?.file?.delete()
                chosen = ChosenArchive(copied, name)
            }
        }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            BarTitle.Text(stringResource(R.string.tab_merge_splits)),
            navigation = BarNavigation.Back(onBack),
        )

        ScrollingList(
            bottomPadding = bottomPadding,
            modifier = Modifier.fillMaxWidth().weight(1f),
            listState = listState,
            contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = bottomPadding),
            spacing = 13.dp,
        ) {
            item {
                val current = chosen
                SegmentedCard {
                    SegmentedListItem(
                        headlineContent = {
                            Text(
                                text = current?.displayName ?: stringResource(R.string.merge_splits_no_file),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        supportingContent = {
                            Text(stringResource(R.string.merge_splits_choose_hint))
                        },
                        trailingContent = {
                            PillButton(onClick = { picker.launch(arrayOf("*/*")) }) {
                                Text(stringResource(R.string.choose))
                            }
                        },
                        centerSlots = true,
                    )
                }
            }

            val current = chosen
            if (current != null) {
                item {
                    MergeSplitsCard(archive = current.file, displayName = current.displayName)
                }
            }
        }
    }
}

private fun showMergeError(context: Context, error: Throwable) {
    Toast.makeText(
            context,
            context.getString(R.string.install_merge_failed, error.message ?: error.javaClass.simpleName),
            Toast.LENGTH_LONG,
        )
        .show()
}

private fun queryDisplayName(context: Context, uri: Uri): String =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    } ?: uri.lastPathSegment ?: "bundle.apks"

private fun copyToCache(context: Context, uri: Uri): File {
    val dest = File(context.cacheDir, "split-input-${System.currentTimeMillis()}.apks")
    val input = context.contentResolver.openInputStream(uri) ?: error("Could not read selected file")
    input.use { src -> dest.outputStream().use { out -> src.copyTo(out) } }
    return dest
}
