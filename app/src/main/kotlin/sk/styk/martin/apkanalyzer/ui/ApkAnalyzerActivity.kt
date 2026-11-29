package sk.styk.martin.apkanalyzer.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ApkAnalyzerActivity : ComponentActivity() {
    private val viewModel: ApkAnalyzerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installAnimatedSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            splashScreen.KeepOnScreenWhile(state is ApkAnalyzerState.Loading)
            ApkAnalyzerThemeHost(state = state) {
                ApkAnalyzerApp(
                    isWhatChangedEnabled = (state as? ApkAnalyzerState.Data)?.isWhatChangedEnabled == true,
                    events = viewModel.events,
                    onAction = viewModel::onAction,
                    onBackAtRoot = ::finish,
                )
            }
        }
    }
}
