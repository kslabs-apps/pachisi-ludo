package com.ks.ludo

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import com.ks.ludo.ui.SettingsCard
import com.ks.utility.appupdate.GitHubRepo
import com.ks.utility.appupdate.UpdateEngine
import com.ks.utility.appupdate.UpdatePlatform
import com.ks.utility.appupdate.UpdateStore
import com.ks.utility.appupdate.ui.AndroidUpdateInstall
import com.ks.utility.appupdate.ui.HttpsUpdates
import com.ks.utility.appupdate.ui.SharedAppUpdates
import com.ks.utility.appupdate.ui.UpdatePopup
import com.ks.utility.appupdate.ui.UpdatesSection

/**
 * ks-utility's shared updater (its `specs/app-update.md`), in the GitHub build only; one for the process.
 * It is off until the person turns it on or presses the button, and a DEV build asks nobody. The Google
 * Play build has an empty class of the same name in its place (`src/play`).
 */
class Updater(app: Context, isPlaying: () -> Boolean) {
    private val install = AndroidUpdateInstall(app)
    private val updates = SharedAppUpdates(
        UpdateEngine(
            repo = checkNotNull(GitHubRepo.parse("kslabs-apps/pachisi-ludo")), app = "pachisi-ludo", platform = UpdatePlatform.ANDROID,
            currentVersion = if (BuildConfig.DEV) "${BuildConfig.VERSION_NAME}-dev" else BuildConfig.VERSION_NAME,
            store = PreferencesStore(app), http = HttpsUpdates(),
        ),
        install, isBusy = isPlaying,
    )

    /** In `onCreate`: the system's windows open from [activity]. */
    fun attach(activity: Activity) = install.attach(activity)

    /** The first screen of a new opening is drawn (not after a rotation). */
    fun onOpened() = updates.onAppOpened()

    fun onForeground() = updates.onForeground()

    /** In Settings. */
    @Composable
    fun Section() = SettingsCard { UpdatesSection(updates) }

    /** At the root of the app. */
    @Composable
    fun Popup() = UpdatePopup(updates, stringResource(R.string.app_name))

    private class PreferencesStore(app: Context) : UpdateStore {
        private val prefs = app.getSharedPreferences("updates", Context.MODE_PRIVATE)
        override fun get(key: String): String? = prefs.getString(key, null)
        override fun put(key: String, value: String?) = prefs.edit { putString(key, value) }
    }
}
