package com.example.task44.socialfeed.model

import kotlinx.serialization.Serializable

@Serializable
data class SocialPost(
    val id: Int,
    val userId: Int,
    val title: String,
    val body: String,
    val avatarUrl: String
)

@Serializable
data class PostComment(
    val postId: Int,
    val id: Int,
    val name: String,
    val body: String
)

enum class CardState { Loading, Ready, Error }

data class PostUiState(
    val post: SocialPost,
    val state: CardState = CardState.Loading,
    val avatar: String? = null,
    val comments: List<PostComment> = emptyList(),
    val avatarError: Boolean = false,
    val commentsError: Boolean = false
)