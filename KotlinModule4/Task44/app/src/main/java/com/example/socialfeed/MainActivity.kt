package com.example.socialfeed

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { SocialFeedScreen() } }
    }
}

@Serializable
data class SocialPost(
    val id: Int,
    val userId: Int,
    val title: String,
    val body: String,
    val avatarUrl: String
)

@Serializable
data class Comment(
    val postId: Int,
    val id: Int,
    val name: String,
    val body: String
)

enum class CardState { Loading, Ready, Error }

data class PostUiState(
    val post: SocialPost,
    val state: CardState = CardState.Loading,
    val avatarUrlOrNull: String? = null,
    val comments: List<Comment> = emptyList(),
    val avatarError: Boolean = false,
    val commentsError: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialFeedScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var feedJob by remember { mutableStateOf<Job?>(null) }
    val postsState = remember { mutableStateListOf<PostUiState>() }

    fun loadFeed() {
        // отмена всех текущих задач при обновлении
        feedJob?.cancel()

        postsState.clear()

        feedJob = scope.launch {
            val posts = withContext(Dispatchers.IO) {
                val json = context.assets.open("social_posts.json").bufferedReader().use { it.readText() }
                Json { ignoreUnknownKeys = true }.decodeFromString<List<SocialPost>>(json)
            }.shuffled().take((8..15).random().coerceAtMost(15))

            postsState.addAll(posts.map { PostUiState(post = it, state = CardState.Loading) })

            posts.forEach { post ->
                launch {
                    val index = postsState.indexOfFirst { it.post.id == post.id }
                    if (index == -1) return@launch

                    val result = supervisorScope {
                        val avatarDeferred = async {
                            try {
                                delay((300L..1200L).random()) // имитация сети
                                if ((0..9).random() == 0) error("avatar fail")
                                post.avatarUrl
                            } catch (_: Exception) {
                                null
                            }
                        }

                        val commentsDeferred = async {
                            try {
                                delay((500L..1600L).random()) // имитация сети
                                if ((0..9).random() == 0) error("comments fail")
                                val allComments = withContext(Dispatchers.IO) {
                                    val json = context.assets.open("comments.json").bufferedReader().use { it.readText() }
                                    Json { ignoreUnknownKeys = true }.decodeFromString<List<Comment>>(json)
                                }
                                allComments.filter { it.postId == post.id }
                            } catch (_: Exception) {
                                null
                            }
                        }

                        val avatar = avatarDeferred.await()
                        val comments = commentsDeferred.await()
                        avatar to comments
                    }

                    val avatar = result.first
                    val comments = result.second

                    val ready = avatar != null || comments != null
                    postsState[index] = postsState[index].copy(
                        state = if (ready) CardState.Ready else CardState.Error,
                        avatarUrlOrNull = avatar,
                        comments = comments ?: emptyList(),
                        avatarError = avatar == null,
                        commentsError = comments == null
                    )
                }
            }
        }
    }

    LaunchedEffect(Unit) { loadFeed() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Social Feed") },
                actions = {
                    TextButton(onClick = { loadFeed() }) {
                        Text("Обновить")
                    }
                }
            )
        }
    ) { paddings ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddings)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(postsState, key = { it.post.id }) { item ->
                PostCard(item)
            }
        }
    }
}

@Composable
private fun PostCard(item: PostUiState) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.avatarUrlOrNull != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(item.avatarUrlOrNull)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape),
                        color = if (item.avatarError) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    ) {}
                }

                Spacer(Modifier.width(12.dp))

                Column {
                    Text(item.post.title, fontWeight = FontWeight.Bold)
                    Text(item.post.body, style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(Modifier.height(10.dp))

            Text("Состояние: ${item.state}")

            Spacer(Modifier.height(6.dp))

            when {
                item.comments.isNotEmpty() -> {
                    item.comments.take(3).forEach {
                        Text("• ${it.name}: ${it.body}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                item.commentsError -> Text("Комментарии не загрузились", color = MaterialTheme.colorScheme.error)
                else -> Text("Комментарии загружаются...")
            }
        }
    }
}