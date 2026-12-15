package ru.sk48.poster.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage

import ru.sk48.poster.LayoutMode
import ru.sk48.poster.MAX_PHOTOS
import ru.sk48.poster.PhotoItem
import ru.sk48.poster.vm.PostViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ComposerScreen(vm: PostViewModel) {
    val state = vm.state
    val context = LocalContext.current
    var confirmVisible by remember { mutableStateOf(false) }
    var gallery by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var preview by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Int?>(null) }

    val pickPhotos = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)
    ) { uris -> vm.addPhotos(uris) }

    var cameraUri by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Uri?>(null) }
    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraUri
        if (success && uri != null) vm.addPhotos(listOf(uri))
    }

    fun launchCamera() {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        cameraUri = uri
        takePicture.launch(uri)
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = { Text("Пост во «ВКонтакте»") },
                actions = {
                    IconButton(enabled = !state.publishing && !state.generating, onClick = { vm.openSettings() }) {
                        Icon(Icons.Default.Settings, contentDescription = "Настройки")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            if (state.signedInName.isBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Вход в VK не выполнен", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Он нужен, чтобы публиковать посты",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        FilledTonalButton(onClick = { vm.openLogin() }) { Text(if (state.clientId.isBlank()) "Настроить" else "Войти") }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            SectionTitle("Сообщество")
            if (state.communities.isEmpty()) {
                Text("Добавьте сообщество в настройках, чтобы создать пост.")
                TextButton(onClick = vm::openSettings) { Text("Открыть настройки") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.communities.forEach { community ->
                    FilterChip(
                        selected = state.community?.id == community.id,
                        enabled = !state.generating && !state.publishing,
                        onClick = { vm.selectCommunity(community) },
                        label = { Text(community.displayName) }
                    )
                }
            }

            SectionTitle("Фото · ${state.photos.size} из $MAX_PHOTOS")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = !state.publishing && !state.generating && state.photos.size < MAX_PHOTOS, onClick = { gallery = true }) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Галерея")
                }
                OutlinedButton(enabled = !state.publishing, onClick = { launchCamera() }) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Камера")
                }
            }
            if (state.photos.isNotEmpty()) {
                Text("Нажмите на фото, чтобы рассмотреть оригинал", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.photos.forEachIndexed { index, photo ->
                        PhotoThumb(
                            photo = photo,
                            index = index,
                            onOpen = { preview = index },
                            removeEnabled = !state.publishing,
                            onRemove = { vm.removePhoto(photo.id) }
                        )
                    }
                }
                TextButton(enabled = !state.publishing, onClick = { vm.clearPhotos() }) { Text("Очистить все фото") }
            }

            SectionTitle("Подсказка для ИИ · необязательно")
            OutlinedTextField(
                value = state.topic,
                enabled = !state.publishing,
                onValueChange = vm::setTopic,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text("Оставьте пустым — ИИ сам определит тему по фото")
                },
                minLines = 2,
                maxLines = 6,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.price,
                enabled = !state.publishing,
                onValueChange = vm::setPrice,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Цена · пусто — пост без цены") },
                placeholder = { Text("например, 10 000 ₽ — за монтаж") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { vm.generateText() },
                enabled = state.community != null && !state.generating && !state.publishing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (state.generating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(if (state.photos.isEmpty()) "DeepSeek пишет текст…" else "ИИ изучает фото и пишет пост…")
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.photos.isEmpty()) "Написать по теме" else if (state.message.isBlank()) "Написать пост по фото" else "Переписать пост по фото")
                }
            }
            if (state.photos.isNotEmpty()) Text("При нажатии кнопки уменьшенные копии выбранных фото отправятся в DeepSeek. В VK — только после подтверждения.", style = MaterialTheme.typography.bodySmall)
            if (state.deepSeekKey.isBlank()) {
                Text(
                    "Для генерации укажите API-ключ DeepSeek в настройках.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            SectionTitle("Текст поста")
            OutlinedTextField(
                value = state.message,
                enabled = !state.publishing,
                onValueChange = vm::setMessage,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Текст от DeepSeek можно поправить здесь") },
                minLines = 8,
                maxLines = 24,
                shape = RoundedCornerShape(12.dp)
            )

            SectionTitle("Раскладка фото")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LayoutMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.layout == mode,
                        enabled = !state.publishing,
                        onClick = { vm.selectLayout(mode) },
                        label = { Text(mode.title) },
                        leadingIcon = if (state.layout == mode) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else {
                            null
                        }
                    )
                }
            }
            Text(
                state.layout.hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (state.publishing) {
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    state.progress,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "Сообщество: ${state.community?.displayName ?: "не выбрано"}",
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                style = MaterialTheme.typography.titleSmall
            )
            Button(
                onClick = { confirmVisible = true },
                enabled = !state.publishing && !state.generating &&
                    state.community != null && state.message.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5))
            ) {
                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Опубликовать")
            }
        }
    }

    if (confirmVisible && state.community != null) {
        AlertDialog(
            onDismissRequest = { confirmVisible = false },
            title = { Text("Опубликовать пост?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Сообщество: ${state.community.displayName} · ID ${state.community.id}")
                    Text("Фото: ${state.photos.size} · раскладка: ${state.layout.title.lowercase()}")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        state.message.trim().ifEmpty { "Без текста" },
                        style = MaterialTheme.typography.bodySmall
                    )
                    FlowRow { state.photos.forEachIndexed { index, photo ->
                        AsyncImage(model = photo.uri, contentDescription = "Фото ${index + 1}", modifier = Modifier.size(84.dp).padding(2.dp).clickable { preview = index })
                    } }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmVisible = false
                    vm.publish()
                }) { Text("Опубликовать") }
            },
            dismissButton = {
                TextButton(onClick = { confirmVisible = false }) { Text("Отмена") }
            }
        )
    }

    if (gallery && !state.publishing) GalleryDialog(state.photos.map { it.uri }, { gallery = false }, {
        gallery = false
        pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }) { vm.addPhotos(it); gallery = false }
    preview?.let { index ->
        val photo = state.photos.getOrNull(index)
        if (photo != null) PhotoViewer(photo.uri, index, state.photos.size, { preview = it }, { preview = null },
            "Убрать из поста", !state.publishing && !state.generating) {
            vm.removePhoto(photo.id)
            confirmVisible = false
            preview = null
        }
    }
    state.error?.let { error ->
        AlertDialog(
            onDismissRequest = { vm.clearError() },
            title = { Text("Не получилось") },
            text = { Text(error) },
            confirmButton = {
                TextButton(onClick = { vm.clearError() }) { Text("Понятно") }
            }
        )
    }

    state.resultUrl?.let { url ->
        AlertDialog(
            onDismissRequest = { vm.finishPost() },
            title = { Text(if (state.resultNote == null) "Пост опубликован" else "Проверьте запись в VK") },
            text = {
                Column {
                    Text(url)
                    state.resultNote?.let { note ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            note,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (ignored: Exception) {
                    }
                }) { Text("Открыть") }
            },
            dismissButton = {
                TextButton(onClick = { vm.finishPost() }) { Text("Готово") }
            }
        )
    }
}

@Composable
private fun PhotoThumb(photo: PhotoItem, index: Int, onOpen: () -> Unit, removeEnabled: Boolean, onRemove: () -> Unit) {
    Box(modifier = Modifier.size(104.dp).clickable(onClick = onOpen)) {
        AsyncImage(
            model = photo.uri,
            contentDescription = "Фото ${index + 1}",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = "${index + 1}",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall
            )
        }
        IconButton(
            onClick = onRemove,
            enabled = removeEnabled,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(30.dp)
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Убрать фото",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}