package com.example.ptmanagercommon.presentation.viewmodel

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ptmanagercommon.data.Network
import com.example.ptmanagercommon.data.toUserMessage
import com.example.ptmanagercommon.domain.model.CorrectionDto
import com.example.ptmanagercommon.domain.model.CorrectionRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class CorrectionViewModel : ViewModel() {
    var history by mutableStateOf<List<CorrectionDto>?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun load(id: Long) = runRequest { history = Network.api.corrections(id) }

    fun request(id: Long, input: CorrectionRequest) = runRequest {
        history = listOf(Network.api.requestCorrection(id, input)) + history.orEmpty()
    }

    fun decide(id: Long, entry: Long, approve: Boolean) = runRequest {
        val result = Network.api.decideCorrection(id, entry, approve)
        history = history.orEmpty().map { if (it.id == entry) result else it }
    }

    private fun runRequest(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                error = e.toUserMessage()
            } finally {
                busy = false
            }
        }
    }
}
