package com.gad57.anihub.domain.model

import com.google.gson.annotations.SerializedName

data class Anime(
    val id: String,
    val title: String,
    @SerializedName("posterUrl") val posterUrl: String?
)