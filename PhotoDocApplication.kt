package com.photodocpro.app

import android.app.Application
import com.photodocpro.app.data.AppSettings
import com.photodocpro.app.data.DocumentRepository
import com.photodocpro.app.ocr.OcrManager

/** Holds the few app-wide singletons so every ViewModel shares the same repository and OCR engines. */
class PhotoDocApplication : Application() {
    val settings: AppSettings by lazy { AppSettings(this) }
    val repository: DocumentRepository by lazy { DocumentRepository(this) }
    val ocrManager: OcrManager by lazy { OcrManager(this) }
}
