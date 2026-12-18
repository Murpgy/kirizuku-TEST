package moe.shizuku.manager.users.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import moe.shizuku.manager.R
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.Users

/** The other users a package's one row also stands for; nothing when [users] is empty. */
@Composable
fun AlsoInNote(users: List<UserId>, modifier: Modifier = Modifier) {
    if (users.isEmpty()) return
    val known by Users.known.collectAsState()
    val names = users.map { userName(it, known[it]?.name) }.joinToString(", ")
    Text(
        text = stringResource(R.string.also_in_users, names),
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
