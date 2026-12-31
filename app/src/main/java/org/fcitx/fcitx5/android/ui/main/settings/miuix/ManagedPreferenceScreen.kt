/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main.settings.miuix

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.prefs.ManagedPreference
import org.fcitx.fcitx5.android.data.prefs.ManagedPreferenceProvider
import org.fcitx.fcitx5.android.data.prefs.ManagedPreferenceUi
import org.fcitx.fcitx5.android.utils.InputMethodUtil
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * Renders any [ManagedPreferenceProvider] as a Miuix settings page.
 *
 * The row list comes straight from [ManagedPreferenceProvider.managedPreferencesUi]; values are read
 * and written through the existing [ManagedPreference] instances, keeping keys, defaults and codecs
 * untouched. Any provider change triggers a recomposition so `enableUiOn` visibility is re-evaluated.
 */
@Composable
fun ManagedPreferenceScreen(
    provider: ManagedPreferenceProvider,
    title: String,
    onBack: () -> Unit,
    sectionTitle: String? = null,
    extraContent: (@Composable () -> Unit)? = null,
) {
    var version by remember { mutableIntStateOf(0) }
    DisposableEffect(provider) {
        val listener = ManagedPreferenceProvider.OnChangeListener { version++ }
        provider.registerOnChangeListener(listener)
        onDispose { provider.unregisterOnChangeListener(listener) }
    }
    MiuixSettingsPage(title = title, onBack = onBack) { padding ->
        SettingsLazyColumn(padding) {
            item(key = "preferences") {
                SettingsGroup(title = sectionTitle) {
                    provider.managedPreferencesUi.forEach { ui ->
                        key(ui.key) {
                            ManagedPreferenceRow(provider, ui, version)
                        }
                    }
                }
            }
            if (extraContent != null) {
                item(key = "extra") {
                    extraContent()
                }
            }
        }
    }
}

