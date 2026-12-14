package id.rizzdevs.coders

import android.graphics.Typeface
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.schemes.SchemeDarcula

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(darkColorScheme(primary = Color(0xFF007ACC), background = Color(0xFF1E1E1E), surface = Color(0xFF252526))) {
                Surface(Modifier.fillMaxSize()) { App() }
            }
        }
    }
}

@Composable
fun App(vm: MainViewModel = viewModel()) {
    var editing by remember { mutableStateOf(false) }
    var create by remember { mutableStateOf<Boolean?>(null) }
    var menu by remember { mutableStateOf<DocumentFile?>(null) }
    var closing by remember { mutableStateOf<Tab?>(null) }
    var input by remember { mutableStateOf("") }
    val folderPicker = rememberLauncherForActivityResult(OpenDocumentTree()) { it?.let { u -> vm.openFolder(u); editing = false } }
    val filePicker = rememberLauncherForActivityResult(OpenDocument()) {
        it?.let { u -> vm.open(u, DocumentFile.fromSingleUri(vm.getApplication(), u)?.name ?: "file"); editing = true }
    }
    BackHandler(editing || vm.folders.size > 1) { if (editing) editing = false else vm.up() }

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton({ folderPicker.launch(null) }) { Text("Folder") }
            TextButton({ filePicker.launch(arrayOf("*/*")) }) { Text("File") }
            TextButton({ editing = !editing }) { Text(if (editing) "Explorer" else "Editor") }
        }
        vm.message?.let { Text(it, Modifier.fillMaxWidth().clickable { vm.message = null }.padding(8.dp)) }
        if (editing) EditorPage(vm) { closing = it } else {
            if (vm.folders.isEmpty()) Text("Coders — Code Anywhere. Buka folder untuk mulai.", Modifier.padding(16.dp))
            else Row {
                if (vm.folders.size > 1) TextButton({ vm.up() }) { Text("‹ Naik") }
                TextButton({ input = ""; create = false }) { Text("+ File") }
                TextButton({ input = ""; create = true }) { Text("+ Folder") }
                TextButton({ vm.refresh() }) { Text("Refresh") }
            }
            LazyColumn(Modifier.weight(1f)) {
                items(vm.files, key = { it.first.uri.toString() }) { (f, isDir) ->
                    val name = vm.names[f.uri] ?: "?"
                    Row {
                        Text((if (isDir) "📁 " else "📄 ") + name, Modifier.weight(1f).clickable {
                            if (isDir) vm.enter(f) else { vm.open(f.uri, name); editing = true }
                        }.padding(16.dp))
                        TextButton({ input = name; menu = f }) { Text("⋮") }
                    }
                }
            }
        }
    }
    create?.let { folder ->
        AlertDialog({ create = null },
            confirmButton = { TextButton({ if (input.isNotBlank()) vm.create(input.trim(), folder); create = null }) { Text("Buat") } },
            title = { Text(if (folder) "Folder baru" else "File baru") },
            text = { OutlinedTextField(input, { input = it }, singleLine = true) })
    }
    menu?.let { f ->
        var confirm by remember(f) { mutableStateOf(false) }
        AlertDialog({ menu = null },
            confirmButton = { TextButton({ if (input.isNotBlank()) vm.rename(f, input.trim()); menu = null }) { Text("Ganti nama") } },
            dismissButton = { TextButton({ if (confirm) { vm.delete(f); menu = null } else confirm = true }) { Text(if (confirm) "Yakin hapus?" else "Hapus") } },
            text = { OutlinedTextField(input, { input = it }, singleLine = true) })
    }
    closing?.let { tab ->
        AlertDialog({ closing = null }, title = { Text("Simpan ${tab.name}?") },
            confirmButton = { TextButton({ vm.save(tab) { if (!tab.dirty) vm.close(tab) }; closing = null }) { Text("Save") } },
            dismissButton = { Row {
                TextButton({ vm.close(tab); closing = null }) { Text("Discard") }
                TextButton({ closing = null }) { Text("Cancel") }
            } })
    }
}

@Composable
fun ColumnScope.EditorPage(vm: MainViewModel, askClose: (Tab) -> Unit) {
    val tab = vm.current ?: return Text("Belum ada file terbuka", Modifier.padding(16.dp))
    var editor by remember { mutableStateOf<CodeEditor?>(null) }
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        vm.tabs.forEach { t ->
            TextButton({ vm.current = t }) { Text((if (t == tab) "▸ " else "") + t.name + if (t.dirty) " ●" else "") }
            TextButton({ if (t.dirty) askClose(t) else vm.close(t) }) { Text("×") }
        }
    }
    Row {
        TextButton({ vm.save(tab) }) { Text("Save") }
        TextButton({ editor?.undo() }) { Text("Undo") }
        TextButton({ editor?.redo() }) { Text("Redo") }
    }
    key(tab.uri) {
        AndroidView(modifier = Modifier.weight(1f).fillMaxWidth(), factory = { context ->
            CodeEditor(context).apply {
                colorScheme = SchemeDarcula()
                typefaceText = Typeface.MONOSPACE
                setTextSize(14f)
                setText(tab.content)
                subscribeEvent(ContentChangeEvent::class.java) { e, _ ->
                    if (e.action != ContentChangeEvent.ACTION_SET_NEW_TEXT) tab.dirty = true
                }
                editor = this
            }
        }, onRelease = { it.release() })
    }
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        listOf("{}", "()", "[]", "<>", ";", ":", "=", "=>", ".", ",", "'", "\"", "/", "_").forEach { s ->
            TextButton({ editor?.insertText(s, if (s in listOf("{}", "()", "[]", "<>")) 1 else s.length) }) { Text(s) }
        }
    }
}
