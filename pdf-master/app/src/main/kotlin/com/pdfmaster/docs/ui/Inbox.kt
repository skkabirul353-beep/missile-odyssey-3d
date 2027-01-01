package com.pdfmaster.docs.ui

import android.net.Uri
import javax.inject.Inject
import javax.inject.Singleton

/** Pictures shared from other apps, waiting for the screen that will copy them. */
@Singleton
class Inbox @Inject constructor() {
    private var images: List<Uri> = emptyList()

    fun putImages(uris: List<Uri>) { images = uris }
    fun takeImages(): List<Uri> = images.also { images = emptyList() }
}
