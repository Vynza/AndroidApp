package com.vynza.music.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.vynza.music.data.model.Playlist
import com.vynza.music.data.model.Song

@Composable
internal fun AccountScreen(model: ListenerViewModel) {
    val user = model.user
    if (user != null) {
        var name by rememberSaveable(user.id) { mutableStateOf(user.username) }
        var photo by rememberSaveable(user.id) { mutableStateOf(user.avatarUrl.orEmpty()) }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(user.email, style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Nama pengguna") })
            OutlinedTextField(photo, { photo = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("URL foto profil HTTPS") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            Button(onClick = { model.updateProfile(name.trim(), photo.trim()) },
                enabled = !model.working && name.trim().length in 2..50 && (photo.isBlank() || photo.startsWith("https://"))) {
                Text("Simpan profil")
            }
            OutlinedButton(onClick = model::signOut, enabled = !model.working) { Text("Keluar") }
        }
        return
    }
    var signup by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (signup) "Daftar akun" else "Masuk", style = MaterialTheme.typography.headlineSmall)
        if (signup) OutlinedTextField(name, { name = it }, label = { Text("Nama pengguna") },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Email") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Kata sandi") }, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        Button(onClick = { model.signIn(email.trim(), password, if (signup) name.trim() else null) },
            enabled = !model.working && '@' in email && password.isNotBlank() &&
                (!signup || (name.trim().length in 2..50 && password.length >= 6))) {
            Text(if (signup) "Daftar" else "Masuk")
        }
        TextButton(onClick = { signup = !signup }) { Text(if (signup) "Sudah punya akun? Masuk" else "Buat akun baru") }
    }
}

@Composable
internal fun PlaylistNameDialog(onClose: () -> Unit, onSave: (String) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    AlertDialog(onDismissRequest = onClose, title = { Text("Playlist baru") },
        text = { OutlinedTextField(title, { title = it }, singleLine = true, label = { Text("Nama playlist") }) },
        confirmButton = { Button(enabled = title.trim().length in 1..100, onClick = { onSave(title.trim()) }) { Text("Buat") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Batal") } })
}

@Composable
internal fun PlaylistPicker(song: Song, playlists: List<Playlist>, onClose: () -> Unit, onPick: (Playlist) -> Unit) {
    AlertDialog(onDismissRequest = onClose, title = { Text(song.title) }, text = {
        LazyColumn(Modifier.heightIn(max = 260.dp)) {
            items(playlists, key = Playlist::id) { playlist ->
                TextButton(onClick = { onPick(playlist) }, modifier = Modifier.fillMaxWidth()) { Text(playlist.title) }
            }
        }
    }, confirmButton = { TextButton(onClick = onClose) { Text("Tutup") } })
}
