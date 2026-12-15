package com.erhanyaman.sari.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.erhanyaman.sari.R
import java.io.File

/**
 * Karakter gorselleri: uygulamaya gomulu HD gorseller + kullanicinin galeriden sectigi
 * ya da Gemini ile urettigi ozel HD gorsel (telefonda saklanir, gomulu olanin yerine gecer).
 */
object CharacterImages {
    var version by mutableIntStateOf(0)

    fun file(ctx: Context, id: String) = File(File(ctx.filesDir, "portraits").apply { mkdirs() }, "$id.img")
    fun hasCustom(ctx: Context, id: String) = file(ctx, id).exists()
    fun save(ctx: Context, id: String, bytes: ByteArray) { file(ctx, id).writeBytes(bytes); version++ }
    fun clear(ctx: Context, id: String) { file(ctx, id).delete(); version++ }

    fun heroRes(id: String): Int? = when (id) { "dede" -> R.drawable.hero_dede; "erhan" -> R.drawable.hero_erhan; else -> null }

    /** HD uretim istemleri (Gemini gorsel modeliyle). */
    fun prompt(id: String, name: String, title: String): String = when (id) {
        "erhan" -> "Photorealistic 3D render portrait of a handsome young Turkish man, light brown hair in a French crop haircut, hazel eyes, clean-shaven, warm friendly smile, black hoodie, dark background with red neon rim light, cinematic lighting, vertical 9:16, ultra detailed, high resolution"
        "lina" -> "Photorealistic 3D render portrait of a cute warm young woman, long light-brown hair, blue-green eyes, natural friendly smile, purple neon ambient light, dark cozy background, cinematic lighting, vertical 9:16, ultra detailed, high resolution"
        "dede" -> "Photorealistic portrait of a kind elderly Turkish grandfather with white hair, white beard and moustache, flat cap, warm wise smile, sitting in a leather armchair in a cozy library with a fireplace and oil lamp, golden warm light, vertical 9:16, ultra detailed"
        "cocuk" -> "Cute cheerful 3D animated boy around 7 years old, playful mischievous smile, bright orange accent lighting, dark background, Pixar-like style, vertical 9:16, high resolution"
        else -> "Photorealistic 3D render portrait of a friendly $title character named $name, professional appearance, neon accent light, dark background, cinematic lighting, vertical 9:16, ultra detailed"
    }
}

/** Ozel gorsel varsa onu, yoksa gomulu HD gorseli verir (yoksa null). */
@Composable
fun heroImage(id: String): ImageBitmap? {
    val ctx = LocalContext.current
    val v = CharacterImages.version
    return remember(id, v) {
        val f = CharacterImages.file(ctx, id)
        if (f.exists()) runCatching { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull()
        else CharacterImages.heroRes(id)?.let { runCatching { BitmapFactory.decodeResource(ctx.resources, it)?.asImageBitmap() }.getOrNull() }
    }
}
