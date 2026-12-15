package ru.sk48.poster.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

import ru.sk48.poster.vm.PostViewModel

@Composable
fun GroupSettings(vm: PostViewModel) {
    val s = vm.state
    SectionTitle("Сообщества")
    var deleting by remember { mutableStateOf<ru.sk48.poster.Community?>(null) }
    if (s.communities.isEmpty()) Text("Нет добавленных сообществ")
    deleting?.let { group ->
        AlertDialog(onDismissRequest={deleting=null},title={Text("Удалить «${group.displayName}»?")},
            text={Text("Только из приложения. Само сообщество и записи в VK останутся. Если группа выбрана, текст её черновика будет очищен.")},
            confirmButton={TextButton(onClick={vm.editGroup(group); vm.saveGroup(group,true); deleting=null}) { Text("Удалить") }},
            dismissButton={TextButton(onClick={deleting=null}) { Text("Отмена") }})
    }
    s.communities.forEach { g ->
        Row(Modifier.fillMaxWidth().padding(vertical=5.dp), verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(g.displayName, style=MaterialTheme.typography.titleSmall)
                Text("ID ${g.id}",style=MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { vm.editGroup(g) }) {
                Icon(Icons.Default.Edit, contentDescription = "Изменить «${g.displayName}»",
                    tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = { deleting = g }) {
                Icon(Icons.Default.Close, contentDescription = "Удалить «${g.displayName}» из списка",
                    tint = MaterialTheme.colorScheme.error)
            }
        }
    }
    OutlinedButton(onClick={vm.editGroup()},modifier=Modifier.fillMaxWidth()) { Text("+ Добавить сообщество по ID") }
    if (!s.groupEditor) return
    val g = s.groupDraft
    val editing = g != null && s.communities.any { it.id == g.id }
    var input by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable(g?.id) { mutableStateOf(g?.phone.orEmpty()) }
    var site by rememberSaveable(g?.id) { mutableStateOf(g?.site.orEmpty()) }
    var address by rememberSaveable(g?.id) { mutableStateOf(g?.address.orEmpty()) }
    var tags by rememberSaveable(g?.id) { mutableStateOf(g?.hashtags.orEmpty()) }
    var about by rememberSaveable(g?.id) { mutableStateOf(g?.about.orEmpty()) }
    AlertDialog(onDismissRequest=vm::closeGroup,
        title={Text(if (editing) "Изменить сообщество" else "Новое сообщество")},
        text={ Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            if (g == null) {
                Text("Введите ID группы, которой управляете. Только цифры, без минуса.")
                OutlinedTextField(input,{input=it},label={Text("ID сообщества VK")},singleLine=true,enabled=!s.checkingGroup,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
                if (s.checkingGroup) LinearProgressIndicator()
                s.groupError?.let { Text(it,color=MaterialTheme.colorScheme.error) }
            } else {
                Text("${g.displayName} · ID ${g.id}",style=MaterialTheme.typography.titleSmall)
                Text("Все поля ниже необязательны. Они используются при генерации текста.",style=MaterialTheme.typography.bodySmall)
                OutlinedTextField(about,{about=it},label={Text("Чем занимаетесь")})
                OutlinedTextField(phone,{phone=it},label={Text("Телефон")},singleLine=true)
                OutlinedTextField(site,{site=it},label={Text("Сайт")},singleLine=true)
                OutlinedTextField(address,{address=it},label={Text("Город или адрес")},singleLine=true)
                OutlinedTextField(tags,{tags=it},label={Text("Хештеги через пробел")})
            }
        } },
        confirmButton={TextButton(enabled=!s.checkingGroup && (g!=null || input.isNotBlank()),onClick={
            if (g==null) vm.checkGroup(input) else vm.saveGroup(g.copy(phone=phone.trim(),site=site.trim(),address=address.trim(),hashtags=tags.trim(),about=about.trim()))
        }) { Text(if (g==null) "Проверить" else "Сохранить") }},
        dismissButton={TextButton(enabled=!s.checkingGroup,onClick=vm::closeGroup) { Text("Отмена") }})
}