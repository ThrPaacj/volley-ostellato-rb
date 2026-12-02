package it.volley.ostellato.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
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
import it.volley.ostellato.ui.theme.VoGold

/**
 * Club crest in the header banner and about dialog: the official
 * ASD Volley Ostellato 2008 crest (`res/drawable-nodpi/logo_ostellato.webp`,
 * high-res transparent asset from volleyostellato.com), framed cleanly with
 * an optional Gialloblù gold ring. Offline-safe (bundled resource).
 */
@Composable
fun OstellatoLogo(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    showGoldRing: Boolean = true,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White)
            .then(
                if (showGoldRing) Modifier.border(1.5.dp, VoGold, CircleShape)
                else Modifier,
            )
            .padding(2.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.logo_ostellato),
            contentDescription = "Logo ASD Volley Ostellato 2008",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(size - 4.dp)
                .clip(CircleShape),
        )
    }
}
