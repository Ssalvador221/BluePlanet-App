package com.blueplanet.app.core.model

data class Post(
    val id: String,
    val title: String,
    val description: String,
    val imageUrl: String,
    val authorUid: String,
    val authorName: String,
    val createdAtMillis: Long,
    val deletedAtMillis: Long,
    val updatedAtMillis: Long
    )


// data class PostsInsights() Adicionar futuramente insights tipo: like, cometarios, replies //