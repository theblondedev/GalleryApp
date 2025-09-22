package com.example.galleryapp

import org.junit.Assert.*

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.WorkerThread
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

private const val TAG = "GalleryApp"

data class PhotoInfo(
    val id: String,
    val orientation: Int,
    val width: Int,
    val height: Int
)

class MainActivity: ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // permissions is a Map<String, Boolean>
        // We'll just re-trigger loading if granted
        setContent { GalleryApp() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GalleryApp()
        }
    }

    override fun onResume() {
        super.onResume()
        // Recompose to re-check permissions & reload when the activity resumes
        // We rely on Compose's lifecycle to re-run content
    }

    @Composable
    fun GalleryApp() {
        val ctx = LocalContext.current
        var hasPermission by remember {
            mutableStateOf(checkPermissions())
        }

        // Ask for permission if not granted
        LaunchedEffect(Unit) {
            if (!hasPermission) {
                val perms = mutableListOf<String>()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    perms += Manifest.permission.READ_MEDIA_IMAGES
                } else {
                    perms += Manifest.permission.READ_EXTERNAL_STORAGE
                }
                requestPermissionLauncher.launch(perms.toTypedArray())
            } else {
                // nothing - we will load photos below
            }
        }

        // Re-evaluate permission state every composition
        hasPermission = checkPermissions()

        Scaffold(topBar = {
            SmallTopAppBar(title = { Text("My Gallery") })
        }) { innerPadding ->
            if (!hasPermission) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Please grant permission to read images.")
                }
            } else {
                PhotoGrid(modifier = Modifier.padding(innerPadding))
            }
        }
    }

    private fun checkPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
        } else {
            checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    @Composable
    fun PhotoGrid(modifier: Modifier = Modifier) {
        val ctx = LocalContext.current
        var photos by remember { mutableStateOf<List<PhotoInfo>>(emptyList()) }

        // Query MediaStore on start/resume
        LaunchedEffect(Unit) {
            photos = loadAllPhotos(ctx.contentResolver)
        }

        // Map to hold thumbnails (nullable while loading)
        val thumbnailMap = remember { mutableStateMapOf<String, Bitmap?>() }

        LazyVerticalGrid(
            modifier = modifier.fillMaxSize(),
            columns = GridCells.Adaptive(minSize = 150.dp),
            contentPadding = PaddingValues(4.dp)
        ) {
            itemsIndexed(photos) { index, photo ->
                val id = photo.id
                // Launch thumbnail loader for each item if not loaded
                if (thumbnailMap[id] == null) {
                    // LaunchedEffect keyed by id to load image in IO dispatcher
                    LaunchedEffect(id) {
                        thumbnailMap[id] = loadThumbnailForId(ctx.contentResolver, id, 300, 300)
                    }
                }

                Card(
                    modifier = Modifier
                        .padding(6.dp)
                        .height(150.dp)
                        .fillMaxWidth()
                        .clickable {
                            // Open PhotoActivity passing ID
                            val intent = Intent(ctx, PhotoActivity::class.java)
                            intent.putExtra("photo_id", id)
                            ctx.startActivity(intent)
                        },
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val bmp = thumbnailMap[id]
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Thumbnail",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            // placeholder with simple fade-in while loading
                            var visible by remember { mutableStateOf(false) }
                            val alpha by animateFloatAsState(if (visible) 1f else 0f)
                            LaunchedEffect(Unit) {
                                visible = true
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .alpha(alpha),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Loading", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        /**
         * Query MediaStore for image metadata list ordered by DATE_ADDED desc.
         */
        @WorkerThread
        suspend fun loadAllPhotos(contentResolver: android.content.ContentResolver): List<PhotoInfo> {
            return withContext(Dispatchers.IO) {
                val photos = mutableListOf<PhotoInfo>()
                val projection = arrayOf(
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.ORIENTATION,
                    MediaStore.Images.Media.WIDTH,
                    MediaStore.Images.Media.HEIGHT,
                    MediaStore.Images.Media.DATE_ADDED
                )
                val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
                val queryUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

                contentResolver.query(
                    queryUri,
                    projection,
                    null,
                    null,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    val orientCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.ORIENTATION)
                    val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                    val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol).toString()
                        val orientation = try {
                            cursor.getInt(orientCol)
                        } catch (e: Exception) {
                            0
                        }
                        val width = try {
                            cursor.getInt(widthCol)
                        } catch (e: Exception) {
                            0
                        }
                        val height = try {
                            cursor.getInt(heightCol)
                        } catch (e: Exception) {
                            0
                        }
                        photos.add(PhotoInfo(id = id, orientation = orientation, width = width, height = height))
                    }
                }
                photos
            }
        }

        /**
         * Load an inSampleSize-scaled thumbnail bitmap using decodeStream and BitmapFactory.Options.
         * targetWidth/Height are desired thumbnail dimensions in px.
         */
        suspend fun loadThumbnailForId(
            contentResolver: android.content.ContentResolver,
            id: String,
            targetWidth: Int,
            targetHeight: Int
        ): Bitmap? {
            return withContext(Dispatchers.IO) {
                try {
                    val uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    val options = BitmapFactory.Options()
                    options.inJustDecodeBounds = true

                    // First decode bounds
                    contentResolver.openInputStream(uri)?.use { inputStream ->
                        BitmapFactory.decodeStream(inputStream, null, options)
                    }

                    // Calculate inSampleSize
                    options.inSampleSize = calculateInSampleSize(options, targetWidth, targetHeight)
                    options.inJustDecodeBounds = false

                    // Decode actual bitmap scaled down
                    contentResolver.openInputStream(uri)?.use { inputStream ->
                        BitmapFactory.decodeStream(inputStream, null, options)
                    }
                } catch (e: Exception) {
                    Log.i(TAG, "Error loading thumbnail: ${e.localizedMessage}")
                    null
                }
            }
        }

        /**
         * Simple inSampleSize calculation.
         */
        fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
            val (height: Int, width: Int) = options.outHeight to options.outWidth
            var inSampleSize = 1

            if (height > reqHeight || width > reqWidth) {
                val heightRatio = (height.toFloat() / reqHeight.toFloat()).let { if (it < 1) 1f else it }
                val widthRatio = (width.toFloat() / reqWidth.toFloat()).let { if (it < 1) 1f else it }
                val ratio = max(widthRatio, heightRatio)
                // Use highest power of 2 <= ratio (inSampleSize must be power-of-two for older decoders)
                var pow = 1
                while (pow * 2 <= ratio) {
                    pow *= 2
                }
                inSampleSize = pow
            }
            return inSampleSize
        }
    }
}
