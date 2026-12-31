/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2023 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.data.DataManager
import org.fcitx.fcitx5.android.core.data.FileSource
import org.fcitx.fcitx5.android.core.data.PluginLoadFailed
import org.fcitx.fcitx5.android.daemon.FcitxDaemon
import org.fcitx.fcitx5.android.ui.main.settings.miuix.MiuixSettingsPage
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsGroup
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsLazyColumn
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsSymbolIcon
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.preference.ArrowPreference

class PluginFragment : Fragment() {

    private var firstRun = true

    private var initialized = false

    private lateinit var synced: DataManager.PluginSet
    private lateinit var detected: DataManager.PluginSet

    private data class PluginEntry(
        val pkg: String,
        val title: String,
        val summary: String,
    )

    private data class PluginUiState(
        val ready: Boolean = false,
        val needsReload: Boolean = false,
        val loaded: List<PluginEntry> = emptyList(),
        val failed: List<PluginEntry> = emptyList(),
    )

    private var uiState by mutableStateOf(PluginUiState())

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshPreferencesWhenNeeded()
        }
    }

    private fun DataManager.whenSynced(block: () -> Unit) {
        lifecycleScope.launch {
            if (!synced) {
                suspendCancellableCoroutine {
                    if (synced) {
                        it.resumeWith(Result.success(Unit))
                    } else {
                        addOnNextSyncedCallback {
                            it.resumeWith(Result.success(Unit))
                        }
                    }
                }
            }
            block.invoke()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val fragment = this
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { PluginScreen(fragment) }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (!initialized) {
            initialized = true
            DataManager.whenSynced {
                synced = DataManager.getSyncedPluginSet()
                detected = DataManager.detectPlugins()
                updateState()
            }
        }
    }

    private fun refreshPreferencesWhenNeeded() {
        DataManager.whenSynced {
            val newDetected = DataManager.detectPlugins()
            if (detected != newDetected) {
                detected = newDetected
                updateState()
            }
        }
    }

    private fun updateState() {
        val ctx = context ?: return
        val (loaded, failed) = synced
        val loadedEntries = loaded.map {
            PluginEntry(
                pkg = it.packageName,
                title = it.name,
                summary = "${it.versionName}\n${it.description}",
            )
        }
        val failedEntries = failed.map { (packageName, reason) ->
            val summary = when (reason) {
                is PluginLoadFailed.DataDescriptorParseError -> {
                    ctx.getString(R.string.invalid_data_descriptor)
                }

                is PluginLoadFailed.MissingDataDescriptor -> {
                    ctx.getString(R.string.missing_data_descriptor)
                }

                PluginLoadFailed.MissingPluginDescriptor -> {
                    ctx.getString(R.string.missing_plugin_descriptor)
                }

                is PluginLoadFailed.PathConflict -> {
                    val owner = when (reason.existingSrc) {
                        FileSource.Main -> ctx.getString(R.string.main_program)
                        is FileSource.Plugin -> reason.existingSrc.descriptor.name
                    }
                    ctx.getString(R.string.path_conflict, reason.path, owner)
                }

                is PluginLoadFailed.PluginAPIIncompatible -> {
                    ctx.getString(R.string.incompatible_api, reason.api)
                }

                PluginLoadFailed.PluginDescriptorParseError -> {
                    ctx.getString(R.string.invalid_plugin_descriptor)
                }
            }
            PluginEntry(packageName, packageName, summary)
        }
        uiState = PluginUiState(
            ready = true,
            needsReload = synced != detected,
            loaded = loadedEntries,
            failed = failedEntries,
        )
    }

    override fun onResume() {
        super.onResume()
        requireContext().registerReceiver(packageChangeReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        })
        /**
         * [onResume] got called after [onCreatePreferences] when the fragment is created and
         * shown for the first time
         */
        if (firstRun) {
            firstRun = false
            return
        }
        // try refresh plugin list when the user navigate back from other apps
        refreshPreferencesWhenNeeded()
    }

    override fun onPause() {
        super.onPause()
        requireContext().unregisterReceiver(packageChangeReceiver)
    }

    @Composable
    private fun PluginScreen(fragment: PluginFragment) {
        val state = uiState
        MiuixSettingsPage(
            title = stringResource(R.string.plugins),
            onBack = { fragment.findNavController().popBackStack() },
        ) { padding ->
            SettingsLazyColumn(padding) {
                if (state.ready) {
                    if (state.needsReload) {
                        item(key = "reload") {
                            SettingsGroup {
                                ArrowPreference(
                                    title = stringResource(R.string.plugin_needs_reload),
                                    startAction = { SettingsSymbolIcon(MiuixIcons.Symbol.Info) },
                                    onClick = {
                                        DataManager.addOnNextSyncedCallback {
                                            synced = DataManager.getSyncedPluginSet()
                                            detected = DataManager.detectPlugins()
                                            updateState()
                                        }
                                        // DataManager.sync and restart fcitx
                                        FcitxDaemon.restartFcitx()
                                    },
                                )
                            }
                        }
                    }
                    if (state.loaded.isEmpty() && state.failed.isEmpty()) {
                        item(key = "empty") {
                            SettingsGroup {
                                BasicComponent(title = stringResource(R.string.no_plugins))
                            }
                        }
                    }
                    if (state.loaded.isNotEmpty()) {
                        item(key = "loaded") {
                            SettingsGroup(title = stringResource(R.string.plugins_loaded)) {
                                state.loaded.forEach { entry ->
                                    key(entry.pkg) {
                                        ArrowPreference(
                                            title = entry.title,
                                            summary = entry.summary,
                                            onClick = { startPluginAboutActivity(entry.pkg) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (state.failed.isNotEmpty()) {
                        item(key = "failed") {
                            SettingsGroup(title = stringResource(R.string.plugins_failed)) {
                                state.failed.forEach { entry ->
                                    key(entry.pkg) {
                                        ArrowPreference(
                                            title = entry.title,
                                            summary = entry.summary,
                                            onClick = { startPluginAboutActivity(entry.pkg) },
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

    private fun startPluginAboutActivity(pkg: String): Boolean {
        val ctx = requireContext()
        val pm = ctx.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                Intent(DataManager.PLUGIN_INTENT),
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            pm.queryIntentActivities(Intent(DataManager.PLUGIN_INTENT), PackageManager.MATCH_ALL)
        }.firstOrNull {
            it.activityInfo.packageName == pkg
        }?.also {
            ctx.startActivity(Intent().apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                component = ComponentName(it.activityInfo.packageName, it.activityInfo.name)
            })
        } ?: run {
            // fallback to settings app info page if activity not found
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                data = Uri.fromParts("package", pkg, null)
            })
        }
        return true
    }
}