@Composable
private fun ManagedPreferenceRow(
    provider: ManagedPreferenceProvider,
    ui: ManagedPreferenceUi<*>,
    version: Int,
) {
    // `version` changes whenever the provider reports a change, forcing this row to re-read values.
    @Suppress("UNUSED_VARIABLE")
    val observedVersion = version
    val enabled = ui.isEnabled()
    when (ui) {
        is ManagedPreferenceUi.Switch -> {
            val pref = provider.managedPreferences[ui.key] as? ManagedPreference.PBool ?: return
            SwitchPreference(
                checked = pref.getValue(),
                onCheckedChange = { newValue ->
                    pref.setValue(newValue)
                    provider.fireChange(ui.key)
                },
                title = stringResource(ui.title),
                summary = ui.summary?.let { stringResource(it) },
                enabled = enabled,
            )
        }

        is ManagedPreferenceUi.StringList<*> -> {
            @Suppress("UNCHECKED_CAST")
            StringListRow(
                ui = ui as ManagedPreferenceUi.StringList<Any>,
                provider = provider,
                enabled = enabled,
            )
        }

        is ManagedPreferenceUi.VoiceInputList -> {
            val pref = provider.managedPreferences[ui.key] as? ManagedPreference.PString ?: return
            val context = LocalContext.current
            val ids = remember {
                listOf("") + InputMethodUtil.listVoiceInputMethods().map { it.first.id }
            }
            val labels = remember {
                listOf(context.getString(R.string.system_default)) +
                    InputMethodUtil.listVoiceInputMethods().map {
                        it.first.loadLabel(context.packageManager).toString()
                    }
            }
            val current = pref.getValue()
            val selected = ids.indexOf(current)
            OverlayDropdownPreference(
                items = labels,
                selectedIndex = if (selected >= 0) selected else 0,
                title = stringResource(ui.title),
                summary = if (selected < 0) stringResource(R.string._not_available_) else null,
                showValue = selected >= 0,
                enabled = enabled,
                onSelectedIndexChange = { index ->
                    if (index in ids.indices) {
                        pref.setValue(ids[index])
                        provider.fireChange(ui.key)
                    }
                },
            )
        }

        is ManagedPreferenceUi.EditTextInt -> {
            val pref = provider.managedPreferences[ui.key] as? ManagedPreference.PInt ?: return
            val current = pref.getValue()
            var showDialog by remember { mutableStateOf(false) }
            ArrowPreference(
                title = stringResource(ui.title),
                summary = intValueText(current, ui.unit),
                enabled = enabled,
                onClick = { if (enabled) showDialog = true },
            )
            MiuixIntInputDialog(
                show = showDialog,
                title = stringResource(ui.title),
                initialValue = current,
                min = ui.min,
                max = ui.max,
                onDismissRequest = { showDialog = false },
                onConfirm = { newValue ->
                    pref.setValue(newValue)
                    provider.fireChange(ui.key)
                    showDialog = false
                },
            )
        }

        is ManagedPreferenceUi.SeekBarInt -> {
            val pref = provider.managedPreferences[ui.key] as? ManagedPreference.PInt ?: return
            val current = pref.getValue()
            var showDialog by remember { mutableStateOf(false) }
            ArrowPreference(
                title = stringResource(ui.title),
                summary = intValueText(current, ui.defaultValue, ui.defaultLabel, ui.unit),
                enabled = enabled,
                onClick = { if (enabled) showDialog = true },
            )
            MiuixSeekBarDialog(
                show = showDialog,
                title = stringResource(ui.title),
                value = current,
                min = ui.min,
                max = ui.max,
                step = ui.step,
                unit = ui.unit,
                defaultValue = ui.defaultValue,
                defaultLabel = ui.defaultLabel,
                onDismissRequest = { showDialog = false },
                onConfirm = { newValue ->
                    pref.setValue(newValue)
                    provider.fireChange(ui.key)
                    showDialog = false
                },
            )
        }

        is ManagedPreferenceUi.TwinSeekBarInt -> {
            val primaryPref =
                provider.managedPreferences[ui.key] as? ManagedPreference.PInt ?: return
            val secondaryPref =
                provider.managedPreferences[ui.secondaryKey] as? ManagedPreference.PInt ?: return
            val primary = primaryPref.getValue()
            val secondary = secondaryPref.getValue()
            var showDialog by remember { mutableStateOf(false) }
            val primaryText = intValueText(primary, ui.defaultValue, ui.defaultLabel, ui.unit)
            val secondaryText =
                intValueText(secondary, ui.secondaryDefaultValue, ui.defaultLabel, ui.unit)
            ArrowPreference(
                title = stringResource(ui.title),
                summary = "$primaryText / $secondaryText",
                enabled = enabled,
                onClick = { if (enabled) showDialog = true },
            )
            MiuixTwinSeekBarDialog(
                show = showDialog,
                title = stringResource(ui.title),
                primaryLabel = stringResource(ui.label),
                primaryValue = primary,
                primaryDefault = ui.defaultValue,
                secondaryLabel = stringResource(ui.secondaryLabel),
                secondaryValue = secondary,
                secondaryDefault = ui.secondaryDefaultValue,
                min = ui.min,
                max = ui.max,
                step = ui.step,
                unit = ui.unit,
                defaultLabel = ui.defaultLabel,
                onDismissRequest = { showDialog = false },
                onConfirm = { newPrimary, newSecondary ->
                    primaryPref.setValue(newPrimary)
                    secondaryPref.setValue(newSecondary)
                    provider.fireChange(ui.key)
                    provider.fireChange(ui.secondaryKey)
                    showDialog = false
                },
            )
        }
    }
}

@Composable
private fun <T : Any> StringListRow(
    ui: ManagedPreferenceUi.StringList<T>,
    provider: ManagedPreferenceProvider,
    enabled: Boolean,
) {
    val pref = provider.managedPreferences[ui.key] as? ManagedPreference.PStringLike<T> ?: return
    val labels = ui.entryLabels.map { stringResource(it) }
    val current = pref.getValue()
    val selected = ui.entryValues.indexOf(current)
        .let { index -> if (index >= 0) index else ui.entryValues.indexOf(ui.defaultValue) }
    OverlayDropdownPreference(
        items = labels,
        selectedIndex = if (selected >= 0) selected else 0,
        title = stringResource(ui.title),
        enabled = enabled,
        onSelectedIndexChange = { index ->
            if (index in ui.entryValues.indices) {
                pref.setValue(ui.entryValues[index])
                provider.fireChange(ui.key)
            }
        },
    )
}
