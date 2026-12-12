package com.photodocpro.app.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.photodocpro.app.PhotoDocApplication
import com.photodocpro.app.data.DocFormat
import com.photodocpro.app.data.DocRecord
import com.photodocpro.app.export.ExportOptions
import com.photodocpro.app.export.PageSizeOption
import com.photodocpro.app.format.DocumentContent
import com.photodocpro.app.format.TextFormatter
import com.photodocpro.app.ocr.OcrException
import com.photodocpro.app.ocr.OcrLanguage
import com.photodocpro.app.util.EditParams
import com.photodocpro.app.util.EnhanceMode
import com.photodocpro.app.util.FileUtils
import com.photodocpro.app.util.ImageLoader
import com.photodocpro.app.util.ImageProcessor
import com.photodocpro.app.util.NormRect
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ImageState {
    data object Empty : ImageState
    data object Loading : ImageState
    data object Ready : ImageState
    data class Error(val message: String) : ImageState
}

sealed interface OcrState {
    data object Idle : OcrState
    data class Running(val message: String) : OcrState
    data class NeedsPack(val language: OcrLanguage, val missing: List<String>) : OcrState
    data class Downloading(val progress: Float) : OcrState
    data class Error(val message: String) : OcrState
}

sealed interface ExportState {
    data object Idle : ExportState
    data object Running : ExportState
    data class Error(val message: String) : ExportState
}

sealed interface ScanEvent {
    data object OpenEditImage : ScanEvent
    data object OpenEditor : ScanEvent
    data class OpenDocument(val id: String) : ScanEvent
    data class Message(val text: String) : ScanEvent
}

/** The document being edited. [revision] changes whenever the text is replaced from outside the editor. */
data class Draft(
    val content: DocumentContent,
    val original: DocumentContent,
    val sourceNote: String,
    val editingRecord: DocRecord?,
    val revision: Int
)

/**
 * Drives the whole scan pipeline: load image -> edit (rotate / crop / enhance) -> OCR ->
 * format -> edit text -> export.
 */
class ScanViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PhotoDocApplication
    private val ocr = app.ocrManager
    private val repository = app.repository
    private val settings = app.settings

    private var source: Bitmap? = null
    private var ocrJob: Job? = null
    private var revisionCounter = 0

    private val _imageState = MutableStateFlow<ImageState>(ImageState.Empty)
    val imageState: StateFlow<ImageState> = _imageState.asStateFlow()

    private val _preview = MutableStateFlow<Bitmap?>(null)
    val preview: StateFlow<Bitmap?> = _preview.asStateFlow()

    private val _levels = MutableStateFlow(0 to 255)
    val levels: StateFlow<Pair<Int, Int>> = _levels.asStateFlow()

    private val _params = MutableStateFlow(EditParams())
    val params: StateFlow<EditParams> = _params.asStateFlow()

    private val _language = MutableStateFlow(settings.ocrLanguage)
    val language: StateFlow<OcrLanguage> = _language.asStateFlow()

    private val _ocrState = MutableStateFlow<OcrState>(OcrState.Idle)
    val ocrState: StateFlow<OcrState> = _ocrState.asStateFlow()

    private val _processedPreview = MutableStateFlow<Bitmap?>(null)
    val processedPreview: StateFlow<Bitmap?> = _processedPreview.asStateFlow()

    private val _draft = MutableStateFlow<Draft?>(null)
    val draft: StateFlow<Draft?> = _draft.asStateFlow()

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    private val _events = Channel<ScanEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val savedFormats: Set<DocFormat> get() = settings.exportFormats
    val savedPageSize: PageSizeOption get() = settings.pageSize

    // ------------------------------------------------------------------ image loading

    fun loadImage(uri: Uri) {
        if (_imageState.value is ImageState.Loading) return
        viewModelScope.launch {
            _imageState.value = ImageState.Loading
            try {
                val loaded = withContext(Dispatchers.IO) {
                    ImageLoader.decode(getApplication<Application>(), uri)
                }
                val prepared = withContext(Dispatchers.Default) {
                    val small = ImageProcessor.scaleDown(loaded, ImageProcessor.PREVIEW_SIDE)
                    val lv = ImageProcessor.autoLevels(small)
                    Triple(small, lv[0], lv[1])
                }
                source = loaded
                _preview.value = prepared.first
                _levels.value = prepared.second to prepared.third
                _params.value = EditParams()
                _ocrState.value = OcrState.Idle
                _processedPreview.value = null
                _imageState.value = ImageState.Ready
                _events.trySend(ScanEvent.OpenEditImage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                _imageState.value = ImageState.Error(e.message ?: "The image could not be loaded.")
            } catch (e: OutOfMemoryError) {
                _imageState.value = ImageState.Error("The image is too large to open on this device.")
            }
        }
    }

    fun dismissImageError() {
        if (_imageState.value is ImageState.Error) {
            _imageState.value = if (source != null) ImageState.Ready else ImageState.Empty
        }
    }

    fun postMessage(text: String) {
        _events.trySend(ScanEvent.Message(text))
    }

    // ------------------------------------------------------------------ image editing

    fun rotate(deltaDegrees: Int) {
        val p = _params.value
        // Rotating changes the image geometry, so the crop frame is reset to the full image.
        _params.value = p.copy(rotation = ((p.rotation + deltaDegrees) % 360 + 360) % 360, crop = NormRect.FULL)
    }

    fun setCrop(rect: NormRect) {
        _params.value = _params.value.copy(crop = rect)
    }

    fun setMode(mode: EnhanceMode) {
        _params.value = _params.value.copy(mode = mode)
    }

    fun setContrast(value: Float) {
        _params.value = _params.value.copy(contrast = value)
    }

    fun setBrightness(value: Float) {
        _params.value = _params.value.copy(brightness = value)
    }

    fun resetEdits() {
        _params.value = EditParams()
    }

    fun setLanguage(language: OcrLanguage) {
        _language.value = language
        settings.ocrLanguage = language
    }

    /** Renders exactly what OCR will read so the user can check the crop and enhancement. */
    fun showProcessedPreview() {
        val src = source ?: return
        viewModelScope.launch {
            try {
                val (low, high) = _levels.value
                val processed = withContext(Dispatchers.Default) {
                    val full = ImageProcessor.process(src, _params.value, low, high)
                    val small = ImageProcessor.scaleDown(full, 1600)
                    if (small !== full) full.recycle()
                    small
                }
                _processedPreview.value = processed
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                postMessage("Not enough memory to preview this image.")
            }
        }
    }

    fun clearProcessedPreview() {
        _processedPreview.value = null
    }

    // ------------------------------------------------------------------ OCR

    fun startOcr() {
        val src = source ?: return
        val state = _ocrState.value
        if (state is OcrState.Running || state is OcrState.Downloading) return
        val language = _language.value

        ocrJob = viewModelScope.launch {
            _ocrState.value = OcrState.Running("Checking language data…")
            try {
                val missing = ocr.missingPacks(language)
                if (missing.isNotEmpty()) {
                    _ocrState.value = OcrState.NeedsPack(language, missing)
                    return@launch
                }
                runOcr(src, language)
            } catch (e: CancellationException) {
                throw e
            } catch (e: OcrException) {
                _ocrState.value = OcrState.Error(e.message ?: "Text recognition failed.")
            } catch (e: Exception) {
                _ocrState.value = OcrState.Error("Something went wrong while reading the image: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun downloadLanguagePack() {
        val src = source ?: return
        val needs = _ocrState.value as? OcrState.NeedsPack ?: return

        ocrJob = viewModelScope.launch {
            _ocrState.value = OcrState.Downloading(0f)
            try {
                ocr.tessData.download(needs.missing) { progress ->
                    _ocrState.value = OcrState.Downloading(progress)
                }
                runOcr(src, needs.language)
            } catch (e: CancellationException) {
                throw e
            } catch (e: OcrException) {
                _ocrState.value = OcrState.Error(e.message ?: "Text recognition failed.")
            } catch (e: UnknownHostException) {
                _ocrState.value = OcrState.Error(
                    "No internet connection. The Tamil language pack is a one-time download " +
                        "(about 2 MB); connect to the internet and try again."
                )
            } catch (e: SocketTimeoutException) {
                _ocrState.value = OcrState.Error("The download timed out. Check your connection and try again.")
            } catch (e: IOException) {
                _ocrState.value = OcrState.Error(e.message ?: "The language pack could not be downloaded.")
            } catch (e: Exception) {
                _ocrState.value = OcrState.Error("Something went wrong: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    private suspend fun runOcr(src: Bitmap, language: OcrLanguage) {
        _ocrState.value = OcrState.Running("Preparing image…")
        val (low, high) = _levels.value
        val processed = withContext(Dispatchers.Default) {
            ImageProcessor.process(src, _params.value, low, high)
        }
        try {
            _ocrState.value = OcrState.Running("Reading text…")
            val result = ocr.recognize(processed, language)
            _ocrState.value = OcrState.Running("Formatting document…")
            val formatted = withContext(Dispatchers.Default) { TextFormatter.format(result) }

            val confidenceNote = result.confidence?.let { " · ${it}% confidence" }.orEmpty()
            revisionCounter++
            _draft.value = Draft(
                content = formatted,
                original = formatted,
                sourceNote = "Read with ${result.engineName}$confidenceNote",
                editingRecord = null,
                revision = revisionCounter
            )
            _ocrState.value = OcrState.Idle
            _events.trySend(ScanEvent.OpenEditor)
        } finally {
            processed.recycle()
        }
    }

    fun cancelOcr() {
        ocr.cancel()
        ocrJob?.cancel()
        ocrJob = null
        _ocrState.value = OcrState.Idle
    }

    fun dismissOcrState() {
        val state = _ocrState.value
        if (state is OcrState.Error || state is OcrState.NeedsPack) _ocrState.value = OcrState.Idle
    }

    // ------------------------------------------------------------------ editing text

    fun updateDraft(title: String? = null, date: String? = null, body: String? = null) {
        val d = _draft.value ?: return
        _draft.value = d.copy(
            content = d.content.copy(
                title = title ?: d.content.title,
                date = date ?: d.content.date,
                body = body ?: d.content.body
            )
        )
    }

    fun resetDraftToOcr() {
        val d = _draft.value ?: return
        revisionCounter++
        _draft.value = d.copy(content = d.original, revision = revisionCounter)
    }

    /** Re-opens a saved document in the editor. */
    fun openForEditing(recordId: String) {
        viewModelScope.launch {
            val record = repository.find(recordId)
            val content = repository.loadContent(recordId)
            if (record == null || content == null) {
                postMessage("This document cannot be edited because its text was not saved.")
                return@launch
            }
            revisionCounter++
            _draft.value = Draft(
                content = content,
                original = content,
                sourceNote = "Editing saved document",
                editingRecord = record,
                revision = revisionCounter
            )
            _events.trySend(ScanEvent.OpenEditor)
        }
    }

    // ------------------------------------------------------------------ export

    fun suggestedExportName(): String {
        val d = _draft.value ?: return FileUtils.defaultDocumentName()
        d.editingRecord?.let { return it.name }
        val title = d.content.title.trim()
        return if (title.isEmpty() || title == TextFormatter.DEFAULT_TITLE) {
            FileUtils.defaultDocumentName()
        } else {
            FileUtils.sanitizeFileName(title, FileUtils.defaultDocumentName())
        }
    }

    fun export(
        name: String,
        formats: Set<DocFormat>,
        pageSize: PageSizeOption,
        replaceOriginal: Boolean
    ) {
        val d = _draft.value ?: return
        if (_exportState.value is ExportState.Running) return
        if (d.content.title.isBlank() && d.content.body.isBlank()) {
            _exportState.value = ExportState.Error("There is no text to export. Add some text first.")
            return
        }
        if (formats.isEmpty()) {
            _exportState.value = ExportState.Error("Choose at least one file format.")
            return
        }

        viewModelScope.launch {
            _exportState.value = ExportState.Running
            try {
                settings.pageSize = pageSize
                settings.exportFormats = formats
                val options = ExportOptions(pageSize)
                val created = ArrayList<DocRecord>()
                for (format in DocFormat.entries) {
                    if (format !in formats) continue
                    val replacing = d.editingRecord?.takeIf { replaceOriginal && it.format == format }
                    created.add(repository.create(d.content, name, format, options, replacing))
                }
                _exportState.value = ExportState.Idle
                val first = created.firstOrNull { it.format == DocFormat.PDF } ?: created.first()
                _events.trySend(ScanEvent.OpenDocument(first.id))
                _events.trySend(
                    ScanEvent.Message(
                        if (created.size == 1) "Saved ${first.fileName}" else "Saved ${created.size} files"
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                _exportState.value = ExportState.Error("Not enough memory to create the document.")
            } catch (e: Exception) {
                _exportState.value = ExportState.Error("The document could not be saved: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun dismissExportError() {
        if (_exportState.value is ExportState.Error) _exportState.value = ExportState.Idle
    }

    override fun onCleared() {
        ocr.cancel()
        super.onCleared()
    }
}
