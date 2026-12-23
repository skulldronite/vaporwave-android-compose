package com.vui.vaporwave.service.engine

import android.app.Activity
import android.app.Application
import android.content.Intent
import com.vui.vaporwave.service.ContentUriBitmapLoader
import com.vui.vaporwave.service.PlaybackHost

/** Stands in for the app's Application class, which the playback service asks for its host. */
class TestHostApplication :
    Application(),
    PlaybackHost {
    override val notificationBitmapLoader: ContentUriBitmapLoader by lazy { ContentUriBitmapLoader(this) }

    override fun playerIntent(): Intent = Intent(this, TestHostActivity::class.java)
}

/** Keeps the test app in the foreground while the service tests start playback. */
class TestHostActivity : Activity()
