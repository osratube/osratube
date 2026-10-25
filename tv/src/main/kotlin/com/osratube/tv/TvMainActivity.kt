package com.osratube.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.osratube.tv.ui.theme.OsraTubeTvTheme

class TvMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OsraTubeTvTheme {
                TvApp()
            }
        }
    }
}
