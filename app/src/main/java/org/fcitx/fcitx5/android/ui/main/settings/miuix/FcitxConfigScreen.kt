/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main.settings.miuix

import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.Key
import org.fcitx.fcitx5.android.core.RawConfig
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.ui.main.settings.KeyPreferenceUi
import org.fcitx.fcitx5.android.ui.main.settings.ListFragment
import org.fcitx.fcitx5.android.ui.main.settings.SettingsRoute
import org.fcitx.fcitx5.android.utils.buildDocumentsProviderIntent
import org.fcitx.fcitx5.android.utils.buildPrimaryStorageIntent
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigBool
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigCustom
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigEnum
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigEnumList
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigExternal
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigInt
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigKey
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigList
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigString
import org.fcitx.fcitx5.android.utils.config.ConfigType
import org.fcitx.fcitx5.android.utils.parcelableArray
import org.fcitx.fcitx5.android.utils.toast
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * A group of config descriptors sharing one card. [container] is the [RawConfig] node that holds
 * the child values of every descriptor in this section.
 */
private data class ConfigSection(
    val title: String?,
    val container: RawConfig?,
    val descriptors: List<ConfigDescriptor<*, *>>,
)

private fun buildSections(
    container: RawConfig?,
    descriptors: List<ConfigDescriptor<*, *>>,
    hideKeyConfig: Boolean,
    sectionTitle: String? = null,
    out: MutableList<ConfigSection> = mutableListOf(),
): List<ConfigSection> {
    val current = mutableListOf<ConfigDescriptor<*, *>>()
    fun flush() {
        if (current.isNotEmpty()) {
            out += ConfigSection(sectionTitle, container, current.toList())
            current.clear()
        }
    }
    descriptors.forEach { descriptor ->
        // Hide key related configs
        if (hideKeyConfig && ConfigType.pretty(descriptor.ty).contains("Key")) {
            return@forEach
        }
        if (descriptor is ConfigCustom) {
            flush()
            buildSections(
                container = container?.findByName(descriptor.name),
                descriptors = descriptor.customTypeDef?.values ?: emptyList(),
                hideKeyConfig = hideKeyConfig,
                sectionTitle = descriptor.description ?: descriptor.name,
                out = out,
            )
        } else {
            current += descriptor
        }
    }
    flush()
    return out
}

private fun RawConfig?.findValue(name: String): String? = this?.findByName(name)?.value

private fun RawConfig?.writeValue(name: String, value: String) {
    val cfg = this ?: return
    (cfg.findByName(name) ?: cfg.getOrCreate(name)).value = value
}

private fun RawConfig?.boolValue(name: String, defaultValue: Boolean): Boolean {
    val value = this?.findByName(name)?.value ?: return defaultValue
    return value == "True"
}

private fun RawConfig?.intValue(name: String, defaultValue: Int): Int =
    this?.findByName(name)?.value?.toIntOrNull() ?: defaultValue

/**
 * Renders an fcitx addon / global / input method config page (`raw["cfg"]` + `raw["desc"]`) with
 * Miuix components, preserving [org.fcitx.fcitx5.android.ui.main.settings.PreferenceScreenFactory]
 * semantics.
 */
