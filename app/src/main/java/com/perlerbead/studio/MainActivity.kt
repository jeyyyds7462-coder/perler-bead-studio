package com.perlerbead.studio

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val palette = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFFFF0000, 0xFFFF8C00, 0xFFFFFF00,
    0xFF00AA44, 0xFF00AEEF, 0xFF2455CC, 0xFF8A2BE2, 0xFFFF69B4,
    0xFF8B4513, 0xFF808080, 0xFFFFC0A0, 0xFFB0D8FF, 0xFFB7E4C7
).map { it.toInt() }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { StudioScreen() } }
    }
}

@Composable
private fun StudioScreen() {
    val context = LocalContext.current
    var source by remember { mutableStateOf<Bitmap?>(null) }
    var grid by remember { mutableStateOf<IntArray?>(null) }
    var gridW by remember { mutableIntStateOf(32) }
    var gridH by remember { mutableIntStateOf(32) }
    var counts by remember { mutableStateOf(emptyMap<Int, Int>()) }
    var selectedTab by remember { mutableIntStateOf(0) }

    fun convert() {
        val bmp = source ?: return
        val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
        gridW = gridW.coerceIn(8, 100)
        gridH = (gridW / ratio).roundToInt().coerceIn(8, 100)
        val scaled = Bitmap.createScaledBitmap(bmp, gridW, gridH, true)
        val pixels = IntArray(gridW * gridH)
        scaled.getPixels(pixels, 0, gridW, 0, 0, gridW, gridH)
        val mapped = pixels.map { nearestColor(it) }.toIntArray()
        grid = mapped
        counts = mapped.groupingBy { it }.eachCount().toSortedMap()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use {
                    source = BitmapFactory.decodeStream(it)
                }
                if (source != null) convert()
            } catch (_: Exception) {
                Toast.makeText(context, "图片读取失败，请换一张图片", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFFF7F5F1)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("拼豆工坊", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF282522))
        Text("把喜欢的照片，变成可以制作的拼豆图纸", color = Color(0xFF6D6861))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch("image/*") }, modifier = Modifier.weight(1f)) {
                Text("选择照片")
            }
            OutlinedButton(onClick = { if (source != null) convert() }) { Text("重新生成") }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text("图纸宽度：$gridW 颗", fontWeight = FontWeight.SemiBold)
                Slider(value = gridW.toFloat(), onValueChange = { gridW = it.roundToInt() }, valueRange = 8f..80f)
                Text("生成后会按原图比例自动计算高度", fontSize = 12.sp, color = Color.Gray)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard("豆子总数", "${grid?.size ?: 0}", Modifier.weight(1f))
            SummaryCard("颜色种类", "${counts.size}", Modifier.weight(1f))
            SummaryCard("图纸尺寸", if (grid == null) "—" else "${gridW}×${gridH}", Modifier.weight(1f))
        }
        if (grid != null) {
            Text("拼豆图纸预览", fontWeight = FontWeight.Bold)
            GridPreview(grid!!, gridW, gridH, Modifier.fillMaxWidth().weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { savePattern(context, grid!!, gridW, gridH) }, modifier = Modifier.weight(1f)) {
                    Text("保存高清图纸")
                }
                OutlinedButton(onClick = { selectedTab = 1 }) { Text("颜色清单") }
            }
            if (selectedTab == 1) {
                Text("材料清单", fontWeight = FontWeight.Bold)
                LazyColumn(Modifier.heightIn(max = 140.dp)) {
                    items(counts.entries.toList()) { entry ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(20.dp).background(Color(entry.key), RoundedCornerShape(4.dp)).border(1.dp, Color.LightGray, RoundedCornerShape(4.dp)))
                            Text("  ${colorName(entry.key)}", Modifier.weight(1f))
                            Text("${entry.value} 颗", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🧩", fontSize = 54.sp)
                    Text("先选择一张照片开始制作", color = Color.Gray)
                }
            }
        }
        Text("本地生成 · 暂不需要注册", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(10.dp)) {
            Text(label, fontSize = 11.sp, color = Color.Gray)
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun GridPreview(pixels: IntArray, w: Int, h: Int, modifier: Modifier) {
    Canvas(modifier.background(Color.White).padding(4.dp)) {
        val cellW = size.width / w
        val cellH = size.height / h
        val paint = android.graphics.Paint().apply { isAntiAlias = false; style = android.graphics.Paint.Style.FILL }
        for (y in 0 until h) for (x in 0 until w) {
            paint.color = pixels[y * w + x]
            drawContext.canvas.nativeCanvas.drawRect(
                x * cellW, y * cellH, (x + 1) * cellW, (y + 1) * cellH, paint
            )
        }
        val line = android.graphics.Paint().apply {
            color = android.graphics.Color.argb(55, 50, 50, 50)
            strokeWidth = 0.7f
        }
        for (x in 0..w) drawContext.canvas.nativeCanvas.drawLine(x * cellW, 0f, x * cellW, size.height, line)
        for (y in 0..h) drawContext.canvas.nativeCanvas.drawLine(0f, y * cellH, size.width, y * cellH, line)
    }
}

private fun nearestColor(pixel: Int): Int {
    val r = android.graphics.Color.red(pixel)
    val g = android.graphics.Color.green(pixel)
    val b = android.graphics.Color.blue(pixel)
    return palette.minBy { c ->
        val dr = r - android.graphics.Color.red(c)
        val dg = g - android.graphics.Color.green(c)
        val db = b - android.graphics.Color.blue(c)
        dr * dr + dg * dg + db * db
    }
}

private fun colorName(c: Int): String = when (c) {
    0xFFFFFFFF.toInt() -> "白色"; 0xFF000000.toInt() -> "黑色"; 0xFFFF0000.toInt() -> "红色"
    0xFFFF8C00.toInt() -> "橙色"; 0xFFFFFF00.toInt() -> "黄色"; 0xFF00AA44.toInt() -> "绿色"
    0xFF00AEEF.toInt() -> "浅蓝色"; 0xFF2455CC.toInt() -> "蓝色"; 0xFF8A2BE2.toInt() -> "紫色"
    0xFFFF69B4.toInt() -> "粉色"; 0xFF8B4513.toInt() -> "棕色"; 0xFF808080.toInt() -> "灰色"
    0xFFFFC0A0.toInt() -> "肤色"; 0xFFB0D8FF.toInt() -> "淡蓝色"; else -> "薄荷绿"
}

private fun savePattern(context: android.content.Context, pixels: IntArray, w: Int, h: Int) {
    try {
        val scale = 24
        val bmp = Bitmap.createBitmap(w * scale, h * scale, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val paint = android.graphics.Paint().apply { style = android.graphics.Paint.Style.FILL }
        for (y in 0 until h) for (x in 0 until w) {
            paint.color = pixels[y * w + x]
            canvas.drawRect((x * scale).toFloat(), (y * scale).toFloat(), ((x + 1) * scale).toFloat(), ((y + 1) * scale).toFloat(), paint)
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "拼豆图纸_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/拼豆工坊")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) context.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Toast.makeText(context, if (uri != null) "已保存到相册/拼豆工坊" else "保存失败", Toast.LENGTH_LONG).show()
    } catch (_: Exception) {
        Toast.makeText(context, "保存失败，请重试", Toast.LENGTH_SHORT).show()
    }
}
