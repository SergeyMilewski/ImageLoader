package com.sergey.imageloader.data.repository

import com.sergey.imageloader.data.ImageItem
import com.sergey.imageloader.data.remote.ImageApi
import javax.inject.Inject

class ImageRepositoryImpl @Inject constructor(
    private val api: ImageApi
) : ImageRepository {

    override suspend fun fetchImages(): List<ImageItem> {
        return api.fetchImages().map { dto ->
            ImageItem(id = dto.id, url = dto.imageUrl)
        }
    }
}
