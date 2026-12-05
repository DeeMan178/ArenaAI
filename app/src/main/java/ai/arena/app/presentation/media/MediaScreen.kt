package ai.arena.app.presentation.media

import ai.arena.app.presentation.components.ArenaTextField
import ai.arena.app.presentation.components.EmptyState
import ai.arena.app.presentation.components.ImagePreviewDialog
import ai.arena.app.presentation.components.ScreenTopBar
import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.ErrorRed
import ai.arena.app.presentation.theme.Graphite
import ai.arena.app.presentation.theme.PureBlack
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import ai.arena.app.presentation.theme.TextTertiary
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import java.io.File

@Composable
fun MediaRoute(
    viewModel: MediaViewModel,
    navController: NavHostController,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var previewPath by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
    ) {
        ScreenTopBar(title = "Видео / Медиа", onBack = { navController.popBackStack() })

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Surface(
                    color = Graphite,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = "Генерация изображений",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(10.dp))
                        ArenaTextField(
                            value = ui.prompt,
                            onValueChange = viewModel::setPrompt,
                            placeholder = "Опишите изображение",
                            singleLine = false,
                            minLines = 2,
                            maxLines = 5,
                        )
                        Spacer(Modifier.height(8.dp))
                        ArenaTextField(
                            value = ui.model,
                            onValueChange = viewModel::setModel,
                            placeholder = "Модель (dall-e-3, gpt-image-1…)",
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Используется OpenAI-совместимый endpoint /images/generations. " +
                                "Если провайдер его не поддерживает, появится сообщение об ошибке.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                        )
                        ui.error?.let { error ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                            )
                        }
                        ui.notice?.let { notice ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = notice,
                                style = MaterialTheme.typography.bodySmall,
                                color = AccentBlue,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = viewModel::generate,
                            enabled = !ui.generating && ui.prompt.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentBlue,
                                contentColor = Color(0xFF062E6F),
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (ui.generating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF062E6F),
                                )
                            } else {
                                Text("Создать изображение")
                            }
                        }
                    }
                }
            }

            if (ui.images.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(
                        icon = Icons.Outlined.Image,
                        title = "Медиатека пуста",
                        subtitle = "Здесь появятся изображения из чатов и созданные генерации.",
                    )
                }
            }

            items(ui.images, key = { it.id }) { image ->
                Box {
                    AsyncImage(
                        model = image.path?.let { File(it) },
                        contentDescription = image.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(SurfaceDark)
                            .clickable { image.path?.let { path -> previewPath = path } },
                    )
                    IconButton(
                        onClick = { viewModel.delete(image.id) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xCC000000)),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Удалить",
                            tint = TextPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(Modifier.height(24.dp).navigationBarsPadding())
            }
        }
    }

    previewPath?.let { path ->
        ImagePreviewDialog(path = path, onDismiss = { previewPath = null })
    }
}
