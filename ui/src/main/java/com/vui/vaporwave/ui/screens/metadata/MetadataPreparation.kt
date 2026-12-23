package com.vui.vaporwave.ui.screens.metadata

import com.vui.vaporwave.data.tagging.MetadataPreparation
import kotlinx.coroutines.CancellationException
import java.io.IOException

internal suspend fun MetadataFormState.prepareForSave(): MetadataPreparation =
    try {
        MetadataPreparation.Ready(toFields())
    } catch (error: CancellationException) {
        throw error
    } catch (error: IOException) {
        MetadataPreparation.Failed("Couldn't prepare the artwork. Please choose another image.", error)
    } catch (error: IllegalStateException) {
        MetadataPreparation.Failed("The selected artwork is no longer available. Please choose it again.", error)
    } catch (error: OutOfMemoryError) {
        MetadataPreparation.Failed("The selected artwork is too large. Please choose a smaller image.", error)
    }
