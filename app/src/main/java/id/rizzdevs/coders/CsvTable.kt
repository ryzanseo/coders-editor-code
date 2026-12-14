package id.rizzdevs.coders

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun parse(text: String, sep: Char): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (quoted) {
            if (c != '"') cell.append(c)
            else if (text.getOrNull(i + 1) == '"') { cell.append('"'); i++ }
            else quoted = false
        } else when (c) {
            '"' -> if (cell.isEmpty()) quoted = true else cell.append(c)
            sep -> { row.add(cell.toString()); cell.clear() }
            '\n' -> { row.add(cell.toString()); cell.clear(); rows.add(row); row = mutableListOf() }
            '\r' -> {}
            else -> cell.append(c)
        }
        i++
    }
    if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
    return rows
}

private fun column(i: Int): String = (if (i >= 26) column(i / 26 - 1) else "") + ('A' + i % 26)

@Composable
private fun Cell(text: String, width: Int, header: Boolean, onClick: () -> Unit = {}) {
    Text(text, Modifier.width(width.dp).height(40.dp).background(if (header) Color(0xFF2D2D30) else Color.Transparent)
        .border(0.5.dp, Color(0xFF3C3C3C)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun CsvTable(tab: Tab, modifier: Modifier) {
    var version by remember(tab.uri) { mutableIntStateOf(0) }
    val text = remember(tab.uri, version) { tab.content.toString() }
    if (text.length > 500_000) return Box(modifier) { Text("File terlalu besar untuk mode tabel, pakai mode Teks.", Modifier.padding(16.dp)) }
    val first = text.substringBefore('\n')
    val sep = if (tab.name.endsWith(".tsv", true)) '\t' else if (first.count { it == ';' } > first.count { it == ',' }) ';' else ','
    val rows = remember(text) { parse(text, sep) }
    val columns = maxOf(1, rows.maxOfOrNull { it.size } ?: 1)
    var editing by remember(tab.uri) { mutableStateOf<Pair<Int, Int>?>(null) }
    var input by remember { mutableStateOf("") }

    fun write(data: List<List<String>>) {
        val newline = if ("\r\n" in text) "\r\n" else "\n"
        val out = data.joinToString(newline) { row ->
            row.joinToString(sep.toString()) { v ->
                if (v.any { it == sep || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
            }
        } + if (text.endsWith("\n")) newline else ""
        val c = tab.content
        c.replace(0, 0, c.lineCount - 1, c.getColumnCount(c.lineCount - 1), out)
        tab.dirty = true
        version++
    }

    Column(modifier.fillMaxWidth()) {
        Row {
            TextButton({ write(rows + listOf(List(columns) { "" })) }) { Text("+ Baris") }
            TextButton({ write(rows.ifEmpty { listOf(emptyList()) }.map { it + List(columns + 1 - it.size) { "" } }) }) { Text("+ Kolom") }
        }
        Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            LazyColumn(Modifier.width((48 + columns * 120).dp).fillMaxHeight()) {
                item { Row { Cell("", 48, true); repeat(columns) { Cell(column(it), 120, true) } } }
                itemsIndexed(rows) { r, row ->
                    Row {
                        Cell("${r + 1}", 48, true)
                        repeat(columns) { c ->
                            Cell(row.getOrElse(c) { "" }, 120, false) { input = row.getOrElse(c) { "" }; editing = r to c }
                        }
                    }
                }
            }
        }
    }
    editing?.let { (r, c) ->
        AlertDialog({ editing = null }, title = { Text("Sel ${column(c)}${r + 1}") },
            text = { OutlinedTextField(input, { input = it }) },
            confirmButton = { TextButton({
                val data = rows.map { it.toMutableList() }
                while (data[r].size <= c) data[r].add("")
                data[r][c] = input
                write(data)
                editing = null
            }) { Text("OK") } },
            dismissButton = { TextButton({ editing = null }) { Text("Batal") } })
    }
}
