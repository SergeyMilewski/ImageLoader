package com.sergey.imageloader.data.repository

import com.sergey.imageloader.data.ImageItem

interface ImageRepository {
    suspend fun fetchImages(): List<ImageItem>
}
