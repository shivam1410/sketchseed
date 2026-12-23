package com.shivam.sketchseed.calendar

import android.app.Activity
import android.os.Bundle

/**
 * Where the link in a calendar event lands. Shows nothing, and opens the app as its icon would.
 *
 * Linking to the main screen directly would start a second copy of it inside the calendar app.
 */
class OpenAppActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        packageManager.getLaunchIntentForPackage(packageName)?.let(::startActivity)
        finish()
    }
}
