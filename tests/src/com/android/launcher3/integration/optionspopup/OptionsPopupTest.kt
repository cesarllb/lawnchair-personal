/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.android.apps.nexuslauncher.integration.optionspopup

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import androidx.test.platform.app.InstrumentationRegistry.getInstrumentation
import app.lawnchair.ui.popup.LauncherOptionsPopup
import app.lawnchair.ui.popup.toLauncherOptions
import app.lawnchair.ui.popup.toOptionOrderString
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.integration.util.LauncherActivityScenarioRule
import com.android.launcher3.views.AccessibilityActionsView
import com.android.launcher3.views.OptionsPopupView
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@MediumTest
@RunWith(AndroidJUnit4::class)
class OptionsPopupTest {
    @get:Rule
    val launcherActivity = LauncherActivityScenarioRule<Launcher>(getInstrumentation().targetContext)

    @Test
    fun appListIsOnlyOfferedAsAnAccessibilityAction() {
        launcherActivity.executeOnLauncher { launcher ->
            val appList = R.string.all_apps_button_label
            assertThat(OptionsPopupView.getOptions(launcher).map { it.labelRes })
                .doesNotContain(appList)

            val actions = requireNotNull(
                launcher.findViewById<AccessibilityActionsView>(R.id.accessibility_action_view),
            )
            val node = actions.createAccessibilityNodeInfo()
            assertThat(node.actionList.count { it.id == appList }).isEqualTo(1)
        }
    }

    @Test
    fun savedPopupOrdersKeepOtherSettingsAndDropBothAppListIdentifiers() {
        val saved = "-lock|+all_apps|+widgets|-enterAllApps|all_apps|+home_settings"
        assertThat(saved.toLauncherOptions().toOptionOrderString())
            .isEqualTo("-lock|+widgets|+home_settings")
        assertThat(LauncherOptionsPopup.DEFAULT_ORDER.map { it.identifier })
            .containsNoneOf("all_apps", "enterAllApps")
    }
}
