/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.ui.main

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.ui.main.settings.SettingsRoute
import org.fcitx.fcitx5.android.ui.main.settings.miuix.MiuixSettingsPage
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsGroup
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsLazyColumn
import org.fcitx.fcitx5.android.ui.main.settings.miuix.SettingsSymbolIcon
import org.fcitx.fcitx5.android.utils.Const
import org.fcitx.fcitx5.android.utils.navigateWithAnim
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppData
import top.yukonga.miuix.kmp.icon.symbol.Clipboard
import top.yukonga.miuix.kmp.icon.symbol.Install
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Maintenance
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Smile
import top.yukonga.miuix.kmp.icon.symbol.TextInput
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MainFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val fragment = this
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                MainSettingsScreen(fragment)
            }
        }
    }

    @Composable
    private fun MainSettingsScreen(fragment: MainFragment) {
        val context = LocalContext.current
        MiuixSettingsPage(
            title = stringResource(R.string.app_name),
            actions = {
                OverlayIconDropdownMenu(
                    entry = DropdownEntry(
                        listOf(
                            DropdownItem(
                                text = stringResource(R.string.faq),
                                onClick = {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(Const.faqUrl))
                                    )
                                },
                            ),
                            DropdownItem(
                                text = stringResource(R.string.developer),
                                onClick = { fragment.navigateWithAnim(SettingsRoute.Developer) },
                            ),
                            DropdownItem(
                                text = stringResource(R.string.about),
                                onClick = { fragment.navigateWithAnim(SettingsRoute.About) },
                            ),
                        )
                    ),
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
                        contentDescription = "More",
                        modifier = Modifier.size(24.dp),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
            },
        ) { padding ->
            SettingsLazyColumn(padding) {
                item(key = "fcitx") {
                    SettingsGroup(title = "Fcitx") {
                        MainDestinationRow(
                            R.string.global_options,
                            MiuixIcons.Symbol.Tune,
                        ) { fragment.navigateWithAnim(SettingsRoute.GlobalConfig) }
                        MainDestinationRow(
                            R.string.input_methods,
                            MiuixIcons.Symbol.TextInput,
                        ) { fragment.navigateWithAnim(SettingsRoute.InputMethodList) }
                        MainDestinationRow(
                            R.string.addons,
                            MiuixIcons.Symbol.AppData,
                        ) { fragment.navigateWithAnim(SettingsRoute.AddonList) }
                    }
                }
                item(key = "android") {
                    SettingsGroup(title = "Android") {
                        MainDestinationRow(
                            R.string.theme,
                            MiuixIcons.Symbol.Theme,
                        ) { fragment.navigateWithAnim(SettingsRoute.Theme) }
                        MainDestinationRow(
                            R.string.virtual_keyboard,
                            MiuixIcons.Symbol.Keyboard,
                        ) { fragment.navigateWithAnim(SettingsRoute.VirtualKeyboard) }
                        MainDestinationRow(
                            R.string.candidates_window,
                            MiuixIcons.Symbol.ListView,
                        ) { fragment.navigateWithAnim(SettingsRoute.CandidatesWindow) }
                        MainDestinationRow(
                            R.string.clipboard,
                            MiuixIcons.Symbol.Clipboard,
                        ) { fragment.navigateWithAnim(SettingsRoute.Clipboard) }
                        MainDestinationRow(
                            R.string.emoji_and_symbols,
                            MiuixIcons.Symbol.Smile,
                        ) { fragment.navigateWithAnim(SettingsRoute.Symbol) }
                        MainDestinationRow(
                            R.string.plugins,
                            MiuixIcons.Symbol.Install,
                        ) { fragment.navigateWithAnim(SettingsRoute.Plugin) }
                        MainDestinationRow(
                            R.string.advanced,
                            MiuixIcons.Symbol.Maintenance,
                        ) { fragment.navigateWithAnim(SettingsRoute.Advanced) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainDestinationRow(
    @StringRes title: Int,
    symbol: VariableSymbol,
    onClick: () -> Unit,
) {
    ArrowPreference(
        title = stringResource(title),
        startAction = { SettingsSymbolIcon(symbol) },
        onClick = onClick,
    )
}
