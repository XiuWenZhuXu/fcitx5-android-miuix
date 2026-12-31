/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import arrow.core.getOrElse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.FcitxAPI
import org.fcitx.fcitx5.android.core.RawConfig
import org.fcitx.fcitx5.android.daemon.FcitxConnection
import org.fcitx.fcitx5.android.ui.common.withLoadingDialog
import org.fcitx.fcitx5.android.ui.main.MainViewModel
import org.fcitx.fcitx5.android.ui.main.settings.miuix.FcitxConfigScreen
import org.fcitx.fcitx5.android.ui.main.settings.miuix.MiuixSettingsPage
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsGroup
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsLazyColumn
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor
import org.fcitx.fcitx5.android.utils.navigateWithAnim
import top.yukonga.miuix.kmp.basic.BasicComponent

abstract class FcitxPreferenceFragment : Fragment() {
    abstract fun getPageTitle(): String
    abstract suspend fun obtainConfig(fcitx: FcitxAPI): RawConfig
    abstract suspend fun saveConfig(fcitx: FcitxAPI, newConfig: RawConfig)

    private sealed interface LoadState {
        data object Loading : LoadState
        data object Failed : LoadState
        data class Loaded(
            val raw: RawConfig,
            val topLevel: ConfigDescriptor.ConfigTopLevelDef,
        ) : LoadState
    }

    private var loadState by mutableStateOf<LoadState>(LoadState.Loading)
    private var configVersion by mutableIntStateOf(0)
    private var rawConfig: RawConfig? = null
    private var loadStarted = false
    private var resolvedTitle by mutableStateOf("")

    private val supervisorJob = SupervisorJob()
    private val scope = CoroutineScope(supervisorJob)

    private val viewModel: MainViewModel by activityViewModels()

    private val fcitx: FcitxConnection
        get() = viewModel.fcitx

    private fun save() {
        val raw = rawConfig ?: return
        // launch "saveConfig" job under supervisorJob scope
        scope.launch {
            fcitx.runOnReady {
                saveConfig(this, raw["cfg"])
            }
        }
    }

    private fun handleBack() {
        val context = context ?: return
        lifecycleScope.withLoadingDialog(context, R.string.saving) {
            // complete the parent job and wait all "saveConfig" jobs to finish
            supervisorJob.complete()
            supervisorJob.join()
            scope.cancel()
            findNavController().popBackStack()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requireActivity().onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                // prevent "back" from navigating away from this Fragment when it's still saving
                override fun handleOnBackPressed() {
                    handleBack()
                }
            }
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val fragment = this
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val title = resolvedTitle
                when (val state = loadState) {
                    LoadState.Loading -> MiuixSettingsPage(
                        title = title,
                        onBack = { fragment.handleBack() },
                    ) { padding ->
                        SettingsLazyColumn(padding) {}
                    }

                    LoadState.Failed -> MiuixSettingsPage(
                        title = title,
                        onBack = { fragment.handleBack() },
                    ) { padding ->
                        SettingsLazyColumn(padding) {
                            item(key = "failed") {
                                SettingsGroup {
                                    BasicComponent(
                                        title = stringResource(R.string.config_addon_not_loaded)
                                    )
                                }
                            }
                        }
                    }

                    is LoadState.Loaded -> FcitxConfigScreen(
                        title = title,
                        raw = state.raw,
                        topLevel = state.topLevel,
                        version = configVersion,
                        onBack = { fragment.handleBack() },
                        onChanged = {
                            configVersion += 1
                            save()
                        },
                        onNavigate = { route ->
                            fragment.findNavController().navigateWithAnim(route)
                        },
                        listenListResult = { key, onResult ->
                            fragment.parentFragmentManager.setFragmentResultListener(
                                key,
                                fragment
                            ) { _, bundle ->
                                onResult(bundle)
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // make sure to load config only once since `onViewCreated` is also called on Fragment resume
        if (!loadStarted) {
            loadStarted = true
            loadConfig()
        }
    }

    private fun loadConfig() {
        val context = context ?: return
        lifecycleScope.withLoadingDialog(context) {
            val raw = fcitx.runOnReady { obtainConfig(this) }
            val cfg = raw.findByName("cfg")
            val desc = raw.findByName("desc")
            loadState = if (cfg != null && desc != null) {
                val topLevel = runCatching {
                    ConfigDescriptor.parseTopLevel(desc).getOrElse { throw it }
                }.getOrNull()
                if (topLevel != null) {
                    rawConfig = raw
                    LoadState.Loaded(raw, topLevel)
                } else {
                    LoadState.Failed
                }
            } else {
                LoadState.Failed
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (resolvedTitle.isEmpty()) {
            resolvedTitle = getPageTitle()
        }
        viewModel.setToolbarTitle(resolvedTitle)
    }
}
