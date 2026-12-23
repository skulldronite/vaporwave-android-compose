package com.vui.vaporwave.service

/** The custom session commands and the argument and metadata keys shared by the UI and the playback service. */
object PlaybackCommands {
    const val COMMAND_EQ_APPLY = "com.vui.vaporwave.eq.APPLY"
    const val EXTRA_EQ_ENABLED = "enabled"
    const val EXTRA_EQ_GAINS = "gains"
    const val COMMAND_QUEUE_ADD = "com.vui.vaporwave.queue.ADD"
    const val COMMAND_QUEUE_MOVE = "com.vui.vaporwave.queue.MOVE"
    const val EXTRA_QUEUE_MEDIA_ID = "mediaId"
    const val EXTRA_QUEUE_URI = "uri"
    const val EXTRA_QUEUE_TITLE = "title"
    const val EXTRA_QUEUE_ARTIST = "artist"
    const val EXTRA_QUEUE_ALBUM = "album"
    const val EXTRA_QUEUE_ARTWORK = "artwork"
    const val EXTRA_QUEUE_FROM = "from"
    const val EXTRA_QUEUE_TO = "to"

    /** MediaMetadata extra flagging an item that was added through "Add to Queue". */
    const val EXTRA_USER_QUEUED = "com.vui.vaporwave.userQueued"

    /** MediaMetadata extra giving every queued item a unique, reorder-proof identity. */
    const val EXTRA_QUEUE_UID = "com.vui.vaporwave.queueUid"
}
