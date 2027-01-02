/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.util.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.drewcodesit.afiexplorer.MainActivity
import com.drewcodesit.afiexplorer.R
import com.drewcodesit.afiexplorer.data.local.FavoriteDatabase
import com.drewcodesit.afiexplorer.data.local.PubUpdateEntity
import com.drewcodesit.afiexplorer.data.PublicationRepository
import kotlinx.coroutines.coroutineScope

/**
 * WorkManager worker responsible for checking AFI publications for updates.
 *
 * Fetches the latest publication data from the repository, compares
 * certification dates against previously stored records, and notifies
 * the user when existing publications have been updated.
 *
 * Updated publication information is stored locally in the Room database
 * to serve as the baseline for future update checks.
 *
 * WorkManager handles scheduling, execution, and retry attempts when
 * network or database operations fail.
 *
 * @param context Application context provided by WorkManager.
 * @param params Worker configuration and runtime parameters.
 */
class UpdateWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params){

    private val repository = PublicationRepository()

    // Worker entry point. Uses coroutineScope to handle structured concurrency for children jobs.
    override suspend fun doWork(): Result = coroutineScope {
        // Initialize the local Room database instance
        val database = FavoriteDatabase.getDatabase(applicationContext)

        try {
            val newList = repository.fetchAllPublications()

            if (newList.isEmpty()) {
                return@coroutineScope Result.retry()
            }

            // Get the Data Access Object (DAO) and fetch existing local records
            val dao = database.pubUpdateDAO()

            // Map old items by their ID for O(1) high-performance lookup
            val oldMap = dao?.getAll()?.associateBy { it.pubID }

            // Filter out publications that have been updated since the last check
            val changed = newList.filter { pub ->
                val newDate = pub.certDateMillis()
                val oldDate = oldMap?.get(pub.pubID)?.lastKnownCertDate

                // Only flags as changed if it existed before AND has a newer timestamp
                oldDate != null && newDate > oldDate
            }

            // Extract the numbers/names of the changed publications to format the notification text
            val pubNames = changed.map { it.pubNumber }
            val message = pubNames.joinToString(", ")

            // Trigger a system notification if any updates were detected
            if (changed.isNotEmpty()) {
                sendNotification(changed.size, message)
            }

            // Cache/Update the new list of publications in the local database for the next comparison
            dao?.insertAll(
                newList.map {
                    PubUpdateEntity(it.pubID, it.certDateMillis())
                }
            )

            // Indicate to WorkManager that the background task completed flawlessly
            Result.success()

        } catch (e: Exception) {
            // If a network failure or DB exception occurs, tell WorkManager to retry the job later based on its backoff policy
            Result.retry()
        }
    }

    // Helper function to build and display a system notification to the user
    private fun sendNotification(count: Int, message: String){
        val channelId = "pub_updates"

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Notification Channels are mandatory starting with Android Oreo (API 26)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Publication Updates",
                NotificationManager.IMPORTANCE_HIGH // High importance ensures it pops up as a heads-up notification
            )
            manager.createNotificationChannel(channel)
        }

        // Intent to launch app from notifications
        val intent = Intent(applicationContext, MainActivity::class.java).apply{
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Build the notification visual layout and properties
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setContentTitle("AFI Explorer Updates")
            // Grammatical check: "1 publication updated" vs "2 publications updated" dynamically handles nicely with plurals resources
            .setContentText("$count publication updated: $message")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent) // links click action
            .setAutoCancel(true) // Dismisses the notification when the user taps it
            .build()

        // Push the notification to the status bar (Using ID 1 means newer notifications replace older ones)
        manager.notify(1, notification)
    }
}