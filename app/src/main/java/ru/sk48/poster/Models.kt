package ru.sk48.poster

import android.net.Uri

const val MAX_PHOTOS = 10

/** How VK lays out several photos in a wall post. */
enum class LayoutMode(val title: String, val hint: String) {
    CAROUSEL("Карусель", "фото листаются свайпом"),
    GRID("Сетка", "фото плиткой в несколько колонок")
}

/** A VK community the post can be published to. */
data class Community(
    val id: Long,
    val displayName: String,
    val phone: String,
    val site: String,
    val address: String,
    val hashtags: String,
    val about: String
)

/** A picture chosen by the user (gallery or camera). */
data class PhotoItem(val id: String, val uri: Uri)