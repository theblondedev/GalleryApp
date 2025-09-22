package com.example.galleryapp


import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG_PHOTO = "PhotoActivity"

class PhotoActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FullScreenPhoto()
        }
    }

    @Composable
    fun FullScreenPhoto() {
        val ctx = this@PhotoActivity
        val photoId = intent.getStringExtra("photo_id")
        var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
        var loading by remember { mutableStateOf(true) }

        LaunchedEffect(photoId) {
            if (photoId != null) {
                bitmap = loadFullImage(ctx.contentResolver, photoId)
            }
            loading = false
        }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (bitmap != null) {
                    // Simple entrance animation using alpha transition
                    var visible by remember { mutableStateOf(false) }
                    LaunchedEffect(bitmap) { visible = true }

                    val alpha = animateFloatAsState(
                        targetValue = if (visible) 1f else 0f,
                        animationSpec = tween(durationMillis = 300)
                    )

                    Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = "Photo",
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(alpha.value),
                        contentScale = ContentScale.Fit
                    )
                } else if (loading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Unable to load image")
                    }
                }
                // Close affordance (tap anywhere to finish)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { finish() }
                )
            }
        }
    }

    companion object {
        suspend fun loadFullImage(contentResolver: android.content.ContentResolver, id: String): android.graphics.Bitmap? {
            return withContext(Dispatchers.IO) {
                try {
                    val uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    // For full-size, decodeStream without inSampleSize (or apply a reasonable limit if OOM risk)
                    contentResolver.openInputStream(uri)?.use { inputStream ->
                        BitmapFactory.decodeStream(inputStream)
                    }
                } catch (e: Exception) {
                    Log.i(TAG_PHOTO, "Error loading full image: ${e.localizedMessage}")
                    null
                }
            }
        }
    }
}
