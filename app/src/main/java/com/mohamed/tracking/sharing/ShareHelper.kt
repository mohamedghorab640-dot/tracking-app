package com.mohamed.tracking.sharing

import android.content.Context
import android.content.Intent
import com.mohamed.tracking.location.LatLng

/** Builds the shareable location link and opens the Android share sheet. */
object ShareHelper {

    /** Google Maps link that opens in any browser / Maps app — no key needed. */
    fun mapsLink(location: LatLng): String {
        return "https://maps.google.com/?q=${location.latitude},${location.longitude}"
    }

    fun shareMyLocation(context: Context, location: LatLng, personName: String? = null) {
        val link = mapsLink(location)
        val who = if (personName.isNullOrBlank()) "" else " من $personName"
        val text = "موقعي الحالي$who:\n$link\n\n" +
            "خط العرض: ${location.latitude}\nخط الطول: ${location.longitude}"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, "موقعي الحالي — تتبع")
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة موقعي مع…"))
    }
}
