package com.sergey.imageloader.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sergey.imageloader.data.ImageItem
import com.sergey.imageloader.data.repository.ImageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class ImageListViewModel @Inject constructor(
    private val repository: ImageRepository
) : ViewModel() {

    private val _items = MutableStateFlow<List<ImageItem>>(emptyList())
    val items: StateFlow<List<ImageItem>> = _items.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _loading.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                _items.value = repository.fetchImages()
            } catch (e: Exception) {
                Timber.w(e, "Failed to fetch images")
                _error.value = e.message ?: "Failed to load images"
            } finally {
                _loading.value = false
            }
        }
    }
}
