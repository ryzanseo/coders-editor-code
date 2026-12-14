package id.rizzdevs.coders

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.rosemoe.sora.text.Content
import kotlinx.coroutines.*
import java.nio.ByteBuffer

class Tab(val uri: Uri, val name: String, val content: Content) { var dirty by mutableStateOf(false) }

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val resolver = app.contentResolver
    private val prefs = app.getSharedPreferences("coders", 0)
    var folders by mutableStateOf(listOf<DocumentFile>())
    var files by mutableStateOf(listOf<Pair<DocumentFile, Boolean>>())
    var names by mutableStateOf(mapOf<Uri, String>())
    val tabs = mutableStateListOf<Tab>()
    var current by mutableStateOf<Tab?>(null)
    var message by mutableStateOf<String?>(null)

    init { prefs.getString("root", null)?.let { openFolder(Uri.parse(it)) } }

    private fun io(block: suspend CoroutineScope.() -> Unit) = viewModelScope.launch {
        try { block() } catch (e: CancellationException) { throw e }
        catch (e: Exception) { message = e.message ?: "Operasi gagal" }
    }

    fun openFolder(uri: Uri) = io {
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        prefs.edit().putString("root", uri.toString()).apply()
        folders = listOfNotNull(DocumentFile.fromTreeUri(getApplication(), uri))
        refresh()
    }

    fun refresh() = io {
        val dir = folders.lastOrNull() ?: return@io
        val result = withContext(Dispatchers.IO) {
            dir.listFiles().map { Triple(it, it.isDirectory, it.name ?: "?") }
                .sortedWith(compareBy({ !it.second }, { it.third.lowercase() }))
        }
        names = result.associate { it.first.uri to it.third }
        files = result.map { it.first to it.second }
    }

    fun enter(dir: DocumentFile) { folders = folders + dir; files = emptyList(); refresh() }
    fun up() { folders = folders.dropLast(1); refresh() }

    fun open(uri: Uri, name: String) = io {
        tabs.find { it.uri == uri }?.let { current = it; return@io }
        val text = withContext(Dispatchers.IO) {
            val bytes = resolver.openInputStream(uri)!!.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    out.write(buf, 0, n)
                    require(out.size() <= 5_000_000) { "File lebih dari 5 MB" }
                }
                out.toByteArray()
            }
            require(0.toByte() !in bytes) { "File biner tidak didukung" }
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        }
        val tab = tabs.find { it.uri == uri } ?: Tab(uri, name, Content(text)).also { tabs.add(it) }
        current = tab
    }

    fun save(tab: Tab, then: () -> Unit = {}) = io {
        val text = tab.content.toString()
        withContext(Dispatchers.IO) {
            resolver.openOutputStream(tab.uri, "wt")!!.use { it.write(text.toByteArray()) }
        }
        tab.dirty = tab.content.toString() != text
        message = "Tersimpan"
        then()
    }

    fun close(tab: Tab) { tabs.remove(tab); if (current == tab) current = tabs.lastOrNull() }

    private fun change(op: (DocumentFile) -> Boolean) = io {
        val dir = folders.lastOrNull() ?: return@io
        check(withContext(Dispatchers.IO) { op(dir) }) { "Operasi ditolak penyedia file" }
        refresh()
    }
    fun create(name: String, folder: Boolean) = change {
        require(it.findFile(name) == null) { "Nama sudah ada" }
        (if (folder) it.createDirectory(name) else it.createFile("application/octet-stream", name)) != null
    }
    private fun requireClosed() = check(tabs.isEmpty()) { "Tutup semua tab dulu" }
    fun rename(f: DocumentFile, name: String) = change { requireClosed(); f.renameTo(name) }
    fun delete(f: DocumentFile) = change { requireClosed(); f.delete() }
}
