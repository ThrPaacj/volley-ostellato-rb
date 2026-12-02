package it.volley.ostellato.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import it.volley.ostellato.model.Campionati
import it.volley.ostellato.ui.theme.VoBorderSubtle

/**
 * Session 12: team logos near names (lightweight).
 *
 * FIPAV stores logo `src` values as relative paths
 * (`/mngArea/Societa/img/<id>/Loghi/...`, 40px thumbnails in the source
 * HTML); [resolveLogoUrl] joins them onto the per-campionato host from
 * [Campionati] (`ferrara.` for PD, `crer.` for Serie C/17FC). Absolute URLs
 * pass through; null/blank resolve to null (caller shows the initial
 * placeholder). Pure/JVM-testable — no Android dependencies.
 */
fun resolveLogoUrl(logoPath: String?, campionatoKey: String?): String? {
    val trimmed = logoPath?.trim()
    if (trimmed.isNullOrEmpty()) return null
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
    if (!trimmed.startsWith("/")) return null
    val base = Campionati.get(campionatoKey).baseUrl
    val origin = Regex("""^(https?://[^/]+)""").find(base)?.groupValues?.get(1)
        ?: return null
    return origin + trimmed
}

/**
 * Small circular logo with an initial-letter placeholder underneath.
 * Coil disk cache keeps offline showing cached logos; on missing/error URL
 * only the placeholder shows — never crashes, never blocks the list.
 */
@Composable
fun TeamLogo(
    logoUrl: String?,
    campionatoKey: String?,
    teamName: String,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    val resolved = resolveLogoUrl(logoUrl, campionatoKey)
    val initial = teamName.trim().firstOrNull()?.uppercase() ?: "•"
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .border(1.dp, VoBorderSubtle, CircleShape),
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        if (resolved != null) {
            AsyncImage(
                model = resolved,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}
