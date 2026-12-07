package com.example.encodalplayerpersonal.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Clean bulleted list of new features/changes (one per line of [notes]). */
@Composable
fun ReleaseNotesList(notes: String, modifier: Modifier = Modifier) {
  val items = notes.lines().filter { it.isNotBlank() }.ifEmpty { listOf("Bug fixes and improvements") }
  Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    items.forEach { item ->
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
          Modifier.padding(top = 7.dp)
            .size(6.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
        )
        Text(item, style = MaterialTheme.typography.bodyMedium)
      }
    }
  }
}
