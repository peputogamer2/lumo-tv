package com.lumotv.iptv.ui

import com.lumotv.iptv.data.model.Channel
import com.lumotv.iptv.data.model.MediaKind

sealed interface Route {
    data object Home : Route
    data object Live : Route
    data object Movies : Route
    data object Series : Route
    data class SeriesDetail(val series: Channel) : Route
    data class MovieDetail(val movie: Channel, val queue: List<Channel>, val index: Int) : Route
    data object Favorites : Route
    data object Folders : Route
    data class FolderDetail(val folderId: String) : Route
    data object Accounts : Route
    data object Settings : Route
    data class Search(val query: String, val kind: MediaKind?) : Route
    data class Player(val channel: Channel, val queue: List<Channel>, val index: Int) : Route
}

data class TextInputRequest(
    val title: String,
    val hint: String = "",
    val initial: String = "",
    val doneLabel: String = "Listo",
    val onDone: (String) -> Unit
)

fun Route.navSection(): String? = when (this) {
    Route.Home -> "home"
    Route.Live -> "live"
    Route.Movies, is Route.MovieDetail -> "movies"
    Route.Series, is Route.SeriesDetail -> "series"
    Route.Favorites -> "favorites"
    Route.Folders, is Route.FolderDetail -> "folders"
    Route.Accounts -> "accounts"
    Route.Settings -> "settings"
    is Route.Search -> null
    is Route.Player -> null
}