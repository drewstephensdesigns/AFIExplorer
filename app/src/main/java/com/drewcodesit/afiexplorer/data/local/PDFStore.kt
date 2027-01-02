/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.data.local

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

    // Directory used to store downloaded PDFs in the app's internal storage.
    // Files stored here are private to the application and removed when the app is uninstalled.
    private val dir = File(context.filesDir, "pdfs").apply { mkdirs() }

    // Returns the local file associated with a publication ID.
    // Using the publication ID keeps each downloaded PDF uniquely identifiable.
    private fun fileFor(pubID: Int) = File(dir, "$pubID.pdf")

    // Checks whether a PDF exists locally and contains data.
    // The length check prevents empty or incomplete files from being treated as valid downloads.
    fun exists(pubID: Int): Boolean =
        fileFor(pubID).let { it.exists() && it.length() > 0 }

    // Generates a content URI for sharing the PDF with another application.
    // FileProvider provides secure access without exposing the device's internal file path.
    fun uriFor(pubID: Int): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        fileFor(pubID)
    )

    // Deletes the locally stored PDF associated with a specific publication ID.
    fun delete(pubID: Int) {
        fileFor(pubID).delete()
    }

    // Deletes all files stored in the PDF directory.
    // Useful when clearing the locally downloaded publication library.
    fun deleteAll() {
        dir.listFiles()?.forEach { it.delete() }
    }

    // Downloads a PDF from the provided URL and saves it to internal storage.
    // Returns true only when a valid PDF has been successfully saved.
    suspend fun download(pubID: Int, url: String): Boolean = withContext(Dispatchers.IO) {

        // Prevent unnecessary network requests when no download URL is available.
        if (url.isBlank()) return@withContext false

        // Download to a temporary file first so an incomplete download
        // does not get mistaken for a valid, locally stored PDF.
        // A unique filename also prevents temporary file collisions.
        val temp = File(dir, "$pubID.${System.nanoTime()}.tmp")

        // Keep a reference to the connection so it can be disconnected in finally.
        var connection: HttpURLConnection? = null

        try {
            // Establish the HTTP connection and configure network timeouts.
            // Redirects are followed automatically when the server provides them.
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }

            // Only accept a successful HTTP response.
            // Other response codes indicate that the requested PDF was not retrieved.
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext false
            }

            // Copy the response stream into the temporary file.
            // Both streams are automatically closed when the operation completes.
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            // Verify the downloaded file begins with the PDF signature.
            // This prevents HTML error pages or other unexpected responses
            // from being saved as PDF documents.
            if (!looksLikePdf(temp)) return@withContext false

            // Replace the existing publication file with the newly downloaded copy.
            // Rename the temporary file only after validation succeeds.
            val target = fileFor(pubID)
            target.delete()
            temp.renameTo(target)

        } catch (e: CancellationException) {
            // Preserve coroutine cancellation instead of treating it as a download failure.
            throw e

        } catch (e: Exception) {
            // Handle network, file I/O, and other download errors gracefully.
            false

        } finally {
            // Release the network connection regardless of whether the download succeeded.
            connection?.disconnect()

            // Remove the temporary file.
            // This is harmless if the file was already renamed successfully.
            temp.delete()
        }
    }

    // Checks whether a downloaded file has a valid PDF file signature.
    // PDF documents begin with the ASCII characters "%PDF".
    private fun looksLikePdf(file: File): Boolean = file.inputStream().use { stream ->
        val header = ByteArray(4)
        stream.read(header) == 4 &&
                String(header, Charsets.US_ASCII) == "%PDF"
    }
}

// Checks whether the device currently has a validated internet connection.
// This is more reliable than checking whether a network is simply connected,
// since an active network does not necessarily have working internet access.
fun isOnline(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java)

    // No active network or unavailable network capabilities means offline.
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false

    // INTERNET indicates the network is configured for internet access.
    // VALIDATED indicates Android has verified that internet access actually works.
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
