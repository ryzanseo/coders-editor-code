package id.rizzdevs.coders

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.caverock.androidsvg.SVG

private val cache = HashMap<String, ImageBitmap?>()
private val types = ("html=html htm=html js=javascript mjs=javascript cjs=javascript ts=typescript jsx=react tsx=react_ts " +
    "css=css scss=sass sass=sass less=less json=json ipynb=jupyter py=python cpp=cpp cc=cpp hpp=hpp c=c h=h cs=csharp " +
    "php=php svelte=svelte vue=vue kt=kotlin kts=kotlin java=java go=go rs=rust rb=ruby swift=swift dart=dart lua=lua r=r " +
    "sql=database db=database md=markdown txt=document csv=table tsv=table xml=xml yml=yaml yaml=yaml toml=toml " +
    "ini=settings env=tune sh=console bat=console ps1=powershell dockerfile=docker log=log png=image jpg=image svg=svg pdf=pdf zip=zip gradle=gradle")
    .split(" ").associate { it.substringBefore('=') to it.substringAfter('=') }

fun fileIcon(context: Context, name: String): ImageBitmap? {
    val icon = types[name.substringAfterLast('.').lowercase()] ?: "file"
    return cache.getOrPut(icon) {
        runCatching {
            val svg = SVG.getFromAsset(context.assets, "icons/$icon.svg")
            svg.setDocumentWidth("100%")
            svg.setDocumentHeight("100%")
            val bitmap = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
            svg.renderToCanvas(Canvas(bitmap))
            bitmap.asImageBitmap()
        }.getOrNull()
    }
}
