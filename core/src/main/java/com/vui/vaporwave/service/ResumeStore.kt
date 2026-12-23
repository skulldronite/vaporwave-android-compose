package com.vui.vaporwave.service

import android.content.Context
import androidx.core.content.edit
import java.util.concurrent.atomic.AtomicLong

/** The saved queue on disk, in its own small preferences file so it never touches the app's other settings. */
internal class ResumeStore(
    context: Context,
) {
    private val prefs = context.getSharedPreferences("playback_resume", Context.MODE_PRIVATE)

    private val revision = AtomicLong()
    private var savedRevision = 0L

    fun nextRevision(): Long = revision.incrementAndGet()

    /** A delayed background write must not replace a newer final snapshot. */
    @Synchronized
    fun save(
        snapshot: ResumeSnapshot,
        revision: Long = nextRevision(),
    ) {
        if (revision < savedRevision) return
        prefs.edit { putString(KEY_QUEUE, ResumeCodec.encode(snapshot)) }
        savedRevision = revision
    }

    fun load(): ResumeSnapshot? = prefs.getString(KEY_QUEUE, null)?.let(ResumeCodec::decode)

    private companion object {
        const val KEY_QUEUE = "queue_json"
    }
}
