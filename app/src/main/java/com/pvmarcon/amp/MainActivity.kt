package com.pvmarcon.amp

import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pvmarcon.amp.ui.AmpAppViewModel
import com.pvmarcon.amp.ui.locale.AppLocaleHelper
import com.pvmarcon.amp.ui.navigation.AmpAppRoot
import com.pvmarcon.amp.ui.theme.AmpTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            val appViewModel: AmpAppViewModel = hiltViewModel()
            val dynamicPalette by appViewModel.dynamicPalette.collectAsStateWithLifecycle()

            AmpTheme(dynamicPalette = dynamicPalette) {
                AmpAppRoot(viewModel = appViewModel)
            }
        }
    }
}
