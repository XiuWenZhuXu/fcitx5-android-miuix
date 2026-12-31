/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main.settings.miuix

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.fcitx.fcitx5.android.R
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import kotlin.math.roundToInt

/**
 * Miuix (HyperOS) theme wrapper for settings pages. Colors follow the system day/night mode.
 */
@Composable
fun MiuixSettingsTheme(content: @Composable () -> Unit) {
    val controller = remember { ThemeController(ColorSchemeMode.System) }
    MiuixTheme(controller = controller, content = content)
}

/**
 * A Miuix settings page: a [Scaffold] with a [SmallTopAppBar] (title + optional back arrow) and
 * a content area that receives the scaffold [PaddingValues].
 */
@Composable
fun MiuixSettingsPage(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    MiuixSettingsTheme {
        Scaffold(
            topBar = {
                SmallTopAppBar(
                    title = title,
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                                    contentDescription = "Back",
                                    modifier = Modifier.size(24.dp),
                                    tint = MiuixTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    },
                    actions = actions,
                )
            },
            content = content,
        )
    }
}

/**
 * A [LazyColumn] that respects the scaffold padding (top app bar + navigation bar insets).
 */
@Composable
fun SettingsLazyColumn(
    paddingValues: PaddingValues,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(top = paddingValues.calculateTopPadding()),
        contentPadding = PaddingValues(
            start = paddingValues.calculateLeftPadding(layoutDirection),
            end = paddingValues.calculateRightPadding(layoutDirection),
            top = 8.dp,
            bottom = paddingValues.calculateBottomPadding() + 16.dp,
        ),
        content = content,
    )
}

/**
 * A settings group: optional [SmallTitle] followed by a rounded [Card] using the
 * `surfaceContainer` color, 16dp corner radius and 12dp horizontal margin.
 */
@Composable
fun SettingsGroup(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            SmallTitle(text = title)
        }
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp),
            colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
            insideMargin = PaddingValues(0.dp),
            content = content,
        )
    }
}

/**
 * A 24dp Miuix symbol icon wrapped in a trailing 8dp start action slot for preference rows.
 */
@Composable
fun SettingsSymbolIcon(
    symbol: VariableSymbol,
    tint: Color = MiuixTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.padding(end = 8.dp)) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = tint,
        )
    }
}

/**
 * Standard Miuix dialog action row: optional neutral button, cancel and confirm (primary color),
 * all equally weighted.
 */
@Composable
fun DialogActionButtons(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmEnabled: Boolean = true,
    confirmText: String = stringResource(android.R.string.ok),
    dismissText: String = stringResource(android.R.string.cancel),
    neutralText: String? = null,
    onNeutral: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (neutralText != null && onNeutral != null) {
            TextButton(
                text = neutralText,
                onClick = onNeutral,
                modifier = Modifier.weight(1f),
            )
        }
        TextButton(
            text = dismissText,
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            text = confirmText,
            onClick = onConfirm,
            enabled = confirmEnabled,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.textButtonColorsPrimary(),
        )
    }
}

/**
 * Formats an int setting value the same way the old preference summary providers did:
 * shows `defaultLabel` when the value is the default, otherwise `value unit`.
 */
@Composable
fun intValueText(value: Int, defaultValue: Int, defaultLabel: Int?, unit: String): String {
    return when {
        value == defaultValue && defaultLabel != null -> stringResource(defaultLabel)
        unit.isBlank() -> value.toString()
        else -> "$value $unit"
    }
}

@Composable
fun intValueText(value: Int, unit: String): String =
    if (unit.isBlank()) value.toString() else "$value $unit"

private fun formatRange(min: Int, max: Int): String = when {
    min == Int.MIN_VALUE && max == Int.MAX_VALUE -> ""
    min == Int.MIN_VALUE -> "≤ $max"
    max == Int.MAX_VALUE -> "≥ $min"
    else -> "$min ~ $max"
}

/**
 * A dialog with a single-line text input and cancel/confirm buttons.
 */
@Composable
fun MiuixStringInputDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    initialText: String,
    onDismissRequest: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
    ) {
        val state = rememberTextFieldState(initialText = initialText)
        Column {
            TextField(
                state = state,
                modifier = Modifier.fillMaxWidth(),
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            DialogActionButtons(
                onConfirm = { onConfirm(state.text.toString()) },
                onDismiss = onDismissRequest,
            )
        }
    }
}

/**
 * A dialog with a numeric text input, clamped to `[min, max]` on confirm.
 */
@Composable
fun MiuixIntInputDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    initialValue: Int,
    min: Int,
    max: Int,
    onDismissRequest: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
    ) {
        val state = rememberTextFieldState(initialText = initialValue.toString())
        val parsed = state.text.toString().trim().toIntOrNull()
        val outOfRange = parsed != null && (parsed < min || parsed > max)
        val rangeText = formatRange(min, max)
        Column {
            TextField(
                state = state,
                modifier = Modifier.fillMaxWidth(),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (min < 0) KeyboardType.Text else KeyboardType.Number,
                ),
            )
            if (outOfRange && rangeText.isNotEmpty()) {
                Text(
                    text = rangeText,
                    modifier = Modifier.padding(top = 6.dp),
                    color = MiuixTheme.colorScheme.error,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                )
            }
            DialogActionButtons(
                confirmEnabled = parsed != null,
                onConfirm = { parsed?.let { onConfirm(it.coerceIn(min, max)) } },
                onDismiss = onDismissRequest,
            )
        }
    }
}

