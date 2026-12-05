/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.utils.objects

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class PDFStore(private val context: Context) {

    private val dir = File(context.filesDir, "pdfs").apply { mkdirs() }

    private fun fileFor(pubID: Int) = File(dir, "$pubID.pdf")

    fun exists(pubID: Int): Boolean = fileFor(pubID).let { it.exists() && it.length() > 0 }

    fun uriFor(pubID: Int): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        fileFor(pubID)
    )

    fun delete(pubID: Int) {
        fileFor(pubID).delete()
    }

    fun deleteAll() {
        dir.listFiles()?.forEach { it.delete() }
    }

    /** Downloads the PDF; returns true if a valid copy was saved. */
    suspend fun download(pubID: Int, url: String): Boolean = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext false

        val temp = File(dir, "$pubID.${System.nanoTime()}.tmp")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext false
            }

            connection.inputStream.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }

            // Guard against saving an HTML error page as a "PDF"
            if (!looksLikePdf(temp)) return@withContext false

            val target = fileFor(pubID)
            target.delete()
            temp.renameTo(target)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        } finally {
            connection?.disconnect()
            temp.delete() // no-op after a successful rename
        }
    }

    private fun looksLikePdf(file: File): Boolean = file.inputStream().use { stream ->
        val header = ByteArray(4)
        stream.read(header) == 4 && String(header, Charsets.US_ASCII) == "%PDF"
    }
}

fun isOnline(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}