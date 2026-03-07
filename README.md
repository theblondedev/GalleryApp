# Android Gallery App

This project was developed for ** University Mobile Application Development (Assignment 2)**.

The app is a **simple gallery application** built with **Kotlin** and **Jetpack Compose**, allowing users to view all photos stored on their device.

---

## Features

- Displays a **scrollable grid** of photo thumbnails using `LazyVerticalGrid`.
- Opens a **single photo view** when a thumbnail is clicked.
- **Pinch-to-zoom** support on both gallery and individual photo views.
- Loads photos efficiently using **coroutines** with the IO dispatcher.
- Generates **low-resolution thumbnails** for performance using `BitmapFactory` with `inSampleSize`.
- Supports **caching of thumbnails** for faster scrolling.
- Correctly handles **device rotation**, addition, or deletion of photos.
- Compatible with **large images** up to 24MP.

---

## Technical Details

- **Minimum SDK:** 26
- **Target SDK:** 36
- Uses **MediaStore content provider** to access device images.
- Requests `READ_MEDIA_IMAGES` or `READ_EXTERNAL_STORAGE` permission depending on API level.
- No external image libraries are used (Coil, Glide, Fresco, Picasso, Photo Picker not allowed).

---

## Usage

1. Clone the repository.
2. Open the project in **Android Studio**.
3. Run the app on a device or emulator with photos in `/sdcard/Pictures`.
4. Tap a thumbnail to open a single photo view. Use pinch gestures to zoom.

---

## Learning Outcomes

- Working with **Kotlin and Jetpack Compose**.
- Efficient image loading and memory management.
- Using **MediaStore** and **coroutines** for I/O operations.
- Implementing **responsive UI** and touch gestures.
- Handling **device rotation** and dynamic content updates.
