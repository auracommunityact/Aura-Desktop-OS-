package com.example.win10.ui.shell

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.win10.manager.ApplicationRegistry
import com.example.win10.model.PersonalizationState
import com.example.win10.model.WallpaperFitMode
import com.example.win10.model.Win10AppId
import com.example.win10.model.Win10Wallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun Win10WallpaperBackground(
    personalization: PersonalizationState,
    modifier: Modifier = Modifier
) {
    Win10WallpaperRenderer(
        wallpaper = personalization.wallpaper,
        customWallpaperUri = personalization.customWallpaperUri,
        fitMode = personalization.wallpaperFitMode,
        modifier = modifier
    )
}

@Composable
fun Win10WallpaperRenderer(
    wallpaper: Win10Wallpaper,
    customWallpaperUri: String?,
    fitMode: WallpaperFitMode,
    modifier: Modifier = Modifier
) {
    val contentScale = when (fitMode) {
        WallpaperFitMode.FILL -> ContentScale.Crop
        WallpaperFitMode.FIT -> ContentScale.Fit
        WallpaperFitMode.STRETCH -> ContentScale.FillBounds
        WallpaperFitMode.CENTER -> ContentScale.None
        WallpaperFitMode.TILE -> ContentScale.Crop
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B1320)),
        contentAlignment = Alignment.Center
    ) {
        when (wallpaper) {
            Win10Wallpaper.WIN10_BLUE -> {
                if (fitMode == WallpaperFitMode.TILE) {
                    TiledDrawableWallpaper(R.drawable.img_win10_blue_wallpaper_1796707971713)
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_win10_blue_wallpaper_1796707971713),
                        contentDescription = "Aura Desktop OS default blue wallpaper",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = contentScale,
                        alignment = Alignment.Center
                    )
                }
            }
            Win10Wallpaper.ALPINE_TWILIGHT -> {
                if (fitMode == WallpaperFitMode.TILE) {
                    TiledDrawableWallpaper(R.drawable.img_win10_sunset_wallpaper_1796707973583)
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_win10_sunset_wallpaper_1796707973583),
                        contentDescription = "Alpine twilight desktop wallpaper",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = contentScale,
                        alignment = Alignment.Center
                    )
                }
            }
            Win10Wallpaper.DARK_SLATE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF0B1320),
                                    Color(0xFF162438),
                                    Color(0xFF0E1726)
                                )
                            )
                        )
                )
            }
            Win10Wallpaper.DEEP_TEAL -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF006D77),
                                    Color(0xFF003B4A),
                                    Color(0xFF061A24)
                                )
                            )
                        )
                )
            }
            Win10Wallpaper.CUSTOM_URI -> {
                if (!customWallpaperUri.isNullOrBlank()) {
                    if (fitMode == WallpaperFitMode.TILE) {
                        TiledUriWallpaper(uriString = customWallpaperUri)
                    } else {
                        AsyncImage(
                            model = customWallpaperUri,
                            contentDescription = "Custom desktop wallpaper",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = contentScale,
                            alignment = Alignment.Center
                        )
                    }
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_win10_blue_wallpaper_1796707971713),
                        contentDescription = "Default blue wallpaper",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = contentScale
                    )
                }
            }
        }
    }
}

@Composable
private fun TiledDrawableWallpaper(drawableRes: Int) {
    val context = LocalContext.current
    var tileBitmap by remember(drawableRes) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(drawableRes) {
        tileBitmap = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeResource(context.resources, drawableRes, opts)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val bmp = tileBitmap
    if (bmp != null) {
        val brush = remember(bmp) {
            ShaderBrush(ImageShader(bmp, TileMode.Repeated, TileMode.Repeated))
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = brush)
        }
    }
}

@Composable
private fun TiledUriWallpaper(uriString: String) {
    val context = LocalContext.current
    var tileBitmap by remember(uriString) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(uriString) {
        tileBitmap = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriString)
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                val raw = if (uri.scheme == "file") {
                    uri.path?.let { BitmapFactory.decodeFile(File(it).absolutePath, opts) }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                }
                raw?.asImageBitmap()
            }.getOrNull()
        }
    }
    val bmp = tileBitmap
    if (bmp != null) {
        val brush = remember(bmp) {
            ShaderBrush(ImageShader(bmp, TileMode.Repeated, TileMode.Repeated))
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = brush)
        }
    } else {
        AsyncImage(
            model = uriString,
            contentDescription = "Custom wallpaper",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
fun Win10AppBadgeIcon(
    appId: Win10AppId,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    if (appId == Win10AppId.VEYRA_BROWSER) {
        Image(
            painter = painterResource(id = R.drawable.img_veyra_browser_logo_1796707976626),
            contentDescription = "Veyra Browser logo",
            modifier = modifier
                .size(size)
                .clip(CircleShape),
            contentScale = ContentScale.Crop
        )
    } else {
        val reg = ApplicationRegistry.get(appId)
        Box(
            modifier = modifier
                .size(size)
                .background(reg.tileColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = reg.icon,
                contentDescription = reg.displayName,
                tint = Color.White,
                modifier = Modifier.size(size * 0.66f)
            )
        }
    }
}

@Composable
fun Win10StartLogoIcon(
    tint: Color,
    size: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val gap = this.size.width * 0.10f
        val halfW = (this.size.width - gap) / 2f
        val halfH = (this.size.height - gap) / 2f
        drawRect(color = tint, topLeft = Offset(0f, 0f), size = Size(halfW, halfH))
        drawRect(color = tint, topLeft = Offset(halfW + gap, 0f), size = Size(halfW, halfH))
        drawRect(color = tint, topLeft = Offset(0f, halfH + gap), size = Size(halfW, halfH))
        drawRect(color = tint, topLeft = Offset(halfW + gap, halfH + gap), size = Size(halfW, halfH))
    }
}

private val avatarPalette: List<Pair<Color, ImageVector>> = listOf(
    Color(0xFF0078D7) to Icons.Filled.Person,
    Color(0xFF107C10) to Icons.Filled.Face,
    Color(0xFF744DA9) to Icons.Filled.Laptop,
    Color(0xFF0099BC) to Icons.Filled.Terminal,
    Color(0xFFD83B01) to Icons.Filled.RocketLaunch,
    Color(0xFF515C6B) to Icons.Filled.AccountCircle
)

@Composable
fun UserAccountAvatar(
    avatarIndex: Int,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    val (bg, icon) = avatarPalette[avatarIndex.coerceIn(0, avatarPalette.lastIndex)]
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = "User profile avatar",
            tint = Color.White,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}
