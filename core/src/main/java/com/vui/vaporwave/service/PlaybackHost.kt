package com.vui.vaporwave.service

import android.content.Intent

/** What the playback code needs from the application that hosts it. The Application class implements it. */
interface PlaybackHost {
    /** One shared loader, so a cover prewarmed for the notification is found in the same cache. */
    val notificationBitmapLoader: ContentUriBitmapLoader

    /** Opens the player, for a tap on the media notification. */
    fun playerIntent(): Intent
}
