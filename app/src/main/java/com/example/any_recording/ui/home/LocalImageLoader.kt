package com.example.any_recording.ui.home

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.any_recording.data.ImagePersistenceManager

/** Decodes local persisted image URIs with a bounded sampled size. */
fun decodeSampledLocalImage(
    context: Context,
    imageUri: String,
    maxDimension: Int = 1_600
): ImageBitmap? = runCatching {
    val storage = ImagePersistenceManager(context)
    val openStream = {
        storage.openInputStream(imageUri) ?: context.contentResolver.openInputStream(Uri.parse(imageUri))
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    openStream()?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

    val sample = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / maxDimension)
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    openStream()?.use { BitmapFactory.decodeStream(it, null, options)?.asImageBitmap() }
}.getOrNull()
