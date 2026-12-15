package ru.sk48.poster.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import ru.sk48.poster.vm.PostViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: PostViewModel) {
    val state = vm.state
    androidx.activity.compose.BackHandler { vm.closeSettings() }
    var showKey by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = { Text("Настройки") },
                navigationIcon = {
                    IconButton(onClick = { vm.closeSettings() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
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
            Text("Постер 48 · версия ${ru.sk48.poster.BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SectionTitle("VK-приложение для входа")
            OutlinedTextField(
                value = state.clientId,
                enabled = state.signedInName.isBlank(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = state.clientId.isNotEmpty() && ru.sk48.poster.Groups.parse(state.clientId) == null,
                onValueChange = vm::setClientId,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("client_id (ID приложения VK ID)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
            Text(if (state.signedInName.isBlank()) "Укажите числовой ID вашего веб-приложения VK ID, не ID группы." else "Чтобы изменить ID приложения, сначала выйдите из VK.", style = MaterialTheme.typography.bodySmall)
            SectionTitle("VK ID")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (state.signedInName.isNotBlank()) {
                        Text("Вы вошли: ${state.signedInName}", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "ID ${state.signedInId} · токен обновляется автоматически",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { vm.logout() }) { Text("Выйти") }
                    } else {
                        Text("Вход не выполнен", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Нужен, чтобы публиковать посты в сообщества.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(enabled = ru.sk48.poster.Groups.parse(state.clientId) != null, onClick = { vm.openLogin() }) { Text("Войти через VK ID") }
                    }
                }
            }

            GroupSettings(vm)
            SectionTitle("DeepSeek")
            OutlinedTextField(
                value = state.deepSeekKey,
                onValueChange = vm::setDeepSeekKey,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("API-ключ DeepSeek") },
                placeholder = { Text("sk-…") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (showKey) "Скрыть ключ" else "Показать ключ"
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = state.deepSeekModel,
                onValueChange = vm::setDeepSeekModel,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Модель без фото (с фото — deepseek-flash)") },
                placeholder = { Text("deepseek-flash") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            var effortOpen by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = effortOpen,
                onExpandedChange = { effortOpen = it },
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
            ) {
                OutlinedTextField(
                    value = "${state.effort.title} (${state.effort.key})",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Уровень рассуждений (Effort)") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = effortOpen) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = effortOpen,
                    onDismissRequest = { effortOpen = false }
                ) {
                    ru.sk48.poster.ai.Effort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text("${option.title} (${option.key})") },
                            onClick = {
                                vm.setEffort(option)
                                effortOpen = false
                            }
                        )
                    }
                }
            }
            Text("Для постов с фото и без. Чем выше уровень, тем больше времени и токенов может потребоваться. Нажмите «Сохранить» для применения.",
                style = MaterialTheme.typography.bodySmall)
            SectionTitle("Стиль постов")
            Text("Общий для всех сообществ. Контакты, хештеги и правила цены добавляются отдельно.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = state.postStyle, onValueChange = vm::setPostStyle,
                label = { Text("Промпт и примеры для DeepSeek") }, modifier = Modifier.fillMaxWidth(),
                minLines = 5, maxLines = 10, shape = RoundedCornerShape(12.dp))
            OutlinedButton(onClick = vm::resetStyle) { Text("Вернуть стандартный промпт") }
            Text(
                "Вход через Web-приложение VK ID. Подтвердите доступ к стене, фото и сообществам. Токены с компьютера не нужны.\n\n" +
                    "Ключ DeepSeek берётся в кабинете platform.deepseek.com → API keys. Ключ и токены хранятся на телефоне в зашифрованном виде.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { vm.closeSettings() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Сохранить") }
        }
    }
}