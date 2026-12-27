package com.osratube.tv

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.getDatabase
import com.osratube.data.manager.OnboardingManager
import com.osratube.data.manager.TimeLimitManager
import com.osratube.data.security.PinManager
import com.osratube.data.security.ProfilePinManager
import com.osratube.extractor.NewPipeInitializer
import com.osratube.tv.core.TvLocaleManager
import com.osratube.tv.data.TvSharedPreferencesStore
import com.osratube.tv.player.TvPlayerDiagnostics
import com.osratube.tv.player.TvSponsorBlockManager
import com.osratube.tv.ui.theme.OsraTubeTvTheme

class TvMainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val wrapped = TvLocaleManager.storedLanguage(newBase)
            ?.let { code -> TvLocaleManager.wrap(newBase, code) }
            ?: newBase
        super.attachBaseContext(wrapped)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        NewPipeInitializer.initialize(TvLocaleManager.currentLanguage(this))
        TvPlayerDiagnostics.installExtractionPathLogger(this)

        val database = AppDatabase.getDatabase(this)
        val settingsStore = TvSharedPreferencesStore(this, "osratube_tv_settings")
        val services = TvServices(
            database = database,
            pinManager = PinManager(
                store = TvSharedPreferencesStore(this, "osratube_tv_security"),
                createDefaultPin = false,
            ),
            profilePinManager = ProfilePinManager(
                TvSharedPreferencesStore(this, "osratube_tv_profile_security"),
            ),
            onboardingManager = OnboardingManager(
                TvSharedPreferencesStore(this, "osratube_tv_onboarding"),
            ),
            localeManager = TvLocaleManager(this),
            timeLimitManager = TimeLimitManager(
                store = TvSharedPreferencesStore(this, "osratube_tv_timelimit"),
            ),
            sponsorBlockManager = TvSponsorBlockManager(settingsStore),
            settingsStore = settingsStore,
        )

        setContent {
            OsraTubeTvTheme {
                TvApp(services)
            }
        }
    }
}
