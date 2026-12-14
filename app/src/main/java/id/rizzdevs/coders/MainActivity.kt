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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.event.SelectionChangeEvent
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme as C
import io.github.rosemoe.sora.widget.schemes.SchemeDarcula

private val Bg = Color(0xFF1E1E1E)
private val Panel = Color(0xFF252526)
private val Side = Color(0xFF181818)
private val Ink = Color(0xFFCCCCCC)
private val Muted = Color(0xFF858585)
private val Line = Color(0xFF333333)
private val Accent = Color(0xFF007ACC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(darkColorScheme(primary = Accent, onPrimary = Color.White, background = Bg, surface = Panel, onBackground = Ink, onSurface = Ink)) {
                Surface(Modifier.fillMaxSize(), color = Bg) { App() }
            }
        }
    }
}

@Composable
private fun Action(label: String, color: Color = Ink, onClick: () -> Unit) =
    Box(Modifier.defaultMinSize(48.dp, 48.dp).clickable(onClick = onClick).padding(horizontal = 12.dp), Alignment.Center) {
        Text(label, color = color, fontSize = 14.sp)
    }

@Composable
private fun Header(title: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().background(Side).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        actions()
        Spacer(Modifier.height(48.dp))
    }
    HorizontalDivider(color = Line)
}

