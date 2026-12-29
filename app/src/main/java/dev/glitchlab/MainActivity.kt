package dev.glitchlab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.glitchlab.theme.GlitchLabTheme
import dev.glitchlab.ui.EditorRoot
import dev.glitchlab.ui.EditorViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: EditorViewModel = viewModel(factory = viewModelFactory {
                initializer {
                    EditorViewModel(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!)
                }
            })
            val settings by vm.settings.collectAsStateWithLifecycle()
            GlitchLabTheme(settings) { EditorRoot(vm) }
        }
    }
}