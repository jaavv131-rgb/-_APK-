package com.example.ui.social

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.LocalAppStrings
import com.example.domain.model.PostComment
import com.example.domain.model.PublicProfile
import com.example.domain.model.SocialPost
import com.example.domain.model.UiState
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite
import com.example.ui.viewmodel.SocialViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialScreen(
    viewModel: SocialViewModel,
    currentUserId: String,
    currentUserName: String,
    currentUserPhoto: String,
    currentGovernorate: String
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val profiles by viewModel.profilesState.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeCommentPost by viewModel.activeCommentPost.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()

    var showCreatePostDialog by remember { mutableStateOf(false) }
    var selectedProfileModal by remember { mutableStateOf<PublicProfile?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = viewModel::setSearchQuery,
                placeholder = { Text(if (strings.isArabic) "ابحث في المنشورات والأعضاء..." else "Search posts & members...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("social_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (!actionError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(actionError.orEmpty(), modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::clearError) { Text("OK") }
                    }
                }
            }

            // Members horizontal carousel
            val filteredProfiles = remember(profiles, searchQuery) {
                if (searchQuery.isBlank()) profiles
                else profiles.filter {
                    it.displayName.contains(searchQuery, ignoreCase = true) ||
                        it.handle.contains(searchQuery, ignoreCase = true) ||
                        it.governorate.contains(searchQuery, ignoreCase = true)
                }
            }

            if (filteredProfiles.isNotEmpty()) {
                Text(
                    text = if (strings.isArabic) "أعضاء تورة AI" else "Community Members",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(filteredProfiles, key = { it.userId }) { profile ->
                        val isFollowing = followingIds.contains(profile.userId)
                        MemberMiniCard(
                            profile = profile,
                            isMe = profile.userId == currentUserId,
                            isFollowing = isFollowing,
                            onCardClick = { selectedProfileModal = profile },
                            onFollowClick = { viewModel.toggleFollow(profile) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Posts feed
            when (val state = postsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = SyrianGreen)
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    val filteredPosts = remember(state.data, searchQuery) {
                        if (searchQuery.isBlank()) state.data
                        else state.data.filter {
                            it.content.contains(searchQuery, ignoreCase = true) ||
                                it.authorName.contains(searchQuery, ignoreCase = true) ||
                                it.governorate.contains(searchQuery, ignoreCase = true)
                        }
                    }

                    if (filteredPosts.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Groups, contentDescription = null, tint = SyrianGreen, modifier = Modifier.size(52.dp))
                                Text(
                                    text = if (strings.isArabic) "لا توجد منشورات حقيقية بعد" else "No posts yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (strings.isArabic) "اضغط + لمشاركة أول منشور في مجتمع تورة AI." else "Tap + to share the first post.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 84.dp)
                        ) {
                            items(filteredPosts, key = { it.id }) { post ->
                                SocialPostCard(
                                    post = post,
                                    isMine = post.authorId == currentUserId,
                                    onLike = { viewModel.toggleLike(post) },
                                    onComments = { viewModel.openComments(post) },
                                    onShare = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "${post.authorName} (${post.governorate}):\n${post.content}\n— تورة AI")
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "مشاركة المنشور"))
                                    },
                                    onDelete = { viewModel.deletePost(post.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreatePostDialog = true },
            containerColor = SyrianGreen,
            contentColor = SyrianWhite,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("social_create_post_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Create post")
        }
    }

    if (showCreatePostDialog) {
        var content by remember { mutableStateOf("") }
        var imageBase64 by remember { mutableStateOf<String?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    imageBase64 = withContext(Dispatchers.IO) {
                        runCatching {
                            val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                                ?: return@runCatching null
                            val scale = minOf(520f / bmp.width, 520f / bmp.height, 1f)
                            val scaled = Bitmap.createScaledBitmap(
                                bmp,
                                (bmp.width * scale).toInt().coerceAtLeast(1),
                                (bmp.height * scale).toInt().coerceAtLeast(1),
                                true
                            )
                            val out = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, 72, out)
                            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                        }.getOrNull()
                    }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showCreatePostDialog = false },
            title = { Text(if (strings.isArabic) "منشور جديد" else "New Post") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text(if (strings.isArabic) "شارك فكرة أو خبرًا..." else "Share something...") },
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("social_post_content_input")
                    )
                    OutlinedButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (imageBase64 != null)
                                (if (strings.isArabic) "تم إرفاق صورة ✓" else "Photo attached ✓")
                            else
                                (if (strings.isArabic) "إرفاق صورة (اختياري)" else "Attach Photo (Optional)")
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (content.isNotBlank()) {
                            viewModel.createPost(currentUserName, currentUserPhoto, currentGovernorate, content, imageBase64)
                            showCreatePostDialog = false
                        }
                    }
                ) { Text(if (strings.isArabic) "نشر" else "Post", color = SyrianGreen) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePostDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    selectedProfileModal?.let { profile ->
        val isFollowing = followingIds.contains(profile.userId)
        AlertDialog(
            onDismissRequest = { selectedProfileModal = null },
            title = { Text(profile.displayName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${profile.handle} • ${profile.governorate}", color = SyrianGreen, fontWeight = FontWeight.SemiBold)
                    if (profile.bio.isNotBlank()) Text(profile.bio)
                    Text(
                        text = if (strings.isArabic)
                            "المتابعون: ${profile.followersCount} • يتابع: ${profile.followingCount}"
                        else
                            "Followers: ${profile.followersCount} • Following: ${profile.followingCount}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            },
            confirmButton = {
                if (profile.userId != currentUserId) {
                    TextButton(
                        onClick = {
                            viewModel.toggleFollow(profile)
                            selectedProfileModal = null
                        }
                    ) {
                        Text(
                            if (isFollowing) (if (strings.isArabic) "إلغاء المتابعة" else "Unfollow")
                            else (if (strings.isArabic) "متابعة" else "Follow"),
                            color = SyrianGreen
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedProfileModal = null }) { Text(strings.cancel) }
            }
        )
    }

    activeCommentPost?.let { post ->
        var commentText by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { viewModel.openComments(null) }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (strings.isArabic) "التعليقات" else "Comments",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                when (val state = commentsState) {
                    is UiState.Loading -> CircularProgressIndicator(color = SyrianGreen)
                    is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
                    is UiState.Success -> {
                        LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.data, key = { it.id }) { comment ->
                                CommentItem(comment)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        placeholder = { Text(if (strings.isArabic) "أضف تعليقًا..." else "Add a comment...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (commentText.isNotBlank()) {
                                viewModel.addComment(post, currentUserName, currentUserPhoto, commentText)
                                commentText = ""
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send comment", tint = SyrianGreen)
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberMiniCard(
    profile: PublicProfile,
    isMe: Boolean,
    isFollowing: Boolean,
    onCardClick: () -> Unit,
    onFollowClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.width(146.dp).clickable(onClick = onCardClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (profile.photoUrl.isNotBlank()) {
                AsyncImage(
                    model = profile.photoUrl,
                    contentDescription = profile.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(CircleShape)
                )
            } else {
                Surface(shape = CircleShape, color = SyrianGreen, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(profile.displayName.take(1), color = SyrianWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(profile.displayName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(profile.governorate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            if (!isMe) {
                OutlinedButton(
                    onClick = onFollowClick,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text(
                        text = if (isFollowing) (if (strings.isArabic) "متابَع" else "Following")
                        else (if (strings.isArabic) "متابعة" else "Follow"),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFollowing) SyrianRed else SyrianGreen
                    )
                }
            } else {
                Text(if (strings.isArabic) "حسابك" else "You", style = MaterialTheme.typography.labelSmall, color = SyrianGreen)
            }
        }
    }
}

@Composable
private fun SocialPostCard(
    post: SocialPost,
    isMine: Boolean,
    onLike: () -> Unit,
    onComments: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val decodedImage = remember(post.imagePreviewBase64) {
        if (post.imagePreviewBase64.isNotBlank()) {
            runCatching {
                val bytes = Base64.decode(post.imagePreviewBase64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        } else null
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (post.authorPhotoUrl.isNotBlank()) {
                        AsyncImage(
                            model = post.authorPhotoUrl,
                            contentDescription = post.authorName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(40.dp).clip(CircleShape)
                        )
                    } else {
                        Surface(shape = CircleShape, color = SyrianGreen, modifier = Modifier.size(40.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(post.authorName.take(1), color = SyrianWhite, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Column {
                        Text(post.authorName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (post.governorate.isNotBlank()) {
                            Text(post.governorate, style = MaterialTheme.typography.labelSmall, color = SyrianGreen)
                        }
                    }
                }
                if (isMine) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete post", tint = SyrianRed)
                    }
                }
            }

            Text(post.content, style = MaterialTheme.typography.bodyLarge)

            if (decodedImage != null) {
                Image(
                    bitmap = decodedImage.asImageBitmap(),
                    contentDescription = "Post image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onLike) {
                        Icon(
                            imageVector = if (post.likesCount > 0) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (post.likesCount > 0) SyrianRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("${post.likesCount}")
                    Spacer(Modifier.width(12.dp))
                    IconButton(onClick = onComments) {
                        Icon(Icons.Filled.ChatBubbleOutline, contentDescription = "Comments")
                    }
                    Text("${post.commentsCount}")
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Filled.Share, contentDescription = "Share")
                }
            }
        }
    }
}

@Composable
private fun CommentItem(comment: PostComment) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(comment.authorName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = SyrianGreen)
            Text(comment.text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
