package com.ks.ludo

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable

/** The Google Play build has no updater: Play updates it, and it asks for no permission, not even the internet. */
@Suppress("UNUSED_PARAMETER")
class Updater(app: Context, isPlaying: () -> Boolean) {
    fun attach(activity: Activity) = Unit

    fun onOpened() = Unit

    fun onForeground() = Unit

    @Composable
    fun Section() = Unit

    @Composable
    fun Popup() = Unit
}
