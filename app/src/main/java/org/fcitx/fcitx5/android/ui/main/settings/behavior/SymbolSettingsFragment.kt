/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2025 Fcitx5 for Android Contributors
 */

package org.fcitx.fcitx5.android.ui.main.settings.behavior

import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.ui.main.settings.miuix.MiuixManagedPreferenceFragment

class SymbolSettingsFragment : MiuixManagedPreferenceFragment(
    AppPrefs.getInstance().symbols,
    R.string.emoji_and_symbols,
)
