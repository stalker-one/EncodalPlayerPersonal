package com.example.encodalplayerpersonal.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.PinDrop
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.encodalplayerpersonal.data.local.ListViewMode
import com.example.encodalplayerpersonal.ui.viewmodel.LibrarySort
import com.example.encodalplayerpersonal.ui.viewmodel.defaultAscending
import com.example.encodalplayerpersonal.ui.viewmodel.directionLabels

/** Everything the "View Mode / Layout / Sort / Fields / Advanced" dialog edits. */
data class ViewOptions(
  val viewMode: ListViewMode,
  val isGrid: Boolean,
  val sort: LibrarySort,
  val ascending: Boolean,
  val showLength: Boolean,
  val showHidden: Boolean,
  val recognizeNoMedia: Boolean,
  val fieldSize: Boolean,
  val fieldResolution: Boolean,
  val fieldNewTag: Boolean,
  val fieldThumbnails: Boolean = true,
  val fieldDate: Boolean = false,
  val fieldFormat: Boolean = true,
)

private fun LibrarySort.icon(): ImageVector =
  when (this) {
    LibrarySort.NAME -> Icons.Outlined.SortByAlpha
    LibrarySort.RECENT -> Icons.Outlined.CalendarMonth
    LibrarySort.PLAYED_TIME -> Icons.Outlined.History
    LibrarySort.STATUS -> Icons.Outlined.Slideshow
    LibrarySort.DURATION -> Icons.Outlined.OndemandVideo
    LibrarySort.SIZE -> Icons.Outlined.SdStorage
    LibrarySort.RESOLUTION -> Icons.Outlined.HighQuality
    LibrarySort.PATH -> Icons.Outlined.PinDrop
    LibrarySort.FRAME_RATE -> Icons.Outlined.Speed
    LibrarySort.TYPE -> Icons.Outlined.VideoFile
  }

// Same order as the reference layout: two rows of five.
private val SortOrderInDialog =
  listOf(
    LibrarySort.NAME,
    LibrarySort.RECENT,
    LibrarySort.PLAYED_TIME,
    LibrarySort.STATUS,
    LibrarySort.DURATION,
    LibrarySort.SIZE,
    LibrarySort.RESOLUTION,
    LibrarySort.PATH,
    LibrarySort.FRAME_RATE,
    LibrarySort.TYPE,
  )

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ViewOptionsDialog(
  initial: ViewOptions,
  onApply: (ViewOptions) -> Unit,
  onDismiss: () -> Unit,
) {
  var draft by remember { mutableStateOf(initial) }
  var fieldsOpen by remember { mutableStateOf(true) }
  var advancedOpen by remember { mutableStateOf(true) }
  val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
  // Choices apply when the sheet closes (X or swipe down).
  val close = { onApply(draft) }

  androidx.compose.material3.ModalBottomSheet(
    onDismissRequest = close,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
  ) {
    Column(
      modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("View Options", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        androidx.compose.material3.IconButton(onClick = close) {
          Icon(Icons.Default.Close, contentDescription = "Close")
        }
      }

      CapsLabel("VIEW MODE")
      TwoUp(
        "Folders", Icons.Outlined.FolderOpen, draft.viewMode != ListViewMode.FILES,
        "Files", Icons.Outlined.VideoFile, draft.viewMode == ListViewMode.FILES,
        onLeft = { draft = draft.copy(viewMode = ListViewMode.ALL_FOLDERS) },
        onRight = { draft = draft.copy(viewMode = ListViewMode.FILES) },
      )

      CapsLabel("LAYOUT")
      TwoUp(
        "List", Icons.AutoMirrored.Filled.ViewList, !draft.isGrid,
        "Grid", Icons.Outlined.GridView, draft.isGrid,
        onLeft = { draft = draft.copy(isGrid = false) },
        onRight = { draft = draft.copy(isGrid = true) },
      )

      val (lowLabel, highLabel) = draft.sort.directionLabels()
      Row(verticalAlignment = Alignment.CenterVertically) {
        CapsLabel("SORT BY", Modifier.weight(1f))
        Surface(
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { draft = draft.copy(ascending = !draft.ascending) },
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              if (draft.ascending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
              null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              if (draft.ascending) lowLabel else highLabel,
              color = MaterialTheme.colorScheme.primary,
              style = MaterialTheme.typography.titleSmall,
            )
          }
        }
      }
      SortGrid.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          pair.forEach { option ->
            PillChoice(
              label = option.label,
              selected = draft.sort == option,
              modifier = Modifier.weight(1f),
            ) {
              draft = draft.copy(sort = option, ascending = option.defaultAscending())
            }
          }
        }
      }

      Divider()
      SectionHeader("Fields", fieldsOpen) { fieldsOpen = !fieldsOpen }
      if (fieldsOpen) {
        CheckGrid(
          listOf(
            Triple("Length", draft.showLength) { v: Boolean -> draft = draft.copy(showLength = v) },
            Triple("Resolution", draft.fieldResolution) { v: Boolean -> draft = draft.copy(fieldResolution = v) },
            Triple("Size", draft.fieldSize) { v: Boolean -> draft = draft.copy(fieldSize = v) },
            Triple("Date", draft.fieldDate) { v: Boolean -> draft = draft.copy(fieldDate = v) },
            Triple("Format badge", draft.fieldFormat) { v: Boolean -> draft = draft.copy(fieldFormat = v) },
            Triple("Thumbnails", draft.fieldThumbnails) { v: Boolean -> draft = draft.copy(fieldThumbnails = v) },
            Triple("NEW tag", draft.fieldNewTag) { v: Boolean -> draft = draft.copy(fieldNewTag = v) },
          )
        )
      }

      Divider()
      SectionHeader("Advanced", advancedOpen) { advancedOpen = !advancedOpen }
      if (advancedOpen) {
        CheckRow("Show hidden folders (.nomedia / dot-prefixed)", draft.showHidden) { draft = draft.copy(showHidden = it) }
        CheckRow("Recognize .nomedia", draft.recognizeNoMedia) { draft = draft.copy(recognizeNoMedia = it) }
      }
    }
  }
}

