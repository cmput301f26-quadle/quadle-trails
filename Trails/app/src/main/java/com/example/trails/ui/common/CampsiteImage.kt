// A campsite's photo, or the brand kit's scene when there is none or it can't be loaded.
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the shared image.
package com.example.trails.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import com.example.trails.R
import com.example.trails.ui.theme.Forest

/**
 * Nothing is stored for a campsite without a photo; the scene is only drawn.
 *
 * @param url the photo, or null.
 * @param modifier size and shape.
 * @param contentDescription what a screen reader says; unused without a photo.
 * @param bannerFor the campsite's id on wide banners, which pick a scene labelled "No photo
 *  yet" by it; null on small tiles, where the label could not be read.
 */
@Composable
fun CampsiteImage(url: String?, modifier: Modifier = Modifier, contentDescription: String? = null, bannerFor: String? = null) {
    val photo = url?.takeIf(String::isNotBlank)
    val scene = painterResource(if (bannerFor == null) R.drawable.campsite_no_photo else noPhotoScene(bannerFor))
    AsyncImage(
        model = photo,
        contentDescription = contentDescription.takeIf { photo != null },
        contentScale = ContentScale.Crop,
        fallback = scene,
        error = scene,
        modifier = modifier.background(Forest)
    )
}

/** The scene for a campsite: always the same one for the same id. */
@DrawableRes
fun noPhotoScene(campsiteId: String): Int = when (campsiteId.hashCode().mod(3)) {
    0 -> R.drawable.campsite_no_photo_night
    1 -> R.drawable.campsite_no_photo_lake
    else -> R.drawable.campsite_no_photo_campfire
}
