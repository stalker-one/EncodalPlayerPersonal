package com.example.encodalplayerpersonal.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.encodalplayerpersonal.util.AppUpdater
import com.example.encodalplayerpersonal.util.UpdateDownload
import com.example.encodalplayerpersonal.util.formatFileSize

/** Download + install flow that stays inside the app (no browser, no GitHub page). */
@Composable
fun UpdateActions(apkUrl: String?, releaseUrl: String, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val download by AppUpdater.state.collectAsStateWithLifecycle()
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    when (val d = download) {
      is UpdateDownload.Downloading -> {
        if (d.progress >= 0f) {
          LinearProgressIndicator(progress = { d.progress }, modifier = Modifier.fillMaxWidth())
        } else {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Text(
          if (d.progress >= 0f) "Downloading… ${(d.progress * 100).toInt()}% · ${formatFileSize(d.bytes)}"
          else "Downloading… ${formatFileSize(d.bytes)}",
          style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(onClick = { AppUpdater.reset() }) { Text("Cancel") }
      }
      is UpdateDownload.Ready -> {
        androidx.compose.runtime.LaunchedEffect(d.file) { AppUpdater.autoInstall(context, d.file) }
        Button(
          onClick = { AppUpdater.install(context, d.file) },
          modifier = Modifier.fillMaxWidth().testTag("install_update_btn"),
        ) {
          Icon(Icons.Default.SystemUpdate, null, modifier = Modifier.size(18.dp))
          Text("  Install update")
        }
        Text(
          "If Android asks, allow installs from Encodal Player, then tap Install update.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      is UpdateDownload.Failed -> {
        Text(d.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        Button(onClick = { startDownload(context, apkUrl, releaseUrl) }) { Text("Retry") }
      }
      UpdateDownload.Idle -> {
        Button(
          onClick = { startDownload(context, apkUrl, releaseUrl) },
          modifier = Modifier.fillMaxWidth().testTag("download_release_btn"),
        ) {
          Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(18.dp))
          Text("  Update now")
        }
      }
    }
  }
}

private fun startDownload(context: android.content.Context, apkUrl: String?, @Suppress("UNUSED_PARAMETER") releaseUrl: String) {
  if (apkUrl != null) AppUpdater.download(context, apkUrl)
}
