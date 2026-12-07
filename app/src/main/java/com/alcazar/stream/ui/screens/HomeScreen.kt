package com.alcazar.stream.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alcazar.stream.data.model.Video
import com.alcazar.stream.data.repository.HistoryEntry
import com.alcazar.stream.data.repository.ProviderStatus
import com.alcazar.stream.ui.components.CategoryChip
import com.alcazar.stream.ui.components.ErrorBanner
import com.alcazar.stream.ui.components.FeaturedBanner
import com.alcazar.stream.ui.components.HistoryCard
import com.alcazar.stream.ui.components.LoadingPane
import com.alcazar.stream.ui.components.ProviderBadge
import com.alcazar.stream.ui.components.SectionHeader
import com.alcazar.stream.ui.components.VideoPosterCard
import com.alcazar.stream.ui.theme.Blue400
import com.alcazar.stream.ui.theme.Blue500
import com.alcazar.stream.ui.theme.Navy800
import com.alcazar.stream.ui.theme.Navy850
import com.alcazar.stream.ui.theme.Navy900
import com.alcazar.stream.ui.theme.Outline
import com.alcazar.stream.ui.theme.TextPrimary
import com.alcazar.stream.ui.theme.TextSecondary
import com.alcazar.stream.ui.theme.TextTertiary

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onVideoClick: (Video) -> Unit,
    onHistoryClick: (HistoryEntry) -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            HomeHeader(
                availableSources = state.availableSources,
                totalSources = state.statuses.size,
                refreshing = state.refreshing,
                onRefresh = viewModel::refresh,
                onSearchClick = onSearchClick,
                onSettingsClick = onSettingsClick,
            )
        }

        item {
            SearchPrompt(onClick = onSearchClick)
        }

        if (state.statuses.isNotEmpty()) {
            item {
                ProviderStrip(statuses = state.statuses)
            }
        }

        if (state.loading) {
            item { LoadingPane() }
        }

        if (state.error != null) {
            item {
                ErrorBanner(
                    message = state.error.orEmpty(),
                    modifier = Modifier.padding(horizontal = 20.dp),
                    actionLabel = "Retry",
                    onAction = viewModel::refresh,
                )
            }
        }

        if (state.featured.isNotEmpty()) {
            item {
                FeaturedCarousel(
                    videos = state.featured,
                    onVideoClick = onVideoClick,
                )
            }
        }

        if (state.categories.isNotEmpty()) {
            item {
                CategoryRow(
                    categories = state.categories,
                    selected = state.selectedCategory,
                    onSelect = viewModel::selectCategory,
                )
            }
        }

        if (state.history.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Continue watching",
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.history, key = { it.uid }) { entry ->
                        HistoryCard(entry = entry, onClick = { onHistoryClick(entry) })
                    }
                }
            }
        }

        if (state.videos.isNotEmpty()) {
            item {
                SectionHeader(
                    title = if (state.selectedCategory == null) "All titles" else state.selectedCategory.orEmpty(),
                    modifier = Modifier.padding(horizontal = 20.dp),
                    trailing = {
                        Text(
                            text = "${state.visibleVideos.size} titles",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextTertiary,
                        )
                    },
                )
            }
            items(state.visibleVideos.chunked(2), key = { row -> row.first().uid }) { row ->
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    row.forEach { video ->
                        VideoPosterCard(
                            video = video,
                            onClick = { onVideoClick(video) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        if (!state.loading && state.videos.isEmpty() && state.error == null) {
            item {
                Text(
                    text = "No titles are available from the enabled provider slots.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeHeader(
    availableSources: Int,
    totalSources: Int,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 8.dp, top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "ALCAZAR",
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp,
                    color = TextPrimary,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Blue500),
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (totalSources == 0) {
                    "Multi-source streaming"
                } else {
                    "$availableSources of $totalSources sources available"
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
        if (refreshing) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = Blue400,
            )
            Spacer(Modifier.width(8.dp))
        } else {
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh catalogue",
                    tint = TextSecondary,
                )
            }
        }
        IconButton(onClick = onSearchClick) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "Search",
                tint = TextPrimary,
            )
        }
        IconButton(onClick = onSettingsClick) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "Settings",
                tint = TextPrimary,
            )
        }
    }
}

@Composable
private fun SearchPrompt(onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = Navy850,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Outline.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Search titles, genres and sources",
                style = MaterialTheme.typography.bodyMedium,
                color = TextTertiary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Search",
                style = MaterialTheme.typography.labelLarge,
                color = Blue400,
            )
        }
    }
}

@Composable
private fun ProviderStrip(statuses: List<ProviderStatus>) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(statuses, key = { it.providerId }) { status ->
            val tint = when {
                !status.isAvailable -> TextTertiary
                status.isDemo -> Color(0xFFFBBF24)
                else -> Color(0xFF4ADE80)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Navy850)
                    .padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = status.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                )
                ProviderBadge(label = status.shortLabel, tint = tint)
                Spacer(Modifier.width(4.dp))
            }
        }
    }
}

@Composable
private fun FeaturedCarousel(
    videos: List<Video>,
    onVideoClick: (Video) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { videos.size })
    Column {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 12.dp,
        ) { page ->
            FeaturedBanner(
                video = videos[page],
                onClick = { onVideoClick(videos[page]) },
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(videos.size) { index ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .size(width = if (pagerState.currentPage == index) 18.dp else 6.dp, height = 6.dp)
                        .clip(CircleShape)
                        .background(if (pagerState.currentPage == index) Blue500 else Navy800),
                )
            }
        }
    }
}

@Composable
private fun CategoryRow(
    categories: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            CategoryChip(label = "All", selected = selected == null, onClick = { onSelect(null) })
        }
        items(categories) { category ->
            CategoryChip(
                label = category,
                selected = selected == category,
                onClick = { onSelect(if (selected == category) null else category) },
            )
        }
    }
}
