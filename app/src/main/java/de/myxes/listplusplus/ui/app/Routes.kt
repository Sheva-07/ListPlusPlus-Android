package de.myxes.listplusplus.ui.app

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class ItemRoute(val id: String)

@Serializable
data class CommentRoute(val id: String)

@Serializable
data object AgendaRoute

@Serializable
data object SearchRoute
