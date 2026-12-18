package com.bd2germany.app.ui.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.ui.theme.BdGreen
import com.bd2germany.app.update.ReleaseInfo
import com.bd2germany.app.update.UpdateConfig
import com.bd2germany.app.update.UpdateState

/** Shows the app-update flow on top of any screen: new version, download progress, install. */
@Composable
fun UpdateDialog() {
    val app = LocalContext.current.applicationContext as BD2GermanyApplication
    val updater = app.appUpdater
    val state by updater.state.collectAsStateWithLifecycle()

    when (val s = state) {
        UpdateState.Idle, UpdateState.Checking -> Unit
        UpdateState.UpToDate -> InfoDialog("You're up to date", "You have the latest version of BD2Germany.") { updater.dismiss() }
        is UpdateState.Available -> AlertDialog(
            onDismissRequest = { updater.dismiss() },
            icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = BdGreen) },
            title = { Text("Update available: ${s.release.version}") },
            text = { ReleaseText(s.release) },
            confirmButton = { TextButton(onClick = { updater.download() }) { Text("Update now") } },
            dismissButton = {
                Column {
                    TextButton(onClick = { updater.dismiss() }) { Text("Later") }
                    TextButton(onClick = { updater.dismiss(skipVersion = true) }) { Text("Skip this version") }
                }
            },
        )
        is UpdateState.Downloading -> AlertDialog(
            onDismissRequest = {},
            icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = BdGreen) },
            title = { Text("Downloading ${s.release.version}") },
            text = {
                Column {
                    LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth(), color = BdGreen)
                    Spacer(Modifier.height(8.dp))
                    Text("${(s.progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {},
        )
        is UpdateState.ReadyToInstall -> AlertDialog(
            onDismissRequest = { updater.dismiss() },
            title = { Text("Ready to install") },
            text = { Text("Version ${s.release.version} is downloaded. Tap Install and confirm on the next screen. Your account and saved data stay on the phone.") },
            confirmButton = { TextButton(onClick = { updater.install() }) { Text("Install") } },
            dismissButton = { TextButton(onClick = { updater.dismiss() }) { Text("Later") } },
        )
        is UpdateState.NeedsPermission -> AlertDialog(
            onDismissRequest = { updater.dismiss() },
            title = { Text("Allow updates") },
            text = {
                Text(
                    "Android asks you once to allow BD2Germany to install updates. Turn on \"Allow from this source\" on the settings page, " +
                        "come back, and tap Install.",
                )
            },
            confirmButton = { TextButton(onClick = { updater.install() }) { Text("Install") } },
            dismissButton = { TextButton(onClick = { updater.dismiss() }) { Text("Later") } },
        )
        is UpdateState.Failed -> if (s.release != null) {
            AlertDialog(
                onDismissRequest = { updater.dismiss() },
                title = { Text("Update didn't work") },
                text = { Text(s.message) },
                confirmButton = { TextButton(onClick = { updater.download() }) { Text("Try again") } },
                dismissButton = { TextButton(onClick = { updater.dismiss() }) { Text("Cancel") } },
            )
        } else {
            val uriHandler = LocalUriHandler.current
            AlertDialog(
                onDismissRequest = { updater.dismiss() },
                title = { Text("Update didn't work") },
                text = { Text(s.message) },
                confirmButton = { TextButton(onClick = { updater.dismiss() }) { Text("OK") } },
                dismissButton = {
                    TextButton(onClick = {
                        updater.dismiss()
                        runCatching { uriHandler.openUri(UpdateConfig.RELEASES_PAGE_URL) }
                    }) { Text("Open download page") }
                },
            )
        }
    }
}

@Composable
private fun ReleaseText(release: ReleaseInfo) {
    Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
        val size = if (release.apkSize > 0) " (%.1f MB)".format(release.apkSize / 1_048_576.0) else ""
        Text("A new version of BD2Germany is ready to download$size. Your account and saved data stay on the phone.")
        if (release.notes.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text("What's new", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Text(release.notes, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun InfoDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}
