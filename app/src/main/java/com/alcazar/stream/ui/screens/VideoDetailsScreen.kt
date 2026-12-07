package com.alcazar.stream.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.alcazar.stream.data.repository.ProviderStatus
import com.alcazar.stream.ui.components.ErrorBanner
import com.alcazar.stream.ui.components.LoadingPane
import com.alcazar.stream.ui.components.PosterPlaceholder
import com.alcazar.stream.ui.components.ProviderSourceRow
import com.alcazar.stream.ui.components.SectionHeader
import com.alcazar.stream.ui.theme.Blue400
import com.alcazar.stream.ui.theme.Blue500
import com.alcazar.stream.ui.theme.Blue600
import com.alcazar.stream.ui.theme.Navy850
import com.alcazar.stream.ui.theme.Navy950
import com.alcazar.stream.ui.theme.Outline
import com.alcazar.stream.ui.theme.TextPrimary
import com.alcazar.stream.ui.theme.TextSecondary
import com.alcazar.stream.ui.theme.TextTertiary
import com.alcazar.stream.ui.util.formatDuration

@Composable
fun VideoDetailsScreen(
    viewModel: DetailsViewModel,
    onBack: () -> Unit,
    onPlay: (providerId: String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val video = state.video

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (state.loading) {
            LoadingPane(
                modifier = Modifier
                    .align(Alignment.Center)
                    .statusBarsPadding(),
                label = "Loading title",
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                    ) {
                        if (video?.backdropUrl != null) {
                            AsyncImage(
                                model = video.backdropUrl,
                                contentDescription = video.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            PosterPlaceholder(
                                title = video?.title ?: "Alcazar",
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0f to Navy950.copy(alpha = 0.55f),
                                        0.55f to Navy950.copy(alpha = 0.35f),
                                        1f to Navy950,
                                    ),
                                ),
                        )
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .statusBarsPadding()
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f)),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(20.dp),
                        ) {
                            if (video?.isDemo == true) {
                                Text(
                                    text = "DEMO LIBRARY · PUBLIC TEST STREAM",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Blue400,
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            Text(
                                text = video?.title ?: "Unavailable",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = listOfNotNull(
                                    video?.displayYear,
                                    video?.durationLabel,
                                    video?.genres?.joinToString(", "),
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }

                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        if (state.error != null) {
                            ErrorBanner(
                                message = state.error.orEmpty(),
                                actionLabel = "Retry",
                                onAction = viewModel::retryLoad,
                            )
                            Spacer(Modifier.height(16.dp))
                        }

                        if (video != null) {
                            Text(
                                text = video.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(20.dp))
                        }

                        Button(
                            onClick = {
                                state.resolvedProviderId?.let(onPlay)
                            },
                            enabled = state.canPlay,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Blue600,
                                contentColor = Color.White,
                                disabledContainerColor = Navy850,
                                disabledContentColor = TextTertiary,
                            ),
                        ) {
                            if (state.isResolving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Preparing source…")
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (state.resumePositionMs > 0) {
                                        "Resume · ${formatDuration(state.resumePositionMs)}"
                                    } else {
                                        "Play"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }

                        if (state.resolvedSource != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Playing from ${state.resolvedProviderName} · ${state.resolvedSource?.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary,
                            )
                        }

                        Spacer(Modifier.height(26.dp))

                        SectionHeader(title = "Sources")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Each slot is checked, resolved and validated before playback. Only providers with explicit authorisation are integrated.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                        )
                        Spacer(Modifier.height(12.dp))

                        if (state.sourceError != null) {
                            ErrorBanner(
                                message = state.sourceError.orEmpty(),
                                actionLabel = "Retry",
                                onAction = viewModel::retryResolution,
                            )
                            Spacer(Modifier.height(12.dp))
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.statuses.forEach { status ->
                                ProviderSourceRow(
                                    name = status.displayName,
                                    detail = statusDetail(status),
                                    selected = state.selectedProviderId == status.providerId,
                                    busy = state.resolvingProviderId == status.providerId,
                                    enabled = status.isAvailable,
                                    onClick = { viewModel.selectProvider(status.providerId) },
                                )
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        Surface(
                            color = Navy850,
                            shape = MaterialTheme.shapes.medium,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                Outline.copy(alpha = 0.5f),
                            ),
                        ) {
                            Text(
                                text = "Alcazar never bypasses DRM or authentication. If a slot reports unavailable, that integration needs an operator-supplied endpoint and token in Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                        Spacer(Modifier.height(28.dp))
                    }
                }
            }
        }
    }
}

private fun statusDetail(status: ProviderStatus): String = when (val availability = status.availability) {
    is com.alcazar.stream.data.provider.ProviderAvailability.Available ->
        if (status.isDemo) "Demo mode · public test streams" else "Connected · authorised provider API"
    is com.alcazar.stream.data.provider.ProviderAvailability.Unavailable ->
        "Unavailable · ${availability.reason}"
}
