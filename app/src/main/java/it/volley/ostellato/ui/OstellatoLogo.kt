package it.volley.ostellato.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.volley.ostellato.R

/**
 * Club crest in the header banner: the real ASD Volley Ostellato 2008
 * logo (`res/drawable/logo_ostellato.jpg`), circled so it sits cleanly on
 * the blue banner next to the "Volley Ostellato" script. Offline-safe
 * (bundled resource, no network).
 */
@Composable
fun OstellatoLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White),
    ) {
        Image(
            painter = painterResource(R.drawable.logo_ostellato),
            contentDescription = "Logo ASD Volley Ostellato 2008",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape),
        )
    }
}
