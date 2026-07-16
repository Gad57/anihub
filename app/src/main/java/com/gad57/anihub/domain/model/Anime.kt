package com.gad57.anihub.domain.model

data class Anime(
    val id: String,
    val title: String,
    val posterUrl: String,
    val description: String? = null,
    val rating: Double? = null,
    val year: Int? = null,
    val genres: List<String> = emptyList(),
    val episodes: Int = 0
) {
    fun getFullPosterUrl(): String {
        return when {
            posterUrl.startsWith("//") -> "https:$posterUrl"
            posterUrl.startsWith("/") -> "https://aniliberty.top$posterUrl"
            posterUrl.startsWith("http") -> posterUrl
            posterUrl.isNotEmpty() && !posterUrl.startsWith("http") -> "https://aniliberty.top/$posterUrl"
            else -> posterUrl
        }
    }
}