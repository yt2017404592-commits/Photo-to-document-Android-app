package com.photodocpro.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.photodocpro.app.PhotoDocApplication
import com.photodocpro.app.data.DocRecord
import com.photodocpro.app.data.DocumentRepository
import com.photodocpro.app.format.DocumentContent
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** History list plus rename / delete / save-a-copy operations for saved documents. */
class HistoryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: DocumentRepository = (application as PhotoDocApplication).repository

    val records: StateFlow<List<DocRecord>> = repository.records
    val loaded: StateFlow<Boolean> = repository.loaded

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    init {
        viewModelScope.launch { repository.load() }
    }

    fun fileOf(record: DocRecord): File = repository.fileOf(record)

    suspend fun contentOf(id: String): DocumentContent? = repository.loadContent(id)

    fun rename(id: String, newName: String) {
        viewModelScope.launch {
            try {
                repository.rename(id, newName)
                _messages.trySend("Renamed")
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                _messages.trySend(e.message ?: "Could not rename the document.")
            }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            try {
                repository.delete(id)
                _messages.trySend("Document deleted")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.trySend("Could not delete the document: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun saveCopy(record: DocRecord, destination: Uri) {
        viewModelScope.launch {
            try {
                repository.copyTo(record, destination)
                _messages.trySend("Saved a copy to the chosen location")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.trySend("Could not save a copy: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }
}
