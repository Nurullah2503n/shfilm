package com.shsinema.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiState {
    data class Loading(val message: String) : UiState
    data class Error(val message: String) : UiState
    data class Ready(val movies: List<Movie>) : UiState
}

class MainViewModel : ViewModel() {
    private val _state = MutableStateFlow<UiState>(UiState.Loading("Filmler yükleniyor"))
    val state: StateFlow<UiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = UiState.Loading("Katalog indiriliyor")
            try {
                val text = withContext(Dispatchers.IO) { M3uParser.download() }
                _state.value = UiState.Loading("Filmler hazırlanıyor")
                val movies = withContext(Dispatchers.Default) { M3uParser.parse(text) }
                _state.value = if (movies.isEmpty()) {
                    UiState.Error("Katalogda film bulunamadı.")
                } else {
                    UiState.Ready(movies)
                }
            } catch (e: Exception) {
                _state.value = UiState.Error(
                    "İnternet bağlantınızı kontrol edip tekrar deneyin.\n(${e.message ?: e.javaClass.simpleName})"
                )
            }
        }
    }
}
