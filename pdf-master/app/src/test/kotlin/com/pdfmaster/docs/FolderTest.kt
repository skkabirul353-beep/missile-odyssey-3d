package com.pdfmaster.docs

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pdfmaster.docs.ui.Tool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.io.File

/** A folder of another app, such as a cloud storage app offers it, reduced to what saving needs. */
class FolderProvider : ContentProvider() {
    override fun onCreate() = true
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != "android:createDocument") return null
        val parent = extras!!.getParcelable<Uri>("uri")!!
        // Like the real ones, this folder finds a free name by itself.
        var f = File(dir, extras.getString(DocumentsContract.Document.COLUMN_DISPLAY_NAME)!!)
        while (!f.createNewFile()) f = File(dir, "copy_${f.name}")
        return Bundle().apply { putParcelable("uri", DocumentsContract.buildDocumentUriUsingTree(parent, f.name)) }
    }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(File(dir, DocumentsContract.getDocumentId(uri)), ParcelFileDescriptor.parseMode(mode))
    override fun query(u: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?) = null
    override fun getType(uri: Uri) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0

    companion object { lateinit var dir: File }
}

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FolderTest : AppTestBase() {
    @Test fun savesAllResultsToAFolder() {
        FolderProvider.dir = File(app.cacheDir, "folder").apply { mkdirs() }
        Robolectric.buildContentProvider(FolderProvider::class.java).create("test.folder")
        val tree = DocumentsContract.buildTreeDocumentUri("test.folder", "root")
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT_TREE)).respondWith(picked(tree))
        // One file of that name is already there and must not be replaced.
        val doc = seed("mixed.pdf")
        launch()
        openTool(Tool.SPLIT, doc)
        export()
        val files = result()
        File(FolderProvider.dir, files[0].name).writeText("mine")
        ui.onNodeWithTag("save").performScrollTo().performClick()
        wait("${files.size} files saved to your device")
        assertEquals("mine", File(FolderProvider.dir, files[0].name).readText())
        val saved = FolderProvider.dir.listFiles()!!.filter { it.readBytes().size > 4 }
        assertEquals(files.size, saved.size)
        assertTrue(files.all { f -> saved.any { it.readBytes().contentEquals(f.readBytes()) } })
    }
}