/**
 * A dialog with one [Slider] for an int setting (with optional step and default button).
 */
@Composable
fun MiuixSeekBarDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    value: Int,
    min: Int,
    max: Int,
    step: Int = 1,
    unit: String = "",
    defaultValue: Int,
    defaultLabel: Int? = null,
    onDismissRequest: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val safeStep = if (step <= 0) 1 else step
    val stepsCount = ((max - min) / safeStep).coerceAtLeast(0)
    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
    ) {
        val initialIndex = if (stepsCount == 0) {
            0f
        } else {
            ((value.coerceIn(min, max) - min).toFloat() / safeStep)
                .coerceIn(0f, stepsCount.toFloat())
        }
        var index by remember(show) { mutableFloatStateOf(initialIndex) }
        val current = min + index.roundToInt().coerceIn(0, stepsCount) * safeStep
        Column {
            Text(
                text = intValueText(current, defaultValue, defaultLabel, unit),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                color = MiuixTheme.colorScheme.primary,
                fontSize = MiuixTheme.textStyles.title3.fontSize,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
            if (stepsCount > 0) {
                Slider(
                    value = index,
                    onValueChange = { index = it },
                    valueRange = 0f..stepsCount.toFloat(),
                    steps = (stepsCount - 1).coerceAtLeast(0),
                )
            }
            DialogActionButtons(
                neutralText = stringResource(R.string.default_),
                onNeutral = { onConfirm(defaultValue.coerceIn(min, max)) },
                onConfirm = {
                    onConfirm(min + index.roundToInt().coerceIn(0, stepsCount) * safeStep)
                },
                onDismiss = onDismissRequest,
            )
        }
    }
}

/**
 * A dialog with two [Slider]s (primary and secondary) for twin int settings.
 */
@Composable
fun MiuixTwinSeekBarDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    primaryLabel: String,
    primaryValue: Int,
    primaryDefault: Int,
    secondaryLabel: String,
    secondaryValue: Int,
    secondaryDefault: Int,
    min: Int,
    max: Int,
    step: Int = 1,
    unit: String = "",
    defaultLabel: Int? = null,
    onDismissRequest: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    val safeStep = if (step <= 0) 1 else step
    val stepsCount = ((max - min) / safeStep).coerceAtLeast(0)
    fun indexOf(value: Int) =
        if (stepsCount == 0) 0f
        else ((value.coerceIn(min, max) - min).toFloat() / safeStep).coerceIn(0f, stepsCount.toFloat())

    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
    ) {
        var primaryIndex by remember(show) { mutableFloatStateOf(indexOf(primaryValue)) }
        var secondaryIndex by remember(show) { mutableFloatStateOf(indexOf(secondaryValue)) }
        val primaryNow = min + primaryIndex.roundToInt().coerceIn(0, stepsCount) * safeStep
        val secondaryNow = min + secondaryIndex.roundToInt().coerceIn(0, stepsCount) * safeStep
        Column {
            TwinSeekControl(
                label = primaryLabel,
                valueText = intValueText(primaryNow, primaryDefault, defaultLabel, unit),
                index = primaryIndex,
                onIndexChange = { primaryIndex = it },
                stepsCount = stepsCount,
            )
            TwinSeekControl(
                label = secondaryLabel,
                valueText = intValueText(secondaryNow, secondaryDefault, defaultLabel, unit),
                index = secondaryIndex,
                onIndexChange = { secondaryIndex = it },
                stepsCount = stepsCount,
                modifier = Modifier.padding(top = 8.dp),
            )
            DialogActionButtons(
                neutralText = stringResource(R.string.default_),
                onNeutral = {
                    onConfirm(
                        primaryDefault.coerceIn(min, max),
                        secondaryDefault.coerceIn(min, max),
                    )
                },
                onConfirm = {
                    onConfirm(
                        min + primaryIndex.roundToInt().coerceIn(0, stepsCount) * safeStep,
                        min + secondaryIndex.roundToInt().coerceIn(0, stepsCount) * safeStep,
                    )
                },
                onDismiss = onDismissRequest,
            )
        }
    }
}

@Composable
private fun TwinSeekControl(
    label: String,
    valueText: String,
    index: Float,
    onIndexChange: (Float) -> Unit,
    stepsCount: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = MiuixTheme.textStyles.body1.fontSize,
            )
            Text(
                text = valueText,
                color = MiuixTheme.colorScheme.primary,
                fontSize = MiuixTheme.textStyles.body1.fontSize,
                fontWeight = FontWeight.Medium,
            )
        }
        if (stepsCount > 0) {
            Slider(
                value = index,
                onValueChange = onIndexChange,
                valueRange = 0f..stepsCount.toFloat(),
                steps = (stepsCount - 1).coerceAtLeast(0),
            )
        }
    }
}