@Composable
private fun Badge(name: String, folder: Boolean) {
    val ext = name.substringAfterLast('.', "").lowercase()
    val color = when (ext) {
        "js", "jsx", "json" -> Color(0xFFE5C07B)
        "ts", "tsx", "css", "kt" -> Color(0xFF519ABA)
        "html", "xml", "java", "rs" -> Color(0xFFE37933)
        "py", "go", "md" -> Color(0xFF4EC9B0)
        else -> Muted
    }
    Text(if (folder) "▸" else ext.take(4).uppercase().ifEmpty { "≡" }, Modifier.width(40.dp),
        color = if (folder) Ink else color, fontSize = if (folder) 18.sp else 11.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun App(vm: MainViewModel = viewModel()) {
    var page by remember { mutableIntStateOf(0) }
    var create by remember { mutableStateOf<Boolean?>(null) }
    var renaming by remember { mutableStateOf<DocumentFile?>(null) }
    var deleting by remember { mutableStateOf<DocumentFile?>(null) }
    var closing by remember { mutableStateOf<Tab?>(null) }
    var input by remember { mutableStateOf("") }
    val folderPicker = rememberLauncherForActivityResult(OpenDocumentTree()) { it?.let { u -> vm.openFolder(u); page = 1 } }
    val filePicker = rememberLauncherForActivityResult(OpenDocument()) {
        it?.let { u -> vm.open(u, DocumentFile.fromSingleUri(vm.getApplication(), u)?.name ?: "file"); page = 2 }
    }
    BackHandler(page != 0) { if (page == 2) page = 1 else if (vm.folders.size > 1) vm.up() else page = 0 }

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        Column(Modifier.weight(1f)) {
            when (page) {
                0 -> Column(Modifier.padding(24.dp)) {
                    Spacer(Modifier.height(24.dp))
                    Text("CODERS", fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Text("Your code. Anywhere.", color = Muted)
                    Spacer(Modifier.height(32.dp))
                    Button({ folderPicker.launch(null) }, Modifier.fillMaxWidth().height(48.dp), shape = MaterialTheme.shapes.small) { Text("Open Folder") }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton({ filePicker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth().height(48.dp), shape = MaterialTheme.shapes.small) { Text("Open File") }
                }
                1 -> {
                    Header(vm.folders.lastOrNull()?.name?.uppercase() ?: "EXPLORER") {
                        if (vm.folders.isNotEmpty()) {
                            if (vm.folders.size > 1) Action("↑") { vm.up() }
                            Action("↻") { vm.refresh() }
                            Action("+ File", Accent) { input = ""; create = false }
                            Action("+ Folder", Accent) { input = ""; create = true }
                        }
                    }
                    if (vm.folders.isEmpty()) Action("Open Folder", Accent) { folderPicker.launch(null) }
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(vm.files, key = { it.first.uri.toString() }) { (f, isDir) ->
                            val name = vm.names[f.uri] ?: "?"
                            var menu by remember { mutableStateOf(false) }
                            Row(Modifier.fillMaxWidth().clickable {
                                if (isDir) vm.enter(f) else { vm.open(f.uri, name); page = 2 }
                            }.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Badge(name, isDir)
                                Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Box {
                                    Action("⋮", Muted) { menu = true }
                                    DropdownMenu(menu, { menu = false }) {
                                        DropdownMenuItem({ Text("Ganti nama") }, { menu = false; input = name; renaming = f })
                                        DropdownMenuItem({ Text("Hapus") }, { menu = false; deleting = f })
                                    }
                                }
                            }
                        }
                    }
                }
                else -> EditorPage(vm) { closing = it }
            }
        }
        vm.message?.let { Text(it, Modifier.fillMaxWidth().background(Line).clickable { vm.message = null }.padding(12.dp), fontSize = 12.sp) }
        if (!(page == 2 && vm.current != null)) Row(Modifier.fillMaxWidth().background(Side)) {
            listOf("Home", "Explorer", "Editor").forEachIndexed { i, label ->
                Box(Modifier.weight(1f).height(52.dp).clickable { page = i }, Alignment.Center) {
                    Text(label, color = if (page == i) Accent else Muted, fontSize = 12.sp)
                }
            }
        }
    }

    val folder = create
    val old = renaming
    if (folder != null || old != null) {
        val dismiss = { create = null; renaming = null }
        AlertDialog(dismiss,
            title = { Text(if (old != null) "Ganti nama" else if (folder == true) "Folder baru" else "File baru") },
            text = { OutlinedTextField(input, { input = it }, singleLine = true) },
            confirmButton = { TextButton({
                if (input.isNotBlank()) { if (old != null) vm.rename(old, input.trim()) else vm.create(input.trim(), folder == true) }
                dismiss()
            }) { Text("OK") } },
            dismissButton = { TextButton(dismiss) { Text("Batal") } })
    }
    deleting?.let { f ->
        AlertDialog({ deleting = null }, title = { Text("Hapus ${vm.names[f.uri]}?") },
            confirmButton = { TextButton({ vm.delete(f); deleting = null }) { Text("Hapus") } },
            dismissButton = { TextButton({ deleting = null }) { Text("Batal") } })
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

private fun scheme() = SchemeDarcula().apply {
    mapOf(C.WHOLE_BACKGROUND to 0xFF1E1E1E, C.LINE_NUMBER_BACKGROUND to 0xFF1E1E1E, C.LINE_NUMBER to 0xFF858585,
        C.LINE_DIVIDER to 0xFF333333, C.CURRENT_LINE to 0xFF2A2A2A, C.SELECTED_TEXT_BACKGROUND to 0xFF264F78,
        C.TEXT_NORMAL to 0xFFD4D4D4, C.KEYWORD to 0xFF569CD6, C.COMMENT to 0xFF6A9955, C.LITERAL to 0xFFCE9178,
        C.HTML_TAG to 0xFF4EC9B0, C.ATTRIBUTE_VALUE to 0xFFB5CEA8, C.FUNCTION_NAME to 0xFFDCDCAA
    ).forEach { (id, color) -> setColor(id, color.toInt()) }
}

@Composable
private fun ColumnScope.EditorPage(vm: MainViewModel, askClose: (Tab) -> Unit) {
    val tab = vm.current ?: return Text("Belum ada file terbuka", Modifier.padding(24.dp), color = Muted)
    var editor by remember { mutableStateOf<CodeEditor?>(null) }
    var cursor by remember(tab.uri) { mutableStateOf("Ln 1 : 1") }
    Header(tab.name) {
        Action("↶") { editor?.undo() }
        Action("↷") { editor?.redo() }
        Action("Save", if (tab.dirty) Accent else Muted) { vm.save(tab) }
    }
    Row(Modifier.fillMaxWidth().background(Panel).horizontalScroll(rememberScrollState())) {
        vm.tabs.forEach { t ->
            Row(Modifier.background(if (t == tab) Bg else Panel), verticalAlignment = Alignment.CenterVertically) {
                Action(t.name + if (t.dirty) " ●" else "", if (t == tab) Ink else Muted) { vm.current = t }
                Action("×", Muted) { if (t.dirty) askClose(t) else vm.close(t) }
            }
        }
    }
    key(tab.uri) {
        AndroidView(modifier = Modifier.weight(1f).fillMaxWidth(), factory = { context ->
            CodeEditor(context).apply {
                colorScheme = scheme()
                typefaceText = Typeface.MONOSPACE
                typefaceLineNumber = Typeface.MONOSPACE
                setTextSize(14f)
                setEditorLanguage(SimpleHighlight(tab.name.substringAfterLast('.').lowercase()))
                setText(tab.content)
                subscribeEvent(ContentChangeEvent::class.java) { e, _ ->
                    if (e.action != ContentChangeEvent.ACTION_SET_NEW_TEXT) tab.dirty = true
                }
                subscribeEvent(SelectionChangeEvent::class.java) { e, _ -> cursor = "Ln ${e.left.line + 1} : ${e.left.column + 1}" }
                editor = this
            }
        }, onRelease = { it.release() })
    }
    Row(Modifier.fillMaxWidth().background(Panel).horizontalScroll(rememberScrollState())) {
        listOf("{}", "()", "[]", "<>", ";", ":", "=", "=>", ".", ",", "'", "\"", "/", "_").forEach { s ->
            Action(s) { editor?.insertText(s, if (s in listOf("{}", "()", "[]", "<>")) 1 else s.length) }
        }
    }
    Row(Modifier.fillMaxWidth().background(Accent).padding(horizontal = 12.dp, vertical = 4.dp), Arrangement.SpaceBetween) {
        listOf(tab.name.substringAfterLast('.', "txt").uppercase(), "UTF-8", cursor).forEach { Text(it, color = Color.White, fontSize = 12.sp) }
    }
}
