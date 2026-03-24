package com.example.task44.socialfeed.data

import android.content.Context
import com.example.task44.socialfeed.model.PostComment
import com.example.task44.socialfeed.model.SocialPost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.random.Random

class SocialRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun loadPosts(): List<SocialPost> = withContext(Dispatchers.IO) {
        val raw = context.assets.open("social_posts.json").bufferedReader().use { it.readText() }
        json.decodeFromString<List<SocialPost>>(raw).shuffled().take(Random.nextInt(8, 16))
    }

    suspend fun loadAllComments(): List<PostComment> = withContext(Dispatchers.IO) {
        val raw = context.assets.open("comments.json").bufferedReader().use { it.readText() }
        json.decodeFromString<List<PostComment>>(raw)
    }

    suspend fun loadAvatarWithDelay(avatarUrl: String): String {
        delay(Random.nextLong(400, 1500))
        if ((0..9).random() < 2) error("Avatar loading failed")
        return avatarUrl
    }

    suspend fun loadCommentsForPost(postId: Int, all: List<PostComment>): List<PostComment> {
        delay(Random.nextLong(500, 1800))
        if ((0..9).random() < 2) error("Comments loading failed")
        return all.filter { it.postId == postId }
    }
}