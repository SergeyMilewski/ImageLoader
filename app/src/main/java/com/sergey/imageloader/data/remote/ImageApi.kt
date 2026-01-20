package com.sergey.imageloader.data.remote

import retrofit2.http.GET

interface ImageApi {
    @GET("image_list.json")
    suspend fun fetchImages(): List<ImageDto>
}
