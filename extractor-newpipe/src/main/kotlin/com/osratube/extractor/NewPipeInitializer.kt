package com.osratube.extractor

import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.Localization

object NewPipeInitializer {
    fun initialize(languageCode: String = "en") {
        val code = languageCode.ifBlank { "en" }
        NewPipe.init(
            AppDownloader.init(),
            Localization(code)
        )
    }
}
