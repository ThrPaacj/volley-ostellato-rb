package it.volley.ostellato.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Official ASD Volley Ostellato website URL. */
const val CLUB_WEBSITE_URL = "https://volleyostellato.com"

/** Opens an external HTTPS URL in the user's browser; toasts if unavailable. */
fun openExternalUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, "Nessun browser disponibile", Toast.LENGTH_SHORT).show()
    }
}
