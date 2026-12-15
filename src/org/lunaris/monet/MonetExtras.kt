/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package org.lunaris.monet

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.systemui.monet.MonetSettings
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun MonetPreviewActions(
    preview: PalettePreview?,
    busy: Boolean,
    onApply: () -> Unit,
    onDiscard: () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val reduced = isReducedMotion()
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 3.dp,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                preview?.let { PaletteDisc(it, Modifier.size(26.dp)) }
                Text(
                    stringResource(R.string.preview_pending),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onDiscard,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.discard))
                }
                Button(
                    onClick = onApply,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    AnimatedContent(
                        targetState = busy,
                        transitionSpec = {
                            if (reduced) fadeIn(snap()) togetherWith fadeOut(snap())
                            else
                                (fadeIn(motion.fastEffectsSpec()) +
                                    scaleIn(motion.fastSpatialSpec(), initialScale = 0.7f)) togetherWith
                                    (fadeOut(motion.fastEffectsSpec()) +
                                        scaleOut(motion.fastSpatialSpec(), targetScale = 0.7f))
                        },
                        label = "apply busy",
                    ) { isBusy ->
                        if (isBusy) {
                            CircularProgressIndicator(
                                Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = LocalContentColor.current,
                            )
                        } else {
                            Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.apply))
                }
            }
        }
    }
}

@Composable
fun MonetExtras(
    snapshot: MonetSnapshot,
    enabled: Boolean,
    hasChanges: Boolean,
    showPreview: Boolean,
    pendingImport: MonetBackup?,
    viewModel: MonetViewModel,
    listState: LazyListState,
    bottomPadding: Dp,
    onColor: () -> Unit,
    onSave: () -> Unit,
) {
    val settings = snapshot.settings
    val night = isSystemInDarkTheme()
    val motion = MaterialTheme.motionScheme
    val reduced = isReducedMotion()
    var editDark by rememberSaveable { mutableStateOf(night) }
    var inspector by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var actionId by rememberSaveable { mutableStateOf<String?>(null) }
    var replace by rememberSaveable { mutableStateOf(false) }
    var exportId by rememberSaveable { mutableStateOf<String?>(null) }
    val export =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri != null) viewModel.export(uri, exportId)
        }
    val importDocument =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.readBackup(uri)
        }
    fun exportLook(id: String?) {
        exportId = id
        try {
            export.launch(if (id == null) "Lunaris-Monet.json" else "Lunaris-Look.json")
        } catch (_: ActivityNotFoundException) {
            viewModel.filePickerUnavailable()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        item("intro") {
            MonetIntro(
                stringResource(R.string.extras_title),
                stringResource(R.string.extras_summary),
            )
        }
        item("quick_colors") {
            MonetGroup(
                stringResource(R.string.quick_colors),
                stringResource(R.string.quick_colors_summary),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickColors.forEach { color ->
                        MonetColorSwatchButton(
                            color = color,
                            selected = settings.seedColor == color,
                            contentDescription =
                                stringResource(R.string.sampled_color, colorHex(color)),
                            onClick = { viewModel.seed(color, secondary = false) },
                            enabled = enabled,
                            swatchSize = 32.dp,
                        )
                    }
                }
                FilledTonalButton(
                    onClick = viewModel::randomColor,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Icon(Icons.Rounded.Shuffle, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.surprise_color))
                }
            }
        }
        item("tertiary") {
            MonetGroup(stringResource(R.string.tertiary_seed)) {
                MonetSwitch(
                    stringResource(R.string.tertiary_enabled),
                    stringResource(R.string.tertiary_summary),
                    settings.tertiarySeed != null,
                    enabled,
                    viewModel::tertiary,
                )
                MonetReveal(settings.tertiarySeed != null) {
                    ColorRow(
                        stringResource(R.string.tertiary_seed),
                        settings.tertiarySeed ?: 0xff6750a4.toInt(),
                        enabled,
                        onColor,
                    )
                }
            }
        }
        item("saturation") {
            MonetGroup(
                stringResource(R.string.saturation),
                stringResource(R.string.saturation_summary),
            ) {
                MonetSwitch(
                    stringResource(R.string.mode_saturation),
                    stringResource(R.string.mode_saturation_summary),
                    settings.modeSaturation,
                    enabled,
                ) {
                    viewModel.setValue(MonetSettings.MODE_SATURATION, it)
                }
                MonetReveal(settings.modeSaturation) {
                    MonetModeToggle(editDark, { editDark = it }, enabled)
                }
                val keys =
                    if (settings.modeSaturation) {
                        if (editDark) MonetSettings.DARK_SATURATION
                        else MonetSettings.LIGHT_SATURATION
                    } else
                        arrayOf(
                            MonetSettings.ACCENT_SATURATION,
                            MonetSettings.BACKGROUND_SATURATION,
                        )
                MonetSlider(
                    stringResource(R.string.accent_saturation),
                    settings.saturation(false, editDark).toInt(),
                    0..200,
                    enabled,
                    defaultValue = 100,
                    onPreview = { viewModel.previewValue(keys[0], it) },
                ) {
                    viewModel.setValue(keys[0], it)
                }
                MonetSlider(
                    stringResource(R.string.background_saturation),
                    settings.saturation(true, editDark).toInt(),
                    0..200,
                    enabled,
                    defaultValue = 100,
                    onPreview = { viewModel.previewValue(keys[1], it) },
                ) {
                    viewModel.setValue(keys[1], it)
                }
            }
        }
        item("neutral_text") {
            MonetGroup(stringResource(R.string.text_colors)) {
                MonetSwitch(
                    stringResource(R.string.neutral_text),
                    stringResource(R.string.neutral_text_summary),
                    settings.neutralText,
                    enabled,
                ) {
                    viewModel.setValue(MonetSettings.NEUTRAL_TEXT, it)
                }
            }
        }
        if (showPreview) {
            item("preview") { MonetPreview(snapshot.light, snapshot.dark, night) }
        }
        item("inspector") {
            MonetGroup(
                stringResource(R.string.palette_inspector),
                stringResource(R.string.palette_inspector_summary),
            ) {
                FilledTonalButton(
                    onClick = { inspector = true },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Icon(Icons.Rounded.Palette, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.browse_palette))
                }
            }
        }
        item("saved_header") {
            Column(
                Modifier.padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.saved_presets),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                Text(
                    stringResource(R.string.saved_extras_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (snapshot.saved.isEmpty())
                    Text(
                        stringResource(R.string.presets_empty),
                        style = MaterialTheme.typography.bodyMedium,
                    )
            }
        }
        items(snapshot.saved, key = { "look_${it.id}" }) { look ->
            SavedLookCard(
                look = look,
                snapshot = snapshot,
                enabled = enabled,
                modifier =
                    if (reduced) Modifier
                    else
                        Modifier.animateItem(
                            fadeInSpec = motion.defaultEffectsSpec(),
                            placementSpec = motion.defaultSpatialSpec(),
                            fadeOutSpec = motion.fastEffectsSpec(),
                        ),
                onApply = { viewModel.restore(look) },
                onEdit = { editingId = look.id },
                onReplace = {
                    actionId = look.id
                    replace = true
                },
                onDelete = {
                    actionId = look.id
                    replace = false
                },
                onExport = { exportLook(look.id) },
                onMove = { viewModel.move(look.id, it) },
            )
        }
        item("save") {
            OutlinedButton(
                onClick = onSave,
                enabled = enabled && snapshot.saved.size < 20,
                modifier = Modifier.fillMaxWidth(),
                shapes = ButtonDefaults.shapes(),
            ) {
                Icon(Icons.Rounded.BookmarkAdd, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.save_preset))
            }
        }
        item("backup") {
            MonetGroup(
                stringResource(R.string.backup_title),
                stringResource(R.string.backup_summary),
            ) {
                MonetReveal(hasChanges) {
                    Text(
                        stringResource(R.string.backup_preview_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                FilledTonalButton(
                    onClick = { exportLook(null) },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(R.string.export_backup))
                }
                OutlinedButton(
                    onClick = {
                        try {
                            importDocument.launch(
                                arrayOf(
                                    "application/json",
                                    "text/plain",
                                    "application/octet-stream",
                                )
                            )
                        } catch (_: ActivityNotFoundException) {
                            viewModel.filePickerUnavailable()
                        }
                    },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(R.string.import_backup))
                }
            }
        }
    }
    if (inspector) MonetPaletteInspector(snapshot) { inspector = false }
    snapshot.saved
        .find { it.id == editingId }
        ?.let { look ->
            EditLookDialog(look, onDismiss = { editingId = null }) { name, description ->
                editingId = null
                viewModel.rename(look.id, name, description)
            }
        }
    snapshot.saved
        .find { it.id == actionId }
        ?.let { look ->
            AlertDialog(
                onDismissRequest = { actionId = null },
                icon =
                    if (!replace) {
                        { Icon(Icons.Rounded.DeleteOutline, null) }
                    } else null,
                title = {
                    Text(
                        stringResource(
                            if (replace) R.string.replace_look else R.string.delete_preset,
                            look.name,
                        )
                    )
                },
                text = {
                    Text(
                        stringResource(
                            if (replace) R.string.replace_look_summary
                            else R.string.delete_look_summary
                        )
                    )
                },
                confirmButton = {
                    Button(
                        shapes = ButtonDefaults.shapes(),
                        colors =
                            if (replace) ButtonDefaults.buttonColors()
                            else
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                ),
                        enabled = enabled,
                        onClick = {
                            actionId = null
                            if (replace) viewModel.replace(look.id) else viewModel.delete(look.id)
                        },
                    ) {
                        Text(stringResource(if (replace) R.string.update else R.string.delete))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { actionId = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }
    pendingImport?.let { backup ->
        AlertDialog(
            onDismissRequest = viewModel::dismissImport,
            title = { Text(stringResource(R.string.import_backup)) },
            text = { Text(stringResource(R.string.import_summary, backup.looks.size)) },
            confirmButton = {
                Button(
                    shapes = ButtonDefaults.shapes(),
                    onClick = viewModel::importBackup,
                    enabled = enabled,
                ) {
                    Text(stringResource(R.string.import_action))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissImport) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun MonetModeToggle(dark: Boolean, onSelect: (Boolean) -> Unit, enabled: Boolean = true) {
    MonetSegmentedToggle(
        options = listOf(stringResource(R.string.light), stringResource(R.string.dark)),
        selectedIndex = if (dark) 1 else 0,
        onSelect = { onSelect(it == 1) },
        enabled = enabled,
    )
}

@Composable
private fun SavedLookCard(
    look: SavedLook,
    snapshot: MonetSnapshot,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onApply: () -> Unit,
    onEdit: () -> Unit,
    onReplace: () -> Unit,
    onDelete: () -> Unit,
    onExport: () -> Unit,
    onMove: (Int) -> Unit,
) {
    val night = isSystemInDarkTheme()
    val reduced = isReducedMotion()
    val preview by
        produceState<PalettePreview?>(
            null,
            look.settings,
            snapshot.homeColors,
            snapshot.lockColors,
            night,
            snapshot.systemContrast,
        ) {
            value =
                withContext(Dispatchers.Default) {
                    runCatching { MonetRepository.savedPreview(look, snapshot, night) }.getOrNull()
                }
        }
    val selected =
        remember(look.settings, snapshot.json) {
            MonetConfig.difference(JSONObject(snapshot.json), JSONObject(look.settings)).isEmpty()
        }
    var menu by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by
        animateDpAsState(
            if (pressed) 18.dp else if (selected) 28.dp else 22.dp,
            if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "saved look corner",
        )
    val container by
        animateColorAsState(
            if (selected) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.motionScheme.defaultEffectsSpec(),
            label = "saved look container",
        )
    val selectedText = stringResource(R.string.selected)
    Surface(
        onClick = onApply,
        enabled = enabled,
        interactionSource = interaction,
        modifier =
            modifier
                .monetPress(interaction, scaleDown = 0.98f)
                .semantics { if (selected) stateDescription = selectedText },
        shape = RoundedCornerShape(corner),
        color = container,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            preview?.let { PaletteDisc(it, Modifier.size(56.dp), selected) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    look.name,
                    style =
                        if (selected) MaterialTheme.typography.titleMediumEmphasized
                        else MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (look.description.isNotBlank())
                    Text(
                        look.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
            }
            Box {
                IconButton(
                    shapes = IconButtonDefaults.shapes(),
                    onClick = { menu = true },
                    enabled = enabled,
                ) {
                    Icon(Icons.Rounded.MoreVert, stringResource(R.string.look_options, look.name))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.edit_details)) },
                        onClick = {
                            menu = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.update_from_preview)) },
                        onClick = {
                            menu = false
                            onReplace()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.export_look)) },
                        onClick = {
                            menu = false
                            onExport()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.move_up)) },
                        enabled = snapshot.saved.firstOrNull()?.id != look.id,
                        onClick = {
                            menu = false
                            onMove(-1)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.move_down)) },
                        enabled = snapshot.saved.lastOrNull()?.id != look.id,
                        onClick = {
                            menu = false
                            onMove(1)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete)) },
                        onClick = {
                            menu = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EditLookDialog(
    look: SavedLook,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by rememberSaveable(look.id) { mutableStateOf(look.name) }
    var description by rememberSaveable(look.id) { mutableStateOf(look.description) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_details)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    name,
                    { name = it.take(40) },
                    label = { Text(stringResource(R.string.preset_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                )
                OutlinedTextField(
                    description,
                    { description = it.take(160) },
                    label = { Text(stringResource(R.string.description)) },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                )
            }
        },
        confirmButton = {
            Button(
                shapes = ButtonDefaults.shapes(),
                onClick = { onSave(name, description) },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun MonetPaletteInspector(snapshot: MonetSnapshot, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val reduced = isReducedMotion()
    val night = isSystemInDarkTheme()
    var dark by rememberSaveable { mutableStateOf(night) }
    var shades by rememberSaveable { mutableStateOf(true) }
    var search by rememberSaveable { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    var copiedName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(copiedName) {
        if (copiedName != null) {
            delay(1500)
            copiedName = null
        }
    }
    val entries by
        produceState<List<PaletteEntry>?>(
            null,
            snapshot.json,
            snapshot.seed,
            snapshot.systemContrast,
        ) {
            failed = false
            val result =
                withContext(Dispatchers.Default) {
                    runCatching { MonetRepository.inspect(snapshot).distinctBy { it.name } }
                }
            value = result.getOrNull()
            failed = result.isFailure
        }
    val filtered =
        remember(entries, shades, search) {
            val query = search.trim()
            entries.orEmpty().filter {
                it.shades == shades &&
                    (query.isEmpty() || it.name.replace('_', ' ').contains(query, true))
            }
        }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier =
                Modifier.padding(16.dp).widthIn(max = 620.dp).fillMaxWidth().heightIn(max = 720.dp),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.palette_inspector),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(R.string.palette_copy_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MonetModeToggle(dark, { dark = it })
                MonetSegmentedToggle(
                    options =
                        listOf(
                            stringResource(R.string.palette_shades),
                            stringResource(R.string.color_roles),
                        ),
                    selectedIndex = if (shades) 0 else 1,
                    onSelect = { shades = it == 0 },
                )
                OutlinedTextField(
                    search,
                    { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text(stringResource(R.string.search_colors)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = {
                        AnimatedVisibility(
                            visible = search.isNotEmpty(),
                            enter =
                                if (reduced) fadeIn(snap())
                                else
                                    fadeIn(motion.fastEffectsSpec()) +
                                        scaleIn(motion.fastSpatialSpec(), initialScale = 0.7f),
                            exit =
                                if (reduced) fadeOut(snap())
                                else
                                    fadeOut(motion.fastEffectsSpec()) +
                                        scaleOut(motion.fastSpatialSpec(), targetScale = 0.7f),
                        ) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Rounded.Close, stringResource(R.string.clear_search))
                            }
                        }
                    },
                )
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (entries == null)
                        item {
                            if (failed) Text(stringResource(R.string.preview_failed))
                            else
                                Box(
                                    Modifier.fillMaxWidth().height(120.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    LoadingIndicator(Modifier.size(48.dp))
                                }
                        }
                    if (entries != null && filtered.isEmpty())
                        item {
                            Text(
                                stringResource(R.string.no_matching_colors),
                                Modifier.padding(vertical = 12.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    itemsIndexed(filtered, key = { _, entry -> entry.name }) { index, entry ->
                        val color = if (dark) entry.dark else entry.light
                        val animatedSwatch = animatedPaletteColor(color)
                        val copied = copiedName == entry.name
                        Surface(
                            onClick = {
                                context
                                    .getSystemService(ClipboardManager::class.java)
                                    ?.setPrimaryClip(
                                        ClipData.newPlainText(entry.name, "#${colorHex(color)}")
                                    )
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                copiedName = entry.name
                            },
                            shape = segmentedShape(index, filtered.size, outer = 20.dp, inner = 6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    color = animatedSwatch,
                                    shape = CircleShape,
                                    border =
                                        BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(
                                                alpha = 0.5f
                                            ),
                                        ),
                                    modifier = Modifier.size(36.dp),
                                ) {}
                                val displayName = remember(entry.name) { entry.name.replace('_', ' ') }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Text(
                                        "#${colorHex(color)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                AnimatedContent(
                                    targetState = copied,
                                    transitionSpec = {
                                        if (reduced) fadeIn(snap()) togetherWith fadeOut(snap())
                                        else
                                            (fadeIn(motion.fastEffectsSpec()) +
                                                scaleIn(
                                                    motion.fastSpatialSpec(),
                                                    initialScale = 0.6f,
                                                )) togetherWith
                                                (fadeOut(motion.fastEffectsSpec()) +
                                                    scaleOut(
                                                        motion.fastSpatialSpec(),
                                                        targetScale = 0.6f,
                                                    ))
                                    },
                                    label = "copy status",
                                ) { isCopied ->
                                    if (isCopied) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            stringResource(R.string.color_copied),
                                            Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    } else {
                                        Icon(
                                            Icons.Rounded.ContentCopy,
                                            stringResource(R.string.copy_color),
                                            Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.close))
                }
            }
        }
    }
}

private val QuickColors =
    intArrayOf(
        0xff6750a4.toInt(),
        0xff1976d2.toInt(),
        0xff008577.toInt(),
        0xff388e3c.toInt(),
        0xffef6c00.toInt(),
        0xffc62828.toInt(),
        0xffad1457.toInt(),
        0xff546e7a.toInt(),
    )

private fun colorHex(color: Int): String = String.format(Locale.ROOT, "%06X", color and 0xffffff)
