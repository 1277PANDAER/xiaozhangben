package com.catjiang.xiaozhangben.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 统一的用户头像：相册头像优先，否则用表情。首页左上角与我的抽屉共用。 */
@Composable
fun UserAvatar(
    emoji: String,
    path: String,
    size: Dp = 40.dp,
    shape: Shape = CircleShape,
    modifier: Modifier = Modifier
) {
    val file = remember(path) { path.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() } }
    val bitmap = remember(file?.path, file?.lastModified()) {
        file?.let { decodeUserAvatar(it, 256) }
    }
    Box(
        modifier = modifier.size(size).clip(shape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(emoji.ifBlank { "猫" }, fontSize = (size.value * 0.48f).coerceIn(12f, 28f).sp)
        }
    }
}

private fun decodeUserAvatar(f: java.io.File, max: Int): android.graphics.Bitmap? = try {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.path, opts)
    var sample = 1
    while (opts.outWidth / sample > max * 2) sample *= 2
    val real = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeFile(f.path, real)
} catch (e: Exception) {
    null
}
