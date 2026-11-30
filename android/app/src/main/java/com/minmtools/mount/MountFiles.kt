package com.minmtools.mount

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest

internal class MountFiles(private val context: Context) {
    private val ledger = AtomicFile(File(context.filesDir, "mount-state.json"))
    private val prefs = context.getSharedPreferences("backup-location", Context.MODE_PRIVATE)
    private val resolver = context.contentResolver

    @Synchronized fun read(): String = try {
        ledger.readFully().toString(Charsets.UTF_8)
    } catch (missing: FileNotFoundException) {
        if (ledger.baseFile.exists()) throw missing
        ""
    }

    @Synchronized fun save(raw: String) {
        val data = JSONObject(raw)
        val accounts = data.getJSONArray("accounts")
        require((0 until accounts.length()).any { !accounts.getJSONObject(it).optBoolean("archived") })
        val bytes = raw.toByteArray()
        require(bytes.size <= LIMIT)
        require(data.getJSONObject("preferences").getString("theme") in setOf("light", "dark"))
        if (read() == raw) return
        val stream = ledger.startWrite()
        try {
            stream.write(bytes)
            ledger.finishWrite(stream)
        } catch (e: Exception) {
            ledger.failWrite(stream)
            throw e
        }
        check(read() == raw) { "Atomic write did not complete" }
    }

    fun backup(pretty: Boolean = false, sections: Set<String> = BACKUP_SECTIONS): ByteArray {
        val data = JSONObject(read())
        val preferences = data.getJSONObject("preferences")
        data.remove("preferences")
        if ("transactions" !in sections) data.put("transactions", JSONArray())
        if ("categories" !in sections) data.put("categories", JSONArray())

        val transactions = data.getJSONArray("transactions")
        if ("accounts" !in sections) {
            // Version 1 requires each movement to reference an account in the same backup.
            val accounts = JSONArray()
            if (transactions.length() != 0) {
                accounts.put(JSONObject().put("id", CASH_ACCOUNT).put("n", "Cash")
                    .put("openingBalance", 0).put("builtin", true))
            }
            data.put("accounts", accounts)
        }
        if ("accounts" !in sections || "categories" !in sections) {
            for (index in 0 until transactions.length()) {
                val movement = transactions.getJSONObject(index)
                if ("accounts" !in sections) movement.put("acc", CASH_ACCOUNT)
                if ("categories" !in sections) movement.put("cat", "")
            }
        }
        val exportedPreferences = if ("preferences" in sections) preferences else {
            data.remove("monochrome")
            data.remove("setupDone")
            JSONObject().put("language", "en").put("theme", "light").put("followDevice", true)
        }
        val envelope = JSONObject().put("format","mount-backup").put("version",1)
            .put("data",data).put("preferences",exportedPreferences)
        if (pretty) {
            val formatted = (envelope.toString(2) + "\n").toByteArray()
            if (formatted.size <= LIMIT) return formatted
        }
        return envelope.toString().toByteArray().also { require(it.size <= LIMIT) }
    }

    private val pendingExport = AtomicFile(File(context.filesDir, "pending-export.json"))

    fun prepareExport(sections: Set<String>) {
        val bytes = backup(pretty = true, sections = sections)
        val stream = pendingExport.startWrite()
        try {
            stream.write(bytes)
            pendingExport.finishWrite(stream)
        } catch (error: Exception) {
            pendingExport.failWrite(stream)
            throw error
        }
        check(pendingExport.readFully().contentEquals(bytes))
    }

    fun finishExport(uri: Uri) {
        val bytes = pendingExport.readFully()
        require(bytes.isNotEmpty())
        write(uri, bytes)
        // Some document providers publish the new contents shortly after close.
        repeat(5) { attempt ->
            // Read the actual contents. Provider size metadata can lag after close.
            val stored = try {
                readDocument(uri)
            } catch (error: java.io.IOException) {
                if (attempt == 4) throw error
                null
            }
            if (stored != null && stored.contentEquals(bytes)) return
            if (attempt == 2 && stored != null && stored.isEmpty()) {
                checkNotNull(resolver.openOutputStream(uri, "w")).use { it.write(bytes) }
            }
            if (attempt < 4) Thread.sleep(200L shl attempt)
        }
        error("Export verification failed")
    }

    fun clearExport() = pendingExport.delete()

    fun choose(tree: Uri) {
        val changes = prefs.edit().putString("tree", tree.toString()).remove("digest")
        if (prefs.getString("tree", null) != tree.toString()) changes.remove("previous")
        check(changes.commit())
    }

    private fun digest(bytes: ByteArray) = android.util.Base64.encodeToString(
        MessageDigest.getInstance("SHA-256").digest(bytes), android.util.Base64.NO_WRAP)

    fun status(): String = when {
        !prefs.contains("tree") -> "Off"
        prefs.getString("digest", null) == digest(backup()) -> "Backup saved"
        else -> "Backup pending"
    }

    fun mirror() {
        val tree = prefs.getString("tree", null)?.let(Uri::parse) ?: return
        val bytes = backup()
        val hash = digest(bytes)
        if (prefs.getString("digest", null) == hash) return
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val previous = prefs.getString("previous", null)
        val next = checkNotNull(DocumentsContract.createDocument(resolver,parent,"application/json","mount-backup.json"))
        try {
            write(next, bytes)
            check(readDocument(next).contentEquals(bytes))
            check(prefs.edit().putString("previous", next.toString()).putString("digest", hash).commit())
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, next) }
            throw e
        }
        if (previous != null && previous != next.toString()) runCatching {
            DocumentsContract.deleteDocument(resolver, Uri.parse(previous))
        }
    }

    fun write(uri: Uri, bytes: ByteArray) {
        val output = try {
            resolver.openOutputStream(uri, "wt")
        } catch (_: FileNotFoundException) {
            resolver.openOutputStream(uri, "w")
        } catch (_: IllegalArgumentException) {
            resolver.openOutputStream(uri, "w")
        }
        checkNotNull(output).use {
            it.write(bytes)
            it.flush()
        }
    }

    fun readDocument(uri: Uri): ByteArray = checkNotNull(resolver.openInputStream(uri)).use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            require(out.size() + n <= LIMIT)
            out.write(buffer, 0, n)
        }
        out.toByteArray()
    }

    companion object {
        const val LIMIT = 20_000_000
        val BACKUP_SECTIONS = setOf("transactions", "accounts", "categories", "preferences")
        private const val CASH_ACCOUNT = "mount-cash"
    }
}
