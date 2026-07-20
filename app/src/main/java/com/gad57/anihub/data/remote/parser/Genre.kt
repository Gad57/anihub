package com.gad57.anihub.data.remote.parser

import com.google.gson.annotations.SerializedName

data class Genre(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("image") val image: GenreImage? = null,
    @SerializedName("total_releases") val totalReleases: Int = 0
)

data class GenreImage(
    @SerializedName("preview") val preview: String? = null,
    @SerializedName("thumbnail") val thumbnail: String? = null,
    @SerializedName("optimized") val optimized: GenreImageOptimized? = null
)

data class GenreImageOptimized(
    @SerializedName("preview") val preview: String? = null,
    @SerializedName("thumbnail") val thumbnail: String? = null
)