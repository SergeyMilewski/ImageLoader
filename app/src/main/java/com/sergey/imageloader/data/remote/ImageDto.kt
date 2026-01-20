package com.sergey.imageloader.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class ImageDto(
    val id: Int,
    val imageUrl: String
)
