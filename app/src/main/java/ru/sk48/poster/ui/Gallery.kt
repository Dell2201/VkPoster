package ru.sk48.poster.ui

import android.Manifest.permission.*
import android.content.ContentUris
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.*
import androidx.exifinterface.media.ExifInterface
import coil.compose.AsyncImage
import com.davemorrissey.labs.subscaleview.ImageSource
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView as Zoom
import kotlinx.coroutines.*
import ru.sk48.poster.MAX_PHOTOS

internal fun <T> togglePick(ids: List<T>, id: T, room: Int): List<T> = when {
    id in ids -> ids.filterNot { it == id }
    ids.size < room -> ids + id
    else -> ids
}
internal fun photoAngle(exif: Int) = when (exif) {
    6,7 -> 90
    3,4 -> 180
    8,5 -> 270
    else -> 0
}

@Composable
fun GalleryDialog(existing: List<Uri>, close: () -> Unit, system: () -> Unit, add: (List<Uri>) -> Unit) {
    val ctx = LocalContext.current
    val permissions = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED)
        Build.VERSION.SDK_INT >= 33 -> arrayOf(READ_MEDIA_IMAGES)
        else -> arrayOf(READ_EXTERNAL_STORAGE)
    }
    var access by remember { mutableStateOf(permissions.any { ctx.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        access = result.values.any { it }; denied = !access
    }
    val room = MAX_PHOTOS - existing.size
    var selected by rememberSaveable { mutableStateOf(arrayListOf<Uri>()) }
    var opened by rememberSaveable { mutableStateOf<Uri?>(null) }
    var photos by remember { mutableStateOf<List<Uri>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(access) {
        if (!access) return@LaunchedEffect
        try {
            photos = withContext(Dispatchers.IO) {
                val base = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                val items = ArrayList<Uri>()
                val cursor = ctx.contentResolver.query(base, arrayOf("_id"),null,null,"date_added DESC, _id DESC") ?: error("MediaStore")
                cursor.use { while (it.moveToNext()) {
                    ensureActive()
                    val uri = ContentUris.withAppendedId(base,it.getLong(0))
                    if (uri !in existing) items.add(uri)
                } }
                items
            }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { failed = true }
    }
    fun toggle(uri: Uri) { selected = ArrayList(togglePick(selected,uri,room)) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = close) { Text("Отмена") }
                    Text("${selected.size} из $room",Modifier.weight(1f))
                    Button(enabled = selected.isNotEmpty(),onClick = { add(selected) }) { Text("Добавить") }
                }
                if (!access) {
                    Column(Modifier.weight(1f).padding(20.dp).verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.Center) {
                        Text("Просмотр до выбора",style = MaterialTheme.typography.headlineSmall)
                        Text("Разрешите доступ к фотографиям, чтобы открывать оригиналы по нажатию. Просмотр работает на телефоне, без отправки снимков.",Modifier.padding(vertical = 16.dp))
                        Button(onClick = { request.launch(permissions) }) { Text("Разрешить доступ") }
                        if (denied) Text("Если запрос больше не появляется, разрешите доступ в настройках Android или выберите фото через систему.")
                    }
                } else {
                    Text("Нажмите на фото для просмотра, на кружок для выбора",Modifier.padding(8.dp),style = MaterialTheme.typography.bodySmall)
                    val list = photos
                    Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment = Alignment.Center) {
                        when {
                            failed -> Text("Не удалось открыть галерею. Используйте системный выбор.")
                            list == null -> CircularProgressIndicator()
                            list.isEmpty() -> Text("Нет доступных снимков")
                            else -> LazyVerticalGrid(GridCells.Adaptive(106.dp), horizontalArrangement = Arrangement.spacedBy(2.dp),verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                items(list,key = { it.toString() }) { uri ->
                                    val number = selected.indexOf(uri) + 1
                                    Box(Modifier.aspectRatio(1f).clickable { opened = uri }) {
                                        AsyncImage(uri,"Посмотреть фото",Modifier.fillMaxSize(),contentScale = ContentScale.Crop)
                                        IconButton(onClick = { toggle(uri) },enabled = number > 0 || selected.size < room,modifier = Modifier.align(Alignment.TopEnd)) {
                                            Box(Modifier.size(30.dp).background(if (number > 0) Color(0xFF1565C0) else Color.Black.copy(alpha=.42f),CircleShape).border(2.dp,Color.White,CircleShape),contentAlignment = Alignment.Center) {
                                                Text(if (number > 0) "$number" else "+",color = Color.White)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (selected.isEmpty()) TextButton(onClick = system, modifier = Modifier.fillMaxWidth()) { Text("Системный выбор фото") }
            }
        }
    }
    val list = photos ?: return
    opened?.let { uri ->
        val index = list.indexOf(uri)
        val picked = uri in selected
        if (index >= 0) PhotoViewer(uri,index,list.size,{ opened = list[it] },{ opened = null },
            if (picked) "Убрать" else if (selected.size < room) "Выбрать" else "Лимит фото", picked || selected.size < room) {
            toggle(uri); opened = null
        }
    }
}

@Composable
fun PhotoViewer(uri: Uri, index: Int, count: Int, move: (Int) -> Unit, close: () -> Unit, label: String, enabled: Boolean, action: () -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp),verticalAlignment = Alignment.CenterVertically) {
                Text("Фото ${index+1} / $count",Modifier.weight(1f),color = Color.White)
                TextButton(onClick = close) { Text("Закрыть",color = Color.White) }
            }
            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment = Alignment.Center) {
                key(uri) {
                    var orientation by remember { mutableStateOf<Int?>(null) }
                    var ready by remember { mutableStateOf(false) }
                    var error by remember { mutableStateOf(false) }
                    LaunchedEffect(uri) {
                        orientation = withContext(Dispatchers.IO) {
                            runCatching { context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION,1) } }.getOrNull() ?: 1
                        }
                    }
                    val exif = orientation
                    if (error) Text("Не удалось открыть оригинал. Попробуйте скачать снимок на телефон.",Modifier.padding(22.dp),color = Color.White)
                    else {
                        if (exif != null) AndroidView(modifier = Modifier.fillMaxSize(),onReset = null,onRelease = { it.recycle() },factory = { ctx ->
                            Zoom(ctx).apply {
                                setOrientation(photoAngle(exif))
                                if (exif in listOf(2,4,5,7)) scaleX = -1f
                                setMaxScale(8f)
                                setDoubleTapZoomScale(2f)
                                setOnImageEventListener(object : Zoom.DefaultOnImageEventListener() {
                                    override fun onReady() { ready = true }
                                    override fun onImageLoadError(e: Exception) { error = true }
                                    override fun onTileLoadError(e: Exception) { error = true }
                                })
                                setImage(ImageSource.uri(uri).tilingEnabled())
                            }
                        })
                        if (!ready) CircularProgressIndicator(color = Color.White)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp),horizontalArrangement = Arrangement.SpaceBetween,verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { move(index-1) }, enabled = index > 0) { Text("‹",color = if(index>0) Color.White else Color.DarkGray,style = MaterialTheme.typography.headlineMedium) }
                Button(onClick = action,enabled = enabled) { Text(label) }
                TextButton(onClick = { move(index+1) }, enabled = index+1 < count) { Text("›",color = if(index+1<count) Color.White else Color.DarkGray,style = MaterialTheme.typography.headlineMedium) }
            }
        }
    }
}