@Composable
fun FcitxConfigScreen(
    title: String,
    raw: RawConfig,
    topLevel: ConfigDescriptor.ConfigTopLevelDef,
    version: Int,
    onBack: () -> Unit,
    onChanged: () -> Unit,
    onNavigate: (Any) -> Unit,
    listenListResult: (String, (Bundle) -> Unit) -> Unit,
) {
    val hideKeyConfig = AppPrefs.getInstance().advanced.hideKeyConfig.getValue()
    val cfg = raw.findByName("cfg")
    val sections = remember(topLevel, cfg, hideKeyConfig, version) {
        buildSections(cfg, topLevel.values, hideKeyConfig)
    }
    MiuixSettingsPage(title = title, onBack = onBack) { padding ->
        SettingsLazyColumn(padding) {
            if (sections.isEmpty()) {
                item(key = "empty") {
                    SettingsGroup {
                        BasicComponent(title = stringResource(R.string.no_config_options))
                    }
                }
            } else {
                sections.forEachIndexed { index, section ->
                    item(key = "section_$index") {
                        SettingsGroup(title = section.title) {
                            section.descriptors.forEach { descriptor ->
                                key(descriptor.name) {
                                    ConfigDescriptorRow(
                                        descriptor = descriptor,
                                        container = section.container,
                                        onChanged = onChanged,
                                        onNavigate = onNavigate,
                                        listenListResult = listenListResult,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigDescriptorRow(
    descriptor: ConfigDescriptor<*, *>,
    container: RawConfig?,
    onChanged: () -> Unit,
    onNavigate: (Any) -> Unit,
    listenListResult: (String, (Bundle) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    when (descriptor) {
        is ConfigBool -> {
            val current = container.boolValue(descriptor.name, descriptor.defaultValue ?: false)
            SwitchPreference(
                checked = current,
                onCheckedChange = { checked ->
                    container.writeValue(descriptor.name, if (checked) "True" else "False")
                    onChanged()
                },
                title = descriptor.description ?: descriptor.name,
                summary = descriptor.tooltip,
            )
        }

        is ConfigEnum -> {
            val entries = descriptor.entries
            val labels = descriptor.entriesI18n ?: descriptor.entries
            val current = container.findValue(descriptor.name) ?: descriptor.defaultValue
            val selected = entries.indexOf(current)
                .let { index ->
                    if (index >= 0) index else entries.indexOf(descriptor.defaultValue ?: "")
                }
            OverlayDropdownPreference(
                items = labels,
                selectedIndex = if (selected >= 0) selected else 0,
                title = descriptor.description ?: descriptor.name,
                summary = descriptor.tooltip,
                onSelectedIndexChange = { index ->
                    if (index in entries.indices) {
                        container.writeValue(descriptor.name, entries[index])
                        onChanged()
                    }
                },
            )
        }

        is ConfigEnumList -> ConfigListPreferenceRow(
            descriptor = descriptor,
            container = container,
            subtype = ConfigType.TyEnum,
            onChanged = onChanged,
            onNavigate = onNavigate,
            listenListResult = listenListResult,
        )

        is ConfigList -> {
            if (descriptor.ty.subtype in ListFragment.supportedSubtypes) {
                ConfigListPreferenceRow(
                    descriptor = descriptor,
                    container = container,
                    subtype = descriptor.ty.subtype,
                    onChanged = onChanged,
                    onNavigate = onNavigate,
                    listenListResult = listenListResult,
                )
            } else {
                ConfigStubRow(descriptor)
            }
        }

        is ConfigExternal -> ConfigExternalRow(descriptor, context, onNavigate)

        is ConfigInt -> ConfigIntRow(descriptor, container, onChanged)

        is ConfigKey -> ConfigKeyRow(descriptor, container, onChanged)

        is ConfigString -> ConfigStringRow(descriptor, container, onChanged)

        is ConfigCustom -> {
            // ConfigCustom descriptors are expanded into sections by buildSections().
        }
    }
}

@Composable
private fun ConfigStubRow(descriptor: ConfigDescriptor<*, *>) {
    BasicComponent(
        title = descriptor.description ?: descriptor.name,
        summary = "${stringResource(R.string.unimplemented_type)} '${ConfigType.pretty(descriptor.ty)}'",
    )
}

@Composable
private fun ConfigListPreferenceRow(
    descriptor: ConfigDescriptor<*, *>,
    container: RawConfig?,
    subtype: ConfigType<*>,
    onChanged: () -> Unit,
    onNavigate: (Any) -> Unit,
    listenListResult: (String, (Bundle) -> Unit) -> Unit,
) {
    val itemCfg = container?.findByName(descriptor.name)
    val summary: String? = if (subtype == ConfigType.TyKey) {
        val keys = itemCfg?.subItems?.joinToString("\n") {
            Key.parse(it.value).localizedString
        }
        if (keys.isNullOrEmpty()) stringResource(R.string.none) else keys
    } else {
        null
    }
    ArrowPreference(
        title = descriptor.description ?: descriptor.name,
        summary = summary,
        onClick = {
            listenListResult(descriptor.name) { bundle ->
                itemCfg?.subItems = bundle.parcelableArray<RawConfig>(descriptor.name)
                onChanged()
            }
            onNavigate(SettingsRoute.ListConfig(itemCfg ?: RawConfig(), descriptor))
        },
    )
}

@Composable
private fun ConfigExternalRow(
    descriptor: ConfigExternal,
    context: Context,
    onNavigate: (Any) -> Unit,
) {
    val title = descriptor.description ?: descriptor.name
    when (descriptor.knownType) {
        ConfigExternal.ETy.PinyinDict -> ArrowPreference(
            title = title,
            onClick = { onNavigate(SettingsRoute.PinyinDict("")) },
        )

        ConfigExternal.ETy.Punctuation -> ArrowPreference(
            title = title,
            onClick = {
                onNavigate(
                    SettingsRoute.Punctuation(
                        title,
                        // fcitx://config/addon/punctuation/punctuationmap/zh_CN
                        descriptor.uri?.substringAfterLast('/')
                    )
                )
            },
        )

        ConfigExternal.ETy.QuickPhrase -> ArrowPreference(
            title = title,
            onClick = { onNavigate(SettingsRoute.QuickPhraseList) },
        )

        ConfigExternal.ETy.Chttrans -> ArrowPreference(
            title = title,
            onClick = { onNavigate(SettingsRoute.AddonConfig(title, "chttrans")) },
        )

        ConfigExternal.ETy.TableGlobal -> ArrowPreference(
            title = title,
            onClick = { onNavigate(SettingsRoute.AddonConfig(title, "table")) },
        )

        ConfigExternal.ETy.AndroidTable -> ArrowPreference(
            title = title,
            onClick = { onNavigate(SettingsRoute.TableInputMethods) },
        )

        ConfigExternal.ETy.PinyinCustomPhrase -> ArrowPreference(
            title = title,
            onClick = { onNavigate(SettingsRoute.PinyinCustomPhrase) },
        )

        ConfigExternal.ETy.RimeUserDataDir -> {
            var showConfirm by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier.combinedClickable(
                    onClick = { showConfirm = true },
                    // make it a hidden option, because of compatibility issues
                    onLongClick = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        {
                            try {
                                context.startActivity(buildPrimaryStorageIntent("data/rime"))
                            } catch (e: Exception) {
                                context.toast(e)
                            }
                        }
                    } else {
                        null
                    },
                )
            ) {
                ArrowPreference(title = title, onClick = null)
            }
            OverlayDialog(
                show = showConfirm,
                title = title,
                summary = stringResource(R.string.open_rime_user_data_dir),
                onDismissRequest = { showConfirm = false },
            ) {
                DialogActionButtons(
                    onConfirm = {
                        showConfirm = false
                        try {
                            context.startActivity(buildDocumentsProviderIntent())
                        } catch (e: Exception) {
                            context.toast(e)
                        }
                    },
                    onDismiss = { showConfirm = false },
                )
            }
        }

        else -> ConfigStubRow(descriptor)
    }
}

@Composable
private fun ConfigIntRow(
    descriptor: ConfigInt,
    container: RawConfig?,
    onChanged: () -> Unit,
) {
    val min = descriptor.intMin
    val max = descriptor.intMax
    val defaultValue = descriptor.defaultValue
    val current = container.intValue(descriptor.name, defaultValue ?: 0)
    val title = descriptor.description ?: descriptor.name
    var showDialog by remember { mutableStateOf(false) }
    ArrowPreference(
        title = title,
        summary = current.toString(),
        onClick = { showDialog = true },
    )
    if (min != null && max != null && max - min <= 100) {
        MiuixSeekBarDialog(
            show = showDialog,
            title = title,
            summary = descriptor.tooltip,
            value = current,
            min = min,
            max = max,
            step = 1,
            unit = "",
            defaultValue = defaultValue ?: 0,
            defaultLabel = null,
            onDismissRequest = { showDialog = false },
            onConfirm = { value ->
                container.writeValue(descriptor.name, value.toString())
                showDialog = false
                onChanged()
            },
        )
    } else {
        MiuixIntInputDialog(
            show = showDialog,
            title = title,
            summary = descriptor.tooltip,
            initialValue = current,
            min = min ?: Int.MIN_VALUE,
            max = max ?: Int.MAX_VALUE,
            onDismissRequest = { showDialog = false },
            onConfirm = { value ->
                container.writeValue(descriptor.name, value.toString())
                showDialog = false
                onChanged()
            },
        )
    }
}

@Composable
private fun ConfigKeyRow(
    descriptor: ConfigKey,
    container: RawConfig?,
    onChanged: () -> Unit,
) {
    val current = container.findValue(descriptor.name) ?: descriptor.defaultValue ?: ""
    val title = descriptor.description ?: descriptor.name
    var showDialog by remember { mutableStateOf(false) }
    ArrowPreference(
        title = title,
        summary = Key.parse(current).localizedString.ifEmpty { stringResource(R.string.none) },
        onClick = { showDialog = true },
    )
    OverlayDialog(
        show = showDialog,
        title = title,
        summary = descriptor.tooltip,
        onDismissRequest = { showDialog = false },
    ) {
        val context = LocalContext.current
        val keyUi = remember { KeyPreferenceUi(context).apply { setKey(Key.parse(current)) } }
        AndroidView(
            factory = { keyUi.root },
            modifier = Modifier.fillMaxWidth(),
        )
        DialogActionButtons(
            onConfirm = {
                container.writeValue(descriptor.name, keyUi.lastKey.portableString)
                showDialog = false
                onChanged()
            },
            onDismiss = { showDialog = false },
        )
    }
}

@Composable
private fun ConfigStringRow(
    descriptor: ConfigString,
    container: RawConfig?,
    onChanged: () -> Unit,
) {
    val current = container.findValue(descriptor.name) ?: descriptor.defaultValue ?: ""
    val title = descriptor.description ?: descriptor.name
    var showDialog by remember { mutableStateOf(false) }
    ArrowPreference(
        title = title,
        summary = current,
        onClick = { showDialog = true },
    )
    MiuixStringInputDialog(
        show = showDialog,
        title = title,
        summary = descriptor.tooltip,
        initialText = current,
        onDismissRequest = { showDialog = false },
        onConfirm = { text ->
            container.writeValue(descriptor.name, text)
            showDialog = false
            onChanged()
        },
    )
}
