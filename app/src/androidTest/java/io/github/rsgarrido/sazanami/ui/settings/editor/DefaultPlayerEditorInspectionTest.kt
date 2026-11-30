package io.github.rsgarrido.sazanami.ui.settings.editor

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.labelRes
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DefaultPlayerEditorInspectionTest {
    @get:Rule val compose = createAndroidComposeRule<DefaultPlayerEditorInspectionActivity>()

    @Test fun debugActivityUsesTheEditorAndRetainsItsInMemoryDraftWithoutSaveActions() {
        val name = compose.activity.getString(R.string.default_player_editor_fixture_name)
        val unsaved = compose.activity.getString(R.string.default_player_editor_unsaved)
        val pureBlack = compose.activity.getString(ModernBackgroundStyle.PURE_BLACK.labelRes)
        compose.onNodeWithText(name).assertIsDisplayed()
        compose.onNodeWithText(unsaved).assertDoesNotExist()
        compose.onNodeWithTag("default_player_editor_move_up_progress").performScrollTo().performClick()
        compose.onNodeWithTag("default_player_editor_move_up_progress").performScrollTo().assertIsNotEnabled()
        selectCategory(DefaultPlayerEditorCategory.Visibility)
        compose.onNodeWithTag("default_player_editor_visibility_artist").performScrollTo()
            .assertIsOn().performClick().assertIsOff()
        selectCategory(DefaultPlayerEditorCategory.Appearance)
        compose.onNodeWithText(pureBlack).performScrollTo().performClick()
        compose.onNodeWithText(unsaved).assertIsDisplayed()

        compose.activityRule.scenario.recreate()
        compose.onNodeWithText(name).assertIsDisplayed()
        compose.onNodeWithText(unsaved).assertIsDisplayed()
        compose.onNodeWithTag("default_player_editor_apply").assertDoesNotExist()
        compose.onNodeWithTag("default_player_editor_save_as_new").assertDoesNotExist()
        selectCategory(DefaultPlayerEditorCategory.Visibility)
        compose.onNodeWithTag("default_player_editor_visibility_artist").performScrollTo().assertIsOff()
        selectCategory(DefaultPlayerEditorCategory.Layout)
        compose.onNodeWithTag("default_player_editor_move_up_progress").performScrollTo().assertIsNotEnabled()

        val discard = compose.activity.getString(R.string.default_player_editor_discard)
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNode(hasClickAction() and hasText(discard) and hasAnyAncestor(isDialog())).performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.activityRule.scenario.state == Lifecycle.State.DESTROYED
        }
    }

    private fun selectCategory(category: DefaultPlayerEditorCategory) {
        compose.onNodeWithTag("default_player_editor_category_${category.name}")
            .performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }
    }
}
