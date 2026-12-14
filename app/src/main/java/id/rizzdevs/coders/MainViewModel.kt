package id.rizzdevs.coders

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.*
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.rosemoe.sora.text.Content
import kotlinx.coroutines.*
import java.nio.ByteBuffer

class Tab(val uri: Uri, val name: String, val content: Content) { var dirty by mutableStateOf(false) }

class Node(val file: DocumentFile, val name: String, val dir: Boolean, val path: String)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val resolver = app.contentResolver
    private val prefs = app.getSharedPreferences("coders", 0)
    var root by mutableStateOf<DocumentFile?>(null)
    val children = mutableStateMapOf<String, List<Node>>()
    var expanded by mutableStateOf(setOf<String>())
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
        root = DocumentFile.fromTreeUri(getApplication(), uri)
        expanded = emptySet()
        children.clear()
        refresh()
    }

    private fun list(dir: DocumentFile, path: String) = dir.listFiles()
        .map { val n = it.name ?: "?"; Node(it, n, it.isDirectory, if (path.isEmpty()) n else "$path/$n") }
        .sortedWith(compareBy<Node> { !it.dir }.thenBy { it.name.lowercase() })

    fun refresh() = io {
        val top = root ?: return@io
        val open = expanded
        val result = withContext(Dispatchers.IO) {
            val map = hashMapOf("" to list(top, ""))
            open.sortedBy { it.length }.forEach { path ->
                map.values.flatten().find { it.dir && it.path == path }?.let { map[path] = list(it.file, path) }
            }
            map
        }
        children.clear()
        children.putAll(result)
    }

    fun visible(path: String = ""): List<Node> = children[path].orEmpty().flatMap {
        if (it.dir && it.path in expanded) listOf(it) + visible(it.path) else listOf(it)
    }

    fun toggle(node: Node) {
        if (node.path in expanded) expanded = expanded - node.path
        else { expanded = expanded + node.path; refresh() }
    }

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

    fun create(path: String, folder: Boolean) = io {
        var dir = root ?: error("Buka folder dulu")
        val parts = path.split('/').map { it.trim() }.filter { it.isNotEmpty() }
        require(parts.isNotEmpty() && parts.none { it == "." || it == ".." }) { "Path tidak valid" }
        val made = withContext(Dispatchers.IO) {
            parts.dropLast(1).forEach { part ->
                val next = dir.findFile(part) ?: dir.createDirectory(part) ?: error("Gagal membuat folder $part")
                require(next.isDirectory) { "$part bukan folder" }
                dir = next
            }
            require(dir.findFile(parts.last()) == null) { "Nama sudah ada" }
            (if (folder) dir.createDirectory(parts.last()) else dir.createFile("application/octet-stream", parts.last()))
                ?: error("Penyedia file menolak")
        }
        expanded = expanded + (1 until parts.size).map { parts.take(it).joinToString("/") }
        refresh()
        message = "Berhasil dibuat"
        if (!folder) open(made.uri, parts.last())
    }

    private fun affected(node: Node): List<Tab> {
        val id = DocumentsContract.getDocumentId(node.file.uri)
        return tabs.filter {
            val other = runCatching { DocumentsContract.getDocumentId(it.uri) }.getOrNull()
            it.uri == node.file.uri || other == id || other?.startsWith("$id/") == true
        }
    }

    fun rename(node: Node, name: String) = io {
        val open = affected(node)
        check(open.none { it.dirty }) { "Simpan file yang berubah dulu" }
        check(withContext(Dispatchers.IO) { node.file.renameTo(name) }) { "Ganti nama ditolak" }
        open.forEach { close(it) }
        refresh()
        message = "Nama diganti"
    }

    fun delete(node: Node) = io {
        val open = affected(node)
        check(withContext(Dispatchers.IO) { node.file.delete() }) { "Hapus ditolak penyedia file" }
        open.forEach { close(it) }
        expanded = expanded - node.path
        refresh()
        message = "Dihapus"
    }
}
