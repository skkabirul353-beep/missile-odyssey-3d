package com.pdfmaster.docs.ui

import androidx.compose.runtime.compositionLocalOf
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object ToolsRoute
@Serializable data object FilesRoute
@Serializable data object SettingsRoute
@Serializable data object PrivacyRoute
@Serializable data object LicencesRoute
@Serializable data object LanguagesRoute
@Serializable data object ThemeRoute
@Serializable data class ViewerRoute(val doc: String)
@Serializable data class JobRoute(val batch: String)
@Serializable data class ToolRoute(val tool: String, val doc: String? = null, val project: String? = null, val incoming: Boolean = false)

/** Everything screens can ask the shell to do. */
interface Navigator {
    fun back()
    fun home()
    fun tool(tool: Tool, docId: String? = null, projectId: String? = null, incoming: Boolean = false)
    fun viewer(docId: String)
    fun job(batchId: String)
    fun open(route: Any)
    fun share(docIds: List<String>)
    fun openExternally(docId: String)
    /** Lets the user choose where copies are stored on the device. */
    fun save(docIds: List<String>)
}

val LocalNavigator = compositionLocalOf<Navigator> { error("Navigator missing") }
