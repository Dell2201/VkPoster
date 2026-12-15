package ru.sk48.poster.ui
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import ru.sk48.poster.vm.PostViewModel

@Composable
fun VkLoginDialog(vm: PostViewModel) {
    val state = vm.state
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = vm::dismissLogin,
        title = { Text("Вход через Chrome") },
        text = { Column {
            Text("Подтвердите вход в «Hermes». На странице oauth.vk.com/blank.html выберите ⋮ → Поделиться → Постер 48. Никому не отправляйте ссылку.")
            if (state.loggingIn) LinearProgressIndicator()
            state.loginError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = { TextButton(enabled = !state.loggingIn, onClick = { vm.openChrome(context) }) { Text(if (state.chromeLogin) "Начать заново" else "Открыть Chrome") } },
        dismissButton = { TextButton(enabled = !state.loggingIn, onClick = vm::dismissLogin) { Text("Отмена") } }
    )
}