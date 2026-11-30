package com.minmtools.mount

import android.app.Application
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import java.util.concurrent.Executors

/** The document picker and the WebView can both outlive an Activity instance. */
internal class BackupExport(application: Application, private val saved: SavedStateHandle) :
    AndroidViewModel(application) {
    val files = MountFiles(application)
    val phase = saved.getLiveData("exportPhase", "idle")
    val sections: Set<String>
        get() = saved.get<ArrayList<String>>("exportSections")?.toSet() ?: MountFiles.BACKUP_SECTIONS
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    init {
        when (phase.value) {
            "preparing" -> prepare()
            "writing" -> write()
        }
    }

    fun start() {
        if (phase.value == "idle") saved.remove<ArrayList<String>>("exportSections")
        if (phase.value in listOf("idle", "failed")) phase.value = "location"
    }

    fun updateSections(selected: Set<String>) {
        if (phase.value == "location" && MountFiles.BACKUP_SECTIONS.containsAll(selected)) {
            saved["exportSections"] = ArrayList(selected)
        }
    }

    fun chooseLocation() {
        if (phase.value != "location" || sections.isEmpty()) return
        phase.value = "preparing"
        prepare()
    }

    private fun prepare() {
        val selected = sections
        worker.execute {
            val prepared = runCatching { files.prepareExport(selected) }.isSuccess
            main.post { phase.value = if (prepared) "choose" else "failed" }
        }
    }

    fun choosing() { phase.value = "choosing" }

    fun destination(uri: Uri?) {
        if (uri == null) { dismiss(); return }
        saved["exportUri"] = uri.toString()
        phase.value = "writing"
        write()
    }

    private fun write() {
        val uri = Uri.parse(requireNotNull(saved.get<String>("exportUri")))
        worker.execute {
            val result = runCatching { files.finishExport(uri) }
            main.post {
                phase.value = if (result.isSuccess) "done" else "failed"
            }
        }
    }

    fun failed() { phase.value = "failed" }

    fun dismiss() {
        if (phase.value in listOf("preparing", "writing")) return
        worker.execute { files.clearExport() }
        saved.remove<String>("exportUri")
        phase.value = "idle"
    }

    override fun onCleared() { worker.shutdown() }
}
