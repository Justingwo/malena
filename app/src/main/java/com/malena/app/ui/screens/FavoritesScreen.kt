package com.malena.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.malena.app.MalenaApp
import com.malena.app.R
import com.malena.app.data.StarredData
import com.malena.app.player.PlayerConnection

/** 收藏页：收藏的歌曲 / 专辑 / 艺术家（getStarred2） */
@Composable
fun FavoritesScreen(
    app: MalenaApp,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val repo = app.serverRepository
    var starred by remember { mutableStateOf<StarredData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        loading = true
        try { starred = repo.getStarred(); error = null } catch (e: Exception) { error = e.message }
        loading = false
    }

    if (loading && starred == null) {
        LoadingState()
        return
    }
    if (error != null && starred == null) {
        ErrorState(error, onRetry = { reload++ })
        return
    }

    val data = starred
    if (data == null || (data.songs.isEmpty() && data.albums.isEmpty() && data.artists.isEmpty())) {
        EmptyState(stringResource(R.string.no_favorites), stringResource(R.string.no_favorites_hint))
        return
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
        error?.let {
            item { ErrorBanner(it, onRetry = { reload++ }) }
        }

        if (data.songs.isNotEmpty()) {
            item {
                Text(stringResource(R.string.tab_songs), Modifier.padding(horizontal = 16.dp, vertical = 6.dp), style = MaterialTheme.typography.titleMedium)
            }
            itemsIndexed(data.songs, key = { _, it -> "s" + it.id }) { index, song ->
                ListItem(
                    headlineContent = { Text(song.title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            QualityTag(song.suffix, song.bitRate)
                            if (!song.suffix.isNullOrEmpty()) Spacer(Modifier.width(6.dp))
                            Text(song.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    leadingContent = {
                        AsyncImage(
                            placeholder = painterResource(R.drawable.placeholder_thumb),
                            error = painterResource(R.drawable.placeholder_thumb),
                            model = repo.client.coverUri(song.coverArt, 200),
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).coverEdge(RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                    },
                    trailingContent = { Text(formatDuration(song.duration), fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)) },
                    modifier = Modifier.clickable {
                        PlayerConnection.playSongs(data.songs, data.songs.indexOf(song), repo.client)
                    },
                )
                if (index < data.songs.lastIndex) ListDivider(72.dp)
            }
        }

        if (data.albums.isNotEmpty()) {
            item {
                Text(stringResource(R.string.tab_albums), Modifier.padding(horizontal = 16.dp, vertical = 6.dp), style = MaterialTheme.typography.titleMedium)
            }
            item {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 800.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    userScrollEnabled = false,
                ) {
                    items(data.albums, key = { "a" + it.id }) { album ->
                        Column(Modifier.clickable { onOpenAlbum(album.id) }) {
                            AsyncImage(
                                placeholder = painterResource(R.drawable.placeholder_thumb),
                                error = painterResource(R.drawable.placeholder_thumb),
                                model = repo.client.coverUri(album.coverArt, 300),
                                contentDescription = album.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().aspectRatio(1f).coverShadow(8.dp, 7.dp).clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(album.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                            Text(
                                album.artist ?: stringResource(R.string.unknown_artist),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                            )
                        }
                    }
                }
            }
        }

        if (data.artists.isNotEmpty()) {
            item {
                Text(stringResource(R.string.tab_artists), Modifier.padding(horizontal = 16.dp, vertical = 6.dp), style = MaterialTheme.typography.titleMedium)
            }
            itemsIndexed(data.artists, key = { _, it -> "r" + it.id }) { index, artist ->
                ListItem(
                    headlineContent = { Text(artist.name) },
                    supportingContent = { Text(stringResource(R.string.album_count, artist.albumCount)) },
                    leadingContent = { AsyncImage(
                            placeholder = painterResource(R.drawable.placeholder_thumb),
                            error = painterResource(R.drawable.placeholder_thumb),
                            model = repo.client.coverUri(artist.coverArt ?: artist.id, 200),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).coverEdge(androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape),
                        ) },
                    modifier = Modifier.clickable { onOpenArtist(artist.id) },
                )
                if (index < data.artists.lastIndex) ListDivider()
            }
        }
    }
}
