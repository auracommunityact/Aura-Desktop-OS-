package com.example.win10.ui.shell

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.win10.manager.ApplicationRegistry
import com.example.win10.model.PersonalizationState
import com.example.win10.model.Win10AppId
import com.example.win10.model.Win10Wallpaper

@Composable
fun Win10WallpaperBackground(
    personalization: PersonalizationState,
    modifier: Modifier = Modifier
) {
    when (personalization.wallpaper) {
        Win10Wallpaper.WIN10_BLUE -> {
            Image(
                painter = painterResource(id = R.drawable.img_win10_blue_wallpaper_1796707971713),
                contentDescription = "Aura Desktop OS default blue wallpaper",
                modifier = modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Win10Wallpaper.ALPINE_TWILIGHT -> {
            Image(
                painter = painterResource(id = R.drawable.img_win10_sunset_wallpaper_1796707973583),
                contentDescription = "Alpine twilight desktop wallpaper",
                modifier = modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Win10Wallpaper.DARK_SLATE -> {
            Box(
                modifier = modifier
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
                modifier = modifier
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
            if (!personalization.customWallpaperUri.isNullOrBlank()) {
                AsyncImage(
                    model = personalization.customWallpaperUri,
                    contentDescription = "Custom desktop wallpaper",
                    modifier = modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_win10_blue_wallpaper_1796707971713),
                    contentDescription = "Default blue wallpaper",
                    modifier = modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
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