private val SortGrid =
  listOf(
    LibrarySort.NAME, LibrarySort.RECENT,
    LibrarySort.PLAYED_TIME, LibrarySort.STATUS,
    LibrarySort.DURATION, LibrarySort.SIZE,
    LibrarySort.RESOLUTION, LibrarySort.PATH,
    LibrarySort.FRAME_RATE, LibrarySort.TYPE,
  )

@Composable
private fun CapsLabel(text: String, modifier: Modifier = Modifier) {
  Text(
    text,
    modifier = modifier,
    style = MaterialTheme.typography.labelMedium,
    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
    letterSpacing = 1.5.sp,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

@Composable
private fun PillChoice(label: String, selected: Boolean, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
  val accent = MaterialTheme.colorScheme.primary
  val shape = RoundedCornerShape(16.dp)
  Row(
    modifier =
      modifier
        .clip(shape)
        .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
        .border(if (selected) 1.5.dp else 1.dp, if (selected) accent else MaterialTheme.colorScheme.outlineVariant, shape)
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 9.dp),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      Icon(icon, null, tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
    }
    Text(
      label,
      style = MaterialTheme.typography.bodyMedium,
      color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
    )
  }
}

@Composable
private fun TwoUp(
  leftLabel: String, leftIcon: ImageVector, leftSelected: Boolean,
  rightLabel: String, rightIcon: ImageVector, rightSelected: Boolean,
  onLeft: () -> Unit, onRight: () -> Unit,
) {
  Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
    PillChoice(leftLabel, leftSelected, Modifier.weight(1f), leftIcon, onLeft)
    PillChoice(rightLabel, rightSelected, Modifier.weight(1f), rightIcon, onRight)
  }
}

@Composable
private fun CheckGrid(items: List<Triple<String, Boolean, (Boolean) -> Unit>>) {
  items.chunked(2).forEach { pair ->
    Row(modifier = Modifier.fillMaxWidth()) {
      pair.forEach { (label, checked, onChange) ->
        Box(modifier = Modifier.weight(1f)) { CheckRow(label, checked, onChange) }
      }
      if (pair.size == 1) Spacer(Modifier.weight(1f))
    }
  }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    androidx.compose.material3.Checkbox(checked = checked, onCheckedChange = null)
    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
  }
}

@Composable
private fun Divider() {
  androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun SectionHeader(title: String, open: Boolean, onToggle: () -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
  }
}
