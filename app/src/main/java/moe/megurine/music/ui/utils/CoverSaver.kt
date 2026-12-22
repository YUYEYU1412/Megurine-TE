package moe.megurine.music.ui.utils
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.music.store.CoverLoader
import moe.megurine.music.music.store.CoverSize

object CoverSaver {
    suspend fun save(context: Context, url: String?, name: String): Boolean = withContext(Dispatchers.IO) {
        val target = url?.takeIf { it.isNotBlank() } ?: return@withContext false
        val bitmap = runCatching { CoverLoader.load(target, CoverSize.LARGE.decode) }
            .getOrNull()?.asAndroidBitmap() ?: return@withContext false
        val safe = name.replace(Regex("""[/\\:*?"<>|]"""), "_").take(80).ifBlank { "cover" }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$safe.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Megurine")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext false
        val ok = runCatching {
            resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                ?: false
        }.getOrDefault(false)
        if (!ok) {
            resolver.delete(uri, null, null)
        } else {
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        }
        ok
    }
}

@Composable
fun Modifier.saveCoverOnLongPress(
    url: String?,
    name: String,
    onTap: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
): Modifier {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val currentTap by rememberUpdatedState(onTap)
    val currentLongPress by rememberUpdatedState(onLongPress)
    return this.pointerInput(url, name) {
        detectTapGestures(
            onLongPress = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val action = currentLongPress
                if (action != null) {
                    action()
                } else {
                    scope.launch {
                        val ok = CoverSaver.save(context, url, name)
                        Toast.makeText(
                            context,
                            if (ok) "已保存封面到 Pictures/Megurine" else "封面保存失败",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onTap = { currentTap?.invoke() },
        )
    }
}
