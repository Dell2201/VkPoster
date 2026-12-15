package ru.sk48.poster.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.sk48.poster.vm.PostViewModel

@Composable
fun AppRoot(vm: PostViewModel = viewModel()) {
    val state = vm.state
    if (state.loading || state.storageError) {
        Text(if (state.loading) "Открываем настройки…" else "Защищённое хранилище недоступно. Разблокируйте телефон и перезапустите приложение. Ключи не записаны открытым текстом.", Modifier.padding(36.dp))
        return
    }
    if (state.showSettings) {
        SettingsScreen(vm)
    } else {
        ComposerScreen(vm)
    }
    if (state.showLogin) {
        VkLoginDialog(vm)
    }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = 18.dp, bottom = 8.dp)
    )
}
