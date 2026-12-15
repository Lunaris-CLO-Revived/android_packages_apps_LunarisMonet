/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package org.lunaris.monet

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal fun isReducedMotion(): Boolean = !ValueAnimator.areAnimatorsEnabled()

internal fun segmentedShape(
    index: Int,
    count: Int,
    outer: Dp = 24.dp,
    inner: Dp = 6.dp,
): RoundedCornerShape =
    when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 ->
            RoundedCornerShape(
                topStart = outer,
                topEnd = outer,
                bottomStart = inner,
                bottomEnd = inner,
            )
        index == count - 1 ->
            RoundedCornerShape(
                topStart = inner,
                topEnd = inner,
                bottomStart = outer,
                bottomEnd = outer,
            )
        else -> RoundedCornerShape(inner)
    }

@Composable
fun MonetReveal(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val reduced = isReducedMotion()
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter =
            if (reduced) fadeIn(snap())
            else fadeIn(motion.defaultEffectsSpec()) + expandVertically(motion.defaultSpatialSpec()),
        exit =
            if (reduced) fadeOut(snap())
            else fadeOut(motion.fastEffectsSpec()) + shrinkVertically(motion.fastSpatialSpec()),
        content = content,
    )
}

@Composable
fun Modifier.monetPress(interaction: MutableInteractionSource, scaleDown: Float = 0.96f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val reduced = isReducedMotion()
    val scale by
        animateFloatAsState(
            if (pressed && !reduced) scaleDown else 1f,
            if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "press scale",
        )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun MonetSegmentedToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val reduced = isReducedMotion()
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = selectedIndex == index
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val innerCorner by
                animateDpAsState(
                    if (selected) 24.dp else if (enabled && pressed) 12.dp else 6.dp,
                    if (reduced) snap() else motion.fastSpatialSpec(),
                    label = "segment corner",
                )
            val shape =
                when {
                    options.size <= 1 -> RoundedCornerShape(24.dp)
                    index == 0 ->
                        RoundedCornerShape(
                            topStart = 24.dp,
                            bottomStart = 24.dp,
                            topEnd = innerCorner,
                            bottomEnd = innerCorner,
                        )
                    index == options.lastIndex ->
                        RoundedCornerShape(
                            topStart = innerCorner,
                            bottomStart = innerCorner,
                            topEnd = 24.dp,
                            bottomEnd = 24.dp,
                        )
                    else -> RoundedCornerShape(innerCorner)
                }
            val containerColor by
                animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    motion.fastEffectsSpec(),
                    label = "segment container",
                )
            val contentColor by
                animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    motion.fastEffectsSpec(),
                    label = "segment content",
                )
            Surface(
                modifier =
                    Modifier.weight(1f)
                        .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
                        .monetPress(interaction, scaleDown = 0.97f),
                shape = shape,
                color = containerColor,
                contentColor = contentColor,
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(shape)
                        .selectable(
                            selected = selected,
                            enabled = enabled,
                            interactionSource = interaction,
                            indication = ripple(),
                            role = Role.RadioButton,
                            onClick = {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    onSelect(index)
                                }
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedVisibility(
                        visible = selected,
                        enter =
                            if (reduced) fadeIn(snap())
                            else
                                fadeIn(motion.fastEffectsSpec()) +
                                    expandHorizontally(motion.fastSpatialSpec()),
                        exit =
                            if (reduced) fadeOut(snap())
                            else
                                fadeOut(motion.fastEffectsSpec()) +
                                    shrinkHorizontally(motion.fastSpatialSpec()),
                    ) {
                        Row {
                            Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                    }
                    Text(
                        text = label,
                        style =
                            if (selected) MaterialTheme.typography.labelLargeEmphasized
                            else MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun MonetFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val reduced = isReducedMotion()
    val corner by
        animateDpAsState(
            if (enabled && pressed) 8.dp else if (selected) 20.dp else 12.dp,
            if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "chip corner",
        )
    FilterChip(
        selected = selected,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        },
        label = label,
        modifier = modifier.monetPress(interaction),
        enabled = enabled,
        shape = RoundedCornerShape(corner),
        interactionSource = interaction,
    )
}

@Composable
fun MonetColorSwatchButton(
    color: Int,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    swatchSize: Dp = 34.dp,
) {
    val motion = MaterialTheme.motionScheme
    val reduced = isReducedMotion()
    val haptic = LocalHapticFeedback.current
    FilledTonalIconToggleButton(
        checked = selected,
        onCheckedChange = {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        },
        enabled = enabled,
        modifier = modifier.size(52.dp).semantics { this.contentDescription = contentDescription },
        shapes = IconButtonDefaults.toggleableShapes(),
    ) {
        Surface(
            color = Color(color),
            shape = CircleShape,
            border =
                BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                ),
            modifier = Modifier.size(swatchSize),
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedVisibility(
                    visible = selected,
                    enter =
                        if (reduced) fadeIn(snap())
                        else
                            fadeIn(motion.fastEffectsSpec()) +
                                scaleIn(motion.fastSpatialSpec(), initialScale = 0.5f),
                    exit =
                        if (reduced) fadeOut(snap())
                        else
                            fadeOut(motion.fastEffectsSpec()) +
                                scaleOut(motion.fastSpatialSpec(), targetScale = 0.5f),
                ) {
                    Icon(
                        Icons.Rounded.Check,
                        null,
                        Modifier.size(18.dp),
                        tint =
                            if (android.graphics.Color.luminance(color) > 0.4f) Color.Black
                            else Color.White,
                    )
                }
            }
        }
    }
}

@Composable
internal fun animatedPaletteColor(argb: Int): Color {
    val color by
        animateColorAsState(
            Color(argb),
            MaterialTheme.motionScheme.defaultEffectsSpec(),
            label = "preview color",
        )
    return color
}

private val ToolbarTitles = listOf(R.string.home, R.string.advanced, R.string.extras)

@Composable
fun MonetToolbar(tab: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    val width = 360.dp * fontScale.coerceIn(1f, 1.3f)
    val reduced = isReducedMotion()
    HorizontalFloatingToolbar(
        expanded = true,
        modifier = modifier,
        shape = CircleShape,
        contentPadding = PaddingValues(6.dp),
        expandedShadowElevation = 6.dp,
        colors =
            FloatingToolbarDefaults.standardFloatingToolbarColors(
                toolbarContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                toolbarContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
    ) {
        BoxWithConstraints(Modifier.widthIn(max = width).width(width)) {
            val itemWidth = maxWidth / ToolbarTitles.size
            val compact = maxWidth / fontScale < 320.dp
            val offset by
                animateDpAsState(
                    itemWidth * tab,
                    if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "section indicator",
                )
            Box {
                Box(Modifier.matchParentSize()) {
                    Box(
                        Modifier.offset(x = offset)
                            .width(itemWidth)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    )
                }
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup()) {
                    ToolbarTitles.forEachIndexed { index, titleRes ->
                        MonetToolbarItem(
                            icon =
                                when (index) {
                                    1 -> Icons.Rounded.Tune
                                    2 -> Icons.Rounded.AutoAwesome
                                    else -> Icons.Rounded.Home
                                },
                            label = stringResource(titleRes),
                            selected = tab == index,
                            compact = compact,
                            onClick = {
                                if (tab != index) {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    onSelect(index)
                                }
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonetToolbarItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val reduced = isReducedMotion()
    val color by
        animateColorAsState(
            if (selected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSecondaryContainer,
            MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "section color",
        )
    val iconScale by
        animateFloatAsState(
            if (selected && !reduced) 1.08f else 1f,
            if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "section icon scale",
        )
    val itemModifier =
        modifier
            .heightIn(min = 48.dp)
            .monetPress(interaction, scaleDown = 0.95f)
            .clip(CircleShape)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 10.dp)
    val content: @Composable () -> Unit = {
        Icon(
            icon,
            contentDescription = null,
            modifier =
                Modifier.size(22.dp).graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
            tint = color,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = color,
            textAlign = TextAlign.Center,
        )
    }
    if (compact) {
        Column(
            modifier = itemModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            content()
        }
    } else {
        Row(
            modifier = itemModifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    }
}

@Composable
fun MonetGroup(
    title: String,
    summary: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduced = isReducedMotion()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            title,
            Modifier.padding(horizontal = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
        if (summary != null)
            Text(
                summary,
                Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .animateContentSize(
                        if (reduced) snap() else MaterialTheme.motionScheme.defaultSpatialSpec()
                    )
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        }
    }
}

@Composable
fun MonetSwitch(
    title: String,
    summary: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth()
            .monetPress(interaction)
            .clip(MaterialTheme.shapes.medium)
            .toggleable(
                checked,
                interactionSource = interaction,
                indication = ripple(),
                enabled = enabled,
                role = Role.Switch,
                onValueChange = {
                    haptic.performHapticFeedback(
                        if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff
                    )
                    onChange(it)
                },
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (summary != null)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            thumbContent =
                if (checked) {
                    { Icon(Icons.Rounded.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
                } else null,
        )
    }
}

@Composable
fun MonetSlider(
    title: String,
    value: Int,
    range: IntRange,
    enabled: Boolean = true,
    unit: Int = R.string.percent_value,
    summary: String? = null,
    defaultValue: Int = 0,
    onPreview: ((Int) -> Unit)? = null,
    onChange: (Int) -> Unit,
) {
    var pending by remember { mutableFloatStateOf(value.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var lastDetent by remember { mutableIntStateOf(value) }
    val interaction = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val reduced = isReducedMotion()
    val badgeCorner by
        animateDpAsState(
            if (dragging) 12.dp else 20.dp,
            if (reduced) snap() else motion.fastSpatialSpec(),
            label = "slider value shape",
        )
    val badgeContainer by
        animateColorAsState(
            if (dragging) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.secondaryContainer,
            motion.fastEffectsSpec(),
            label = "slider badge container",
        )
    val badgeContent by
        animateColorAsState(
            if (dragging) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSecondaryContainer,
            motion.fastEffectsSpec(),
            label = "slider badge content",
        )
    val bipolar = range.first < defaultValue && range.last > defaultValue
    val hasDetent = defaultValue > range.first && defaultValue < range.last
    val activeTrackColor =
        if (enabled) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val inactiveTrackColor =
        if (enabled) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val detentColor =
        if (enabled) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f)
    val canReset = value != defaultValue
    val resetAlpha by
        animateFloatAsState(
            if (canReset) 1f else 0f,
            if (reduced) snap() else motion.fastEffectsSpec(),
            label = "slider reset alpha",
        )
    val resetScale by
        animateFloatAsState(
            if (canReset || reduced) 1f else 0.7f,
            if (reduced) snap() else motion.fastSpatialSpec(),
            label = "slider reset scale",
        )
    val thumbCutoutColor = MaterialTheme.colorScheme.surfaceContainer
    LaunchedEffect(value, enabled) {
        if (!dragging && enabled) {
            pending = value.toFloat()
            lastDetent = value
        }
    }
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Surface(
                shape = RoundedCornerShape(badgeCorner),
                color = badgeContainer,
                contentColor = badgeContent,
            ) {
                Text(
                    stringResource(unit, pending.roundToInt()),
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                if (canReset || resetAlpha > 0.01f) {
                    IconButton(
                        shapes = IconButtonDefaults.shapes(),
                        onClick = {
                            pending = defaultValue.toFloat()
                            lastDetent = defaultValue
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onChange(defaultValue)
                        },
                        enabled = enabled && canReset,
                        modifier =
                            Modifier.graphicsLayer {
                                alpha = resetAlpha
                                scaleX = resetScale
                                scaleY = resetScale
                            },
                    ) {
                        Icon(
                            Icons.Rounded.RestartAlt,
                            stringResource(R.string.reset_adjustment, title),
                            Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        if (summary != null)
            Text(
                summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        Slider(
            value = pending,
            onValueChange = {
                dragging = true
                pending = it
                val rounded = it.roundToInt()
                if (
                    hasDetent &&
                        rounded != lastDetent &&
                        ((lastDetent < defaultValue && rounded >= defaultValue) ||
                            (lastDetent > defaultValue && rounded <= defaultValue) ||
                            rounded == defaultValue)
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                }
                lastDetent = rounded
                onPreview?.invoke(rounded)
            },
            onValueChangeFinished = {
                dragging = false
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onChange(pending.roundToInt())
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            enabled = enabled,
            interactionSource = interaction,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = title },
            thumb = {
                SliderDefaults.Thumb(
                    interactionSource = interaction,
                    colors =
                        SliderDefaults.colors(
                            thumbColor = activeTrackColor,
                            disabledThumbColor = activeTrackColor,
                        ),
                    enabled = enabled,
                    thumbSize = DpSize(6.dp, 36.dp),
                    modifier =
                        Modifier.border(2.dp, thumbCutoutColor, RoundedCornerShape(3.dp)),
                )
            },
            track = {
                val span = (range.last - range.first).toFloat().coerceAtLeast(1f)
                val valueFraction = ((pending - range.first) / span).coerceIn(0f, 1f)
                val defaultFraction = ((defaultValue - range.first) / span).coerceIn(0f, 1f)
                val anchorFraction = if (bipolar) defaultFraction else 0f
                Canvas(Modifier.fillMaxWidth().height(16.dp)) {
                    val radius = CornerRadius(size.height / 2f)
                    drawRoundRect(color = inactiveTrackColor, cornerRadius = radius)
                    fun xFor(fraction: Float): Float =
                        if (layoutDirection == LayoutDirection.Rtl) (1f - fraction) * size.width
                        else fraction * size.width
                    val startX = minOf(xFor(anchorFraction), xFor(valueFraction))
                    val endX = maxOf(xFor(anchorFraction), xFor(valueFraction))
                    if (endX - startX > 0.5f) {
                        drawRoundRect(
                            color = activeTrackColor,
                            topLeft = Offset(startX, 0f),
                            size = Size(endX - startX, size.height),
                            cornerRadius = radius,
                        )
                    }
                    if (hasDetent) {
                        drawCircle(
                            color = detentColor,
                            radius = 2.5.dp.toPx(),
                            center = Offset(xFor(defaultFraction), size.height / 2f),
                        )
                    }
                }
            },
        )
    }
}

@Composable
fun PaletteDisc(preview: PalettePreview, modifier: Modifier = Modifier, selected: Boolean = false) {
    val primaryContainer = animatedPaletteColor(preview.primaryContainer)
    val tertiaryContainer = animatedPaletteColor(preview.tertiaryContainer)
    val primary = animatedPaletteColor(preview.primary)
    val badgeColor = animatedPaletteColor(preview.secondaryContainer)
    val badgeTint = animatedPaletteColor(preview.onSecondaryContainer)
    val reduced = isReducedMotion()
    val scale by
        animateFloatAsState(
            if (selected && !reduced) 1.04f else 1f,
            if (reduced) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "palette disc scale",
        )
    Box(
        modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(primaryContainer, 180f, 180f, true)
            drawArc(tertiaryContainer, 90f, 90f, true)
            drawArc(primary, 0f, 90f, true)
        }
        AnimatedVisibility(
            selected,
            enter =
                if (reduced) fadeIn(snap())
                else
                    fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                        scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale = 0.6f),
            exit =
                if (reduced) fadeOut(snap())
                else
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                        scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.6f),
        ) {
            Surface(shape = CircleShape, color = badgeColor) {
                Icon(
                    Icons.Rounded.Check,
                    null,
                    Modifier.padding(8.dp).size(18.dp),
                    tint = badgeTint,
                )
            }
        }
    }
}

@Composable
fun MonetPreview(light: PalettePreview, dark: PalettePreview, initialDark: Boolean) {
    var night by rememberSaveable { mutableStateOf(initialDark) }
    val palette = if (night) dark else light
    val outline = animatedPaletteColor(palette.outline)
    MonetGroup(stringResource(R.string.preview)) {
        MonetSegmentedToggle(
            options = listOf(stringResource(R.string.light), stringResource(R.string.dark)),
            selectedIndex = if (night) 1 else 0,
            onSelect = { night = it == 1 },
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = animatedPaletteColor(palette.surface),
            contentColor = animatedPaletteColor(palette.onSurface),
            border = BorderStroke(1.dp, outline.copy(alpha = 0.3f)),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.preview_title),
                            style = MaterialTheme.typography.titleLargeEmphasized,
                        )
                        Text(
                            stringResource(R.string.preview_body),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    PaletteDisc(palette, Modifier.size(44.dp))
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = animatedPaletteColor(palette.primaryContainer),
                        contentColor = animatedPaletteColor(palette.onPrimaryContainer),
                    ) {
                        Text(
                            stringResource(R.string.preview_chip),
                            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = animatedPaletteColor(palette.secondaryContainer),
                        contentColor = animatedPaletteColor(palette.onSecondaryContainer),
                    ) {
                        Text(
                            stringResource(R.string.secondary_chroma),
                            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = animatedPaletteColor(palette.tertiaryContainer),
                        contentColor = animatedPaletteColor(palette.onTertiaryContainer),
                    ) {
                        Text(
                            stringResource(R.string.tertiary_chroma),
                            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = animatedPaletteColor(palette.primary),
                    contentColor = animatedPaletteColor(palette.onPrimary),
                ) {
                    Text(
                        stringResource(R.string.preview_button),
                        Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
            }
        }
        Text(
            stringResource(R.string.contrast_readout, palette.textContrast, palette.buttonContrast),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MonetReveal(minOf(palette.textContrast, palette.buttonContrast) < 4.5) {
            Text(
                stringResource(R.string.contrast_low),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
