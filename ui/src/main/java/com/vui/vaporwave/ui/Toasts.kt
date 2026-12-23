package com.vui.vaporwave.ui

import android.content.Context
import android.widget.Toast

/** The confirmation shown wherever a track is added to the play queue. */
fun Context.showAddedToQueueToast() {
    Toast.makeText(this, "Added to queue", Toast.LENGTH_SHORT).show()
}
