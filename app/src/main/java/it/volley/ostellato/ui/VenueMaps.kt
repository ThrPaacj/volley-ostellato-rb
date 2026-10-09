package it.volley.ostellato.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.net.URLEncoder

/**
 * Session 10: palestra navigation helpers.
 *
 * The venue address comes from Room (`matches.venue`, Session 9 full
 * tooltip address such as `PALAZZETTO DELLO SPORT, OSTELLATO FE,
 * VIA MARCAVALLO 35-B`). These helpers stay pure/JVM-testable:
 *
 * - [venueQuery]: trims the stored venue, null when blank (caller hides
 *   the venue line + `Naviga` button);
 * - [mapsUri]: primary `geo:0,0?q=` URI for the Maps intent;
 * - [mapsWebUri]: Google-Maps-https fallback when no app handles `geo:`.
 *
 * No location permission is needed (`geo:0,0?q=` only carries the query).
 */

fun venueQuery(venue: String?): String? {
    val trimmed = venue?.trim()
    return if (trimmed.isNullOrEmpty()) null else trimmed
}

private fun encodeMapsQuery(query: String): String =
    URLEncoder.encode(query, Charsets.UTF_8.name()).replace("+", "%20")

/** Primary Maps URI (`geo:0,0?q=<encoded query>`). */
fun mapsUri(query: String): String = "geo:0,0?q=${encodeMapsQuery(query)}"

/** Alias of [mapsUri] kept for readability at the call site. */
fun mapsGeoUri(query: String): String = mapsUri(query)

/** Google-Maps-https fallback when no app handles the `geo:` scheme. */
fun mapsWebUri(query: String): String =
    "https://www.google.com/maps/search/?api=1&query=${encodeMapsQuery(query)}"

/**
 * Opens [venue] in the Maps app via `ACTION_VIEW`. Tries the `geo:` URI
 * first, then the https fallback; toasts when nothing can handle either.
 * No-op when the venue is null/blank (the button is hidden anyway).
 */
fun openVenueInMaps(context: Context, venue: String?) {
    val query = venueQuery(venue) ?: return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mapsUri(query))))
        return
    } catch (_: ActivityNotFoundException) {
        // Fall through to the https fallback below.
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mapsWebUri(query))))
    } catch (_: Exception) {
        Toast.makeText(context, "Nessuna app di mappe disponibile", Toast.LENGTH_SHORT).show()
    }
}
