package io.github.rsgarrido.sazanami.ui.settings.editor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.ViewModelProvider
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.ui.theme.SazanamiTheme

/** Standalone inspection entry point registered by the debug manifest. */
class DefaultPlayerEditorInspectionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val sample = DefaultPlayerEditorInspectionFixture(getString(R.string.default_player_editor_fixture_name))
        val session = ViewModelProvider(this, DefaultPlayerEditorSession.factory(sample.draft))[
            DefaultPlayerEditorSession::class.java
        ]
        setContent {
            SazanamiTheme(darkTheme = isSystemInDarkTheme()) {
                DefaultPlayerEditorInspectionContent(session, sample, onClose = ::finish)
            }
        }
    }
}
