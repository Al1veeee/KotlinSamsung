package com.example.task44.socialfeed

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.task44.socialfeed.data.SocialRepository
import com.example.task44.socialfeed.model.CardState
import com.example.task44.socialfeed.model.PostComment
import com.example.task44.socialfeed.model.PostUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                SocialFeedScreen(SocialRepository(this))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialFeedScreen(repository: SocialRepository) {
    val scope = rememberCoroutineScope()
    var feedJob by remember { mutableStateOf<Job?>(null) }
    var items by remember { mutableStateOf<List<PostUiState>>(emptyList()) }

    fun refresh() {
        feedJob?.cancel()
        feedJob = scope.launch {
            val posts = repository.loadPosts()
            val allComments = repository.loadAllComments()

            items = posts.map { PostUiState(post = it, state = CardState.Loading) }

            posts.forEach { post ->
                launch {
                    val index = items.indexOfFirst { it.post.id == post.id }
                    if (index == -1) return@launch

                    val (avatar, comments) = supervisorScope {
                        val avatarDeferred = async {
                            try {
                                repository.loadAvatarWithDelay(post.avatarUrl)
                            } catch (_: Exception) {
                                null
                            }
                        }
                        val commentsDeferred = async {
                            try {
                                repository.loadCommentsForPost(post.id, allComments)
                            } catch (_: Exception) {
                                null
                            }
                        }
                        avatarDeferred.await() to commentsDeferred.await()
                    }

                    val avatarErr = avatar == null
                    val commentsErr = comments == null
                    val cardState = if (avatarErr && commentsErr) CardState.Error else CardState.Ready

                    items = items.toMutableList().also { list ->
                        val i = list.indexOfFirst { it.post.id == post.id }
                        if (i != -1) {
                            list[i] = list[i].copy(
                                state = cardState,
                                avatar = avatar,
                                comments = comments ?: emptyList(),
                                avatarError = avatarErr,
                                commentsError = commentsErr
                            )
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Социальная лента") },
                actions = { TextButton(onClick = { refresh() }) { Text("Обновить") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items, key = { it.post.id }) { item ->
                PostCard(item)
            }
        }
    }
}

@Composable
private fun PostCard(item: PostUiState) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(item.post.title, style = MaterialTheme.typography.titleMedium)
            Text(item.post.body, style = MaterialTheme.typography.bodyMedium)

            when {
                item.avatarError -> Text("Аватар: ❌ ошибка")
                item.avatar != null -> AsyncImage(
                    model = item.avatar,
                    contentDescription = "avatar",
                    modifier = Modifier.size(64.dp),
                    contentScale = ContentScale.Crop
                )
                else -> Text("Аватар: ⏳ Loading")
            }

            when {
                item.commentsError -> Text("Комментарии: ❌ ошибка")
                item.comments.isNotEmpty() -> {
                    Text("Комментарии:")
                    item.comments.take(3).forEach { c: PostComment ->
                        Text("• ${c.name}: ${c.body}")
                    }
                }
                else -> Text("Комментарии: ⏳ Loading")
            }

            Text("Состояние: ${item.state}", style = MaterialTheme.typography.labelMedium)
        }
    }
}