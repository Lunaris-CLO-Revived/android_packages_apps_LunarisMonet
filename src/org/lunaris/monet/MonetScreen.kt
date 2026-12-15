/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package org.lunaris.monet

import android.content.theming.ThemeStyle
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.systemui.monet.MonetSettings
import java.util.Locale

@Composable
fun MonetScreen(viewModel: MonetViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var leavePreview by remember { mutableStateOf(false) }
    var reset by rememberSaveable { mutableStateOf(false) }
    var save by rememberSaveable { mutableStateOf(false) }
    var picker by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteLookId by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val message = state.message?.let { stringResource(it) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val motion = MaterialTheme.motionScheme
    val reduced = isReducedMotion()
    val night = isSystemInDarkTheme()
    val homeList = rememberLazyListState()
    val advancedList = rememberLazyListState()
    val extrasList = rememberLazyListState()
    val tabState = rememberSaveableStateHolder()
    val layoutDirection = LocalLayoutDirection.current
    val activeList =
        when (tab) {
            1 -> advancedList
            2 -> extrasList
            else -> homeList
        }
    val scrolled by remember(activeList) { derivedStateOf { activeList.canScrollBackward } }
    val topBarColor by
        animateColorAsState(
            if (scrolled) MaterialTheme.colorScheme.surfaceContainerLow
            else MaterialTheme.colorScheme.surface,
            motion.fastEffectsSpec(),
            label = "top bar container",
        )
    val livePreview = state.snapshot?.let { if (night) it.dark else it.light }
    val badgeBg by
        animateColorAsState(
            if (state.hasChanges && livePreview != null) Color(livePreview.primaryContainer)
            else MaterialTheme.colorScheme.primaryContainer,
            motion.defaultEffectsSpec(),
            label = "app badge bg",
        )
    val badgeFg by
        animateColorAsState(
            if (state.hasChanges && livePreview != null) Color(livePreview.onPrimaryContainer)
            else MaterialTheme.colorScheme.onPrimaryContainer,
            motion.defaultEffectsSpec(),
            label = "app badge fg",
        )
    val surfaceColor = MaterialTheme.colorScheme.surface
    BackHandler(tab != 0) { tab = 0 }
    BackHandler(tab == 0 && state.hasChanges && picker == null) { leavePreview = true }
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            viewModel.clearMessage()
        }
    }
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Scaffold(
        containerColor = surfaceColor,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Surface(color = topBarColor) {
                BoxWithConstraints(
                    Modifier.fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.statusBars
                                .union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        )
                ) {
                    val wideBar = maxWidth >= 840.dp
                    Row(
                        Modifier.widthIn(max = if (wideBar) 1200.dp else 840.dp)
                            .fillMaxWidth()
                            .align(Alignment.Center)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(38.dp)
                                .clip(MaterialShapes.Cookie9Sided.toShape())
                                .background(badgeBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Palette,
                                null,
                                Modifier.size(20.dp),
                                tint = badgeFg,
                            )
                        }
                        Text(
                            stringResource(R.string.app_name),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLargeEmphasized,
                        )
                        IconButton(
                            shapes = IconButtonDefaults.shapes(),
                            onClick = { save = true },
                            enabled = state.snapshot != null && !state.busy,
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, stringResource(R.string.save_preset))
                        }
                        FilledTonalIconButton(
                            shapes = IconButtonDefaults.shapes(),
                            onClick = { reset = true },
                            enabled = state.snapshot != null && !state.busy,
                        ) {
                            Icon(Icons.Rounded.RestartAlt, stringResource(R.string.reset))
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (!WindowInsets.isImeVisible) {
                Box(
                    Modifier.fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    surfaceColor.copy(alpha = 0f),
                                    surfaceColor.copy(alpha = 0.88f),
                                    surfaceColor,
                                )
                            )
                        )
                ) {
                    Column(
                        Modifier.fillMaxWidth()
                            .windowInsetsPadding(
                                WindowInsets.navigationBars
                                    .union(WindowInsets.displayCutout)
                                    .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                            )
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnimatedVisibility(
                            visible = state.hasChanges,
                            enter =
                                if (reduced) fadeIn(snap())
                                else
                                    fadeIn(motion.defaultEffectsSpec()) +
                                        slideInVertically(motion.defaultSpatialSpec()) { it / 2 } +
                                        expandVertically(motion.defaultSpatialSpec()),
                            exit =
                                if (reduced) fadeOut(snap())
                                else
                                    fadeOut(motion.fastEffectsSpec()) +
                                        slideOutVertically(motion.fastSpatialSpec()) { it / 2 } +
                                        shrinkVertically(motion.fastSpatialSpec()),
                        ) {
                            MonetPreviewActions(
                                preview = livePreview,
                                busy = state.busy,
                                onApply = viewModel::apply,
                                onDiscard = viewModel::discard,
                            )
                        }
                        MonetToolbar(tab, onSelect = { tab = it })
                    }
                }
            }
        },
    ) { padding ->
        val contentPadding =
            PaddingValues(
                start = padding.calculateStartPadding(layoutDirection),
                top = padding.calculateTopPadding(),
                end = padding.calculateEndPadding(layoutDirection),
            )
        val bottomPadding = padding.calculateBottomPadding() + 24.dp
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(contentPadding).consumeWindowInsets(padding)
        ) {
            val wideLayout = maxWidth >= 840.dp
            Column(
                Modifier.widthIn(max = if (wideLayout) 1200.dp else 840.dp)
                    .fillMaxSize()
                    .align(Alignment.TopCenter)
            ) {
                val snapshot = state.snapshot
                if (snapshot == null) {
                    Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (!state.loadFailed) {
                            LoadingIndicator(Modifier.size(56.dp))
                            Text(
                                stringResource(R.string.loading),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                stringResource(R.string.load_failed),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Button(
                                shapes = ButtonDefaults.shapes(),
                                onClick = viewModel::refresh,
                            ) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                } else {
                    val tabContent: @Composable (Modifier) -> Unit = { paneModifier ->
                        AnimatedContent(
                            targetState = tab,
                            modifier = paneModifier,
                            transitionSpec = {
                                if (reduced) {
                                    fadeIn(snap()) togetherWith fadeOut(snap())
                                } else {
                                    val direction = if (targetState > initialState) 1 else -1
                                    (fadeIn(motion.defaultEffectsSpec()) +
                                        slideInHorizontally(motion.defaultSpatialSpec()) {
                                            direction * it / 8
                                        }) togetherWith
                                        (fadeOut(motion.fastEffectsSpec()) +
                                            slideOutHorizontally(motion.fastSpatialSpec()) {
                                                -direction * it / 8
                                            })
                                }
                            },
                            label = "Monet section",
                        ) { selectedTab ->
                            tabState.SaveableStateProvider(selectedTab) {
                                if (selectedTab == 2)
                                    MonetExtras(
                                        snapshot = snapshot,
                                        enabled = !state.busy,
                                        hasChanges = state.hasChanges,
                                        showPreview = !wideLayout,
                                        pendingImport = state.pendingImport,
                                        viewModel = viewModel,
                                        listState = extrasList,
                                        bottomPadding = bottomPadding,
                                        onColor = { picker = "tertiary" },
                                        onSave = { save = true },
                                    )
                                else if (selectedTab == 1)
                                    MonetAdvanced(
                                        snapshot = snapshot,
                                        enabled = !state.busy,
                                        showPreview = !wideLayout,
                                        viewModel = viewModel,
                                        listState = advancedList,
                                        bottomPadding = bottomPadding,
                                        onColor = { picker = "secondary" },
                                    )
                                else
                                    MonetHome(
                                        snapshot = snapshot,
                                        enabled = !state.busy,
                                        showPreview = !wideLayout,
                                        viewModel = viewModel,
                                        listState = homeList,
                                        bottomPadding = bottomPadding,
                                        onColor = { picker = "primary" },
                                        onSave = { save = true },
                                        onDeleteLook = { deleteLookId = it },
                                    )
                            }
                        }
                    }
                    if (wideLayout) {
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            tabContent(Modifier.weight(1.15f).fillMaxHeight())
                            Column(
                                Modifier.weight(0.85f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(
                                        top = 12.dp,
                                        end = 16.dp,
                                        bottom = bottomPadding,
                                    )
                            ) {
                                MonetPreview(snapshot.light, snapshot.dark, night)
                            }
                        }
                    } else {
                        tabContent(Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
    if (leavePreview)
        AlertDialog(
            onDismissRequest = { leavePreview = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_summary)) },
            confirmButton = {
                Button(
                    shapes = ButtonDefaults.shapes(),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                    onClick = {
                        leavePreview = false
                        viewModel.discard()
                    },
                ) {
                    Text(stringResource(R.string.discard))
                }
            },
            dismissButton = {
                TextButton(onClick = { leavePreview = false }) {
                    Text(stringResource(R.string.keep_editing))
                }
            },
        )
    if (reset)
        AlertDialog(
            onDismissRequest = { reset = false },
            icon = { Icon(Icons.Rounded.RestartAlt, null) },
            title = { Text(stringResource(R.string.reset_title)) },
            text = { Text(stringResource(R.string.reset_message)) },
            confirmButton = {
                Button(
                    shapes = ButtonDefaults.shapes(),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                    onClick = {
                        reset = false
                        viewModel.reset()
                    },
                ) {
                    Text(stringResource(R.string.reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { reset = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    state.snapshot?.saved
        ?.find { it.id == deleteLookId }
        ?.let { look ->
            AlertDialog(
                onDismissRequest = { deleteLookId = null },
                icon = { Icon(Icons.Rounded.DeleteOutline, null) },
                title = { Text(stringResource(R.string.delete_preset, look.name)) },
                text = { Text(stringResource(R.string.delete_look_summary)) },
                confirmButton = {
                    Button(
                        shapes = ButtonDefaults.shapes(),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                        enabled = !state.busy,
                        onClick = {
                            deleteLookId = null
                            viewModel.delete(look.id)
                        },
                    ) {
                        Text(stringResource(R.string.delete))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deleteLookId = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }
    if (save)
        SaveLookDialog(state.snapshot?.saved?.size ?: 0, onDismiss = { save = false }) { name ->
            save = false
            viewModel.save(name)
        }
    picker?.let { target ->
        val snapshot = state.snapshot
        if (snapshot != null)
            MonetColorPicker(
                initialColor =
                    if (target == "tertiary") snapshot.settings.tertiarySeed ?: 0xff6750a4.toInt()
                    else if (target == "secondary")
                        snapshot.settings.secondarySeed ?: 0xffff5500.toInt()
                    else snapshot.seed,
                viewModel = viewModel,
                onDismiss = { picker = null },
                onApply = { color ->
                    picker = null
                    if (target == "tertiary") viewModel.tertiarySeed(color)
                    else viewModel.seed(color, target == "secondary")
                },
            )
    }
}

@Composable
internal fun MonetIntro(title: String, summary: String) {
    Column(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.displayMediumEmphasized,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MonetHome(
    snapshot: MonetSnapshot,
    enabled: Boolean,
    showPreview: Boolean,
    viewModel: MonetViewModel,
    listState: LazyListState,
    bottomPadding: Dp,
    onColor: () -> Unit,
    onSave: () -> Unit,
    onDeleteLook: (String) -> Unit,
) {
    val settings = snapshot.settings
    val night = isSystemInDarkTheme()
    val reduced = isReducedMotion()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        item("intro") {
            MonetIntro(
                stringResource(R.string.hero_title),
                stringResource(R.string.hero_summary),
            )
        }
        item("wallpaper") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.wallpaper_palettes),
                    Modifier.padding(horizontal = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                Text(
                    stringResource(R.string.wallpaper_palettes_summary),
                    Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (snapshot.choices.isEmpty())
                    Text(
                        stringResource(R.string.wallpaper_missing),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                else
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.selectableGroup(),
                    ) {
                        items(snapshot.choices, key = { it.palette.index }) { choice ->
                            val palette = choice.palette
                            val selected =
                                settings.source != MonetSettings.PRESET &&
                                    settings.paletteIndex == palette.index &&
                                    settings.style == palette.style &&
                                    settings.seedColor == null &&
                                    !settings.fidelity
                            val description =
                                stringResource(
                                    R.string.palette_number,
                                    palette.index + 1,
                                    stringResource(styleName(palette.style)),
                                )
                            val selectedText = stringResource(R.string.selected)
                            val interaction = remember { MutableInteractionSource() }
                            val pressed by interaction.collectIsPressedAsState()
                            val haptic = LocalHapticFeedback.current
                            val corner by
                                animateDpAsState(
                                    if (pressed) 18.dp else if (selected) 32.dp else 24.dp,
                                    if (reduced) snap()
                                    else MaterialTheme.motionScheme.fastSpatialSpec(),
                                    label = "palette corner",
                                )
                            val container by
                                animateColorAsState(
                                    if (selected) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.motionScheme.defaultEffectsSpec(),
                                    label = "palette container",
                                )
                            Surface(
                                modifier = Modifier.monetPress(interaction),
                                shape = RoundedCornerShape(corner),
                                color = container,
                            ) {
                                Column(
                                    Modifier.width(88.dp)
                                        .clip(RoundedCornerShape(corner))
                                        .selectable(
                                            selected,
                                            interactionSource = interaction,
                                            indication = ripple(),
                                            enabled = enabled,
                                            role = Role.RadioButton,
                                            onClick = {
                                                haptic.performHapticFeedback(
                                                    HapticFeedbackType.SegmentTick
                                                )
                                                viewModel.palette(palette)
                                            },
                                        )
                                        .semantics {
                                            contentDescription = description
                                            if (selected) stateDescription = selectedText
                                        }
                                        .padding(horizontal = 10.dp, vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    PaletteDisc(
                                        if (night) choice.dark else choice.light,
                                        Modifier.size(68.dp),
                                        selected,
                                    )
                                    Text(
                                        stringResource(styleName(palette.style)),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
            }
        }
        item("everyday") {
            MonetGroup(stringResource(R.string.everyday_colors)) {
                MonetSwitch(
                    stringResource(R.string.use_wallpaper),
                    stringResource(R.string.use_wallpaper_summary),
                    settings.source != MonetSettings.PRESET,
                    enabled,
                    viewModel::useWallpaper,
                )
                MonetReveal(settings.source != MonetSettings.PRESET) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MonetSegmentedToggle(
                            options =
                                listOf(
                                    stringResource(R.string.home_wallpaper),
                                    stringResource(R.string.lock_wallpaper),
                                ),
                            selectedIndex = if (settings.source == MonetSettings.LOCK) 1 else 0,
                            onSelect = {
                                viewModel.source(
                                    if (it == 1) MonetSettings.LOCK else MonetSettings.HOME
                                )
                            },
                            enabled = enabled,
                        )
                        MonetReveal(snapshot.lockFallback) {
                            Text(
                                stringResource(R.string.lock_wallpaper_fallback),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                ColorRow(stringResource(R.string.custom_color), snapshot.seed, enabled, onColor)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    stringResource(R.string.theme_style),
                    style = MaterialTheme.typography.titleMedium,
                )
                MonetReveal(settings.fidelity) {
                    Text(
                        stringResource(R.string.fidelity_style),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    styles.forEach { style ->
                        MonetFilterChip(
                            selected = !settings.fidelity && settings.style == style,
                            onClick = {
                                viewModel.setValue(MonetSettings.STYLE, ThemeStyle.toString(style))
                            },
                            enabled = enabled && !settings.fidelity,
                            label = { Text(stringResource(styleName(style))) },
                        )
                    }
                }
                MonetSwitch(
                    stringResource(R.string.fidelity),
                    stringResource(R.string.fidelity_summary),
                    settings.fidelity,
                    enabled,
                ) {
                    viewModel.setValue(MonetSettings.FIDELITY, it)
                }
                MonetSlider(
                    stringResource(R.string.global_chroma),
                    settings.chroma.toInt(),
                    0..100,
                    enabled,
                    summary = stringResource(R.string.global_chroma_summary),
                    onPreview = { viewModel.previewValue(MonetSettings.CHROMA, it) },
                ) {
                    viewModel.setValue(MonetSettings.CHROMA, it)
                }
            }
        }
        if (showPreview) {
            item("preview") { MonetPreview(snapshot.light, snapshot.dark, night) }
        }
        item("saved") {
            MonetGroup(stringResource(R.string.saved_presets)) {
                if (snapshot.saved.isEmpty())
                    Text(
                        stringResource(R.string.presets_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                snapshot.saved.forEach { look ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FilledTonalButton(
                            shapes = ButtonDefaults.shapes(),
                            onClick = { viewModel.restore(look) },
                            enabled = enabled,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(look.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(
                            shapes = IconButtonDefaults.shapes(),
                            onClick = { onDeleteLook(look.id) },
                            enabled = enabled,
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                stringResource(R.string.delete_preset, look.name),
                            )
                        }
                    }
                }
                OutlinedButton(
                    shapes = ButtonDefaults.shapes(),
                    onClick = onSave,
                    enabled = enabled && snapshot.saved.size < 20,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.save_preset))
                }
            }
        }
        item("footer") {
            Text(
                stringResource(R.string.changes_apply),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MonetAdvanced(
    snapshot: MonetSnapshot,
    enabled: Boolean,
    showPreview: Boolean,
    viewModel: MonetViewModel,
    listState: LazyListState,
    bottomPadding: Dp,
    onColor: () -> Unit,
) {
    val settings = snapshot.settings
    val night = isSystemInDarkTheme()
    val reduced = isReducedMotion()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        item("intro") {
            MonetIntro(
                stringResource(R.string.advanced_title),
                stringResource(R.string.advanced_summary),
            )
        }
        item("secondary") {
            MonetGroup(stringResource(R.string.secondary_color)) {
                MonetSwitch(
                    stringResource(R.string.secondary_seed),
                    stringResource(R.string.secondary_seed_summary),
                    settings.secondarySeed != null,
                    enabled,
                    viewModel::secondary,
                )
                MonetReveal(settings.secondarySeed != null) {
                    ColorRow(
                        stringResource(R.string.secondary_color),
                        settings.secondarySeed ?: 0xffff5500.toInt(),
                        enabled,
                        onColor,
                    )
                }
            }
        }
        item("palettes") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.palette_chroma),
                    Modifier.padding(horizontal = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                )
                Text(
                    stringResource(R.string.palette_chroma_summary),
                    Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PaletteChromaNames.forEachIndexed { index, name ->
                        val inherited = settings.paletteChromaOverride(index) == null
                        val key = MonetSettings.PALETTE_CHROMA[index]
                        Surface(
                            shape =
                                segmentedShape(
                                    index,
                                    PaletteChromaNames.size,
                                    outer = 28.dp,
                                    inner = 6.dp,
                                ),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(
                                Modifier.fillMaxWidth()
                                    .animateContentSize(
                                        if (reduced) snap()
                                        else MaterialTheme.motionScheme.defaultSpatialSpec()
                                    )
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    stringResource(name),
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                )
                                MonetSwitch(
                                    stringResource(R.string.inherit_global),
                                    checked = inherited,
                                    enabled = enabled,
                                ) {
                                    viewModel.setValue(
                                        key,
                                        if (it) null else settings.paletteChroma(index).toInt(),
                                    )
                                }
                                MonetReveal(!inherited) {
                                    MonetSlider(
                                        stringResource(name),
                                        settings.paletteChroma(index).toInt(),
                                        0..100,
                                        enabled,
                                        onPreview = { viewModel.previewValue(key, it) },
                                    ) {
                                        viewModel.setValue(key, it)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item("hue") {
            MonetGroup(stringResource(R.string.hue_lightness)) {
                MonetSlider(
                    stringResource(R.string.hue_rotation),
                    settings.hue.toInt(),
                    -180..180,
                    enabled,
                    unit = R.string.degree_value,
                    summary = stringResource(R.string.hue_rotation_summary),
                    onPreview = { viewModel.previewValue(MonetSettings.HUE, it) },
                ) {
                    viewModel.setValue(MonetSettings.HUE, it)
                }
                Text(
                    stringResource(R.string.lightness_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MonetSlider(
                    stringResource(R.string.lightness_light),
                    settings.toneLight.toInt(),
                    -50..50,
                    enabled,
                    unit = R.string.tone_value,
                    onPreview = { viewModel.previewValue(MonetSettings.TONE_LIGHT, it) },
                ) {
                    viewModel.setValue(MonetSettings.TONE_LIGHT, it)
                }
                MonetSlider(
                    stringResource(R.string.lightness_dark),
                    settings.toneDark.toInt(),
                    -50..50,
                    enabled,
                    unit = R.string.tone_value,
                    onPreview = { viewModel.previewValue(MonetSettings.TONE_DARK, it) },
                ) {
                    viewModel.setValue(MonetSettings.TONE_DARK, it)
                }
            }
        }
        item("contrast") {
            MonetGroup(stringResource(R.string.contrast)) {
                MonetSwitch(
                    stringResource(R.string.system_contrast),
                    stringResource(R.string.system_contrast_summary),
                    settings.contrast == null,
                    enabled,
                ) {
                    viewModel.setValue(
                        MonetSettings.CONTRAST,
                        if (it) null else snapshot.systemContrast,
                    )
                }
                MonetReveal(settings.contrast != null) {
                    MonetSlider(
                        stringResource(R.string.custom_contrast),
                        ((settings.contrast ?: snapshot.systemContrast) * 100).toInt(),
                        -100..100,
                        enabled,
                        onPreview = { viewModel.previewValue(MonetSettings.CONTRAST, it / 100.0) },
                    ) {
                        viewModel.setValue(MonetSettings.CONTRAST, it / 100.0)
                    }
                }
            }
        }
        if (showPreview) {
            item("preview") { MonetPreview(snapshot.light, snapshot.dark, night) }
        }
    }
}

@Composable
internal fun ColorRow(title: String, color: Int, enabled: Boolean, onClick: () -> Unit) {
    val swatch = animatedPaletteColor(color or 0xff000000.toInt())
    OutlinedButton(
        shapes = ButtonDefaults.shapes(shape = RoundedCornerShape(20.dp)),
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
    ) {
        Box(
            Modifier.size(36.dp)
                .clip(CircleShape)
                .background(swatch)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
        )
        Column(Modifier.weight(1f).padding(start = 14.dp), horizontalAlignment = Alignment.Start) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                String.format(Locale.ROOT, "#%06X", color and 0xffffff),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun SaveLookDialog(count: Int, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.BookmarkAdd, null) },
        title = { Text(stringResource(R.string.save_preset)) },
        text = {
            if (count >= 20) Text(stringResource(R.string.preset_limit))
            else
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text(stringResource(R.string.preset_name)) },
                )
        },
        confirmButton = {
            Button(
                shapes = ButtonDefaults.shapes(),
                onClick = { onSave(name.trim()) },
                enabled = name.isNotBlank() && count < 20,
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

private val PaletteChromaNames =
    listOf(
        R.string.primary_chroma,
        R.string.secondary_chroma,
        R.string.tertiary_chroma,
        R.string.neutral_chroma,
        R.string.neutral_variant_chroma,
    )

private val styles =
    listOf(
        ThemeStyle.TONAL_SPOT,
        ThemeStyle.VIBRANT,
        ThemeStyle.EXPRESSIVE,
        ThemeStyle.SPRITZ,
        ThemeStyle.RAINBOW,
        ThemeStyle.FRUIT_SALAD,
        ThemeStyle.MONOCHROMATIC,
    )

private fun styleName(style: Int): Int =
    when (style) {
        ThemeStyle.VIBRANT -> R.string.vibrant
        ThemeStyle.EXPRESSIVE -> R.string.expressive
        ThemeStyle.SPRITZ -> R.string.spritz
        ThemeStyle.RAINBOW -> R.string.rainbow
        ThemeStyle.FRUIT_SALAD -> R.string.fruit_salad
        ThemeStyle.MONOCHROMATIC -> R.string.monochromatic
        else -> R.string.tonal_spot
    }
