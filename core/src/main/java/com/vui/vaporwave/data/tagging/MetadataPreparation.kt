package com.vui.vaporwave.data.tagging

/** Preparing artwork must finish successfully before a metadata write or permission request begins. */
sealed interface MetadataPreparation {
    data class Ready(
        val fields: MetadataFields,
    ) : MetadataPreparation

    data class Failed(
        val message: String,
        val cause: Throwable,
    ) : MetadataPreparation
}
