package com.almamun252.nikhuthisab.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.almamun252.nikhuthisab.utils.NotificationAppearance
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.almamun252.nikhuthisab.MainActivity
import com.almamun252.nikhuthisab.R
import com.almamun252.nikhuthisab.utils.BackupCheck
import com.almamun252.nikhuthisab.utils.BackupGuard
import com.almamun252.nikhuthisab.utils.BackupRestoreManager
import com.almamun252.nikhuthisab.utils.GoogleDriveHelper
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.Scope
import com.google.api.client.googleapis.json.GoogleJsonResponseException
import com.google.api.services.drive.DriveScopes
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class AutoBackupWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {
    companion object {
        private const val TAG = "AutoBackupWorker"
        private const val CHANNEL_ID = "backup_channel"
        private const val MAX_ATTEMPTS = 5
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!ReminderScheduler.isAutoBackupEnabled(context)) return@withContext Result.success()
        val user = FirebaseAuth.getInstance().currentUser ?: return@withContext Result.success()
        val expectedUid = inputData.getString("backup_uid") ?: user.uid
        if (expectedUid != user.uid) return@withContext Result.success()

        // Queue the next night even if this attempt later needs retries or renewed consent.
        ReminderScheduler.scheduleDailyAutoBackup(context)
        context.getSharedPreferences("nightly_backup_status", Context.MODE_PRIVATE).edit()
            .putLong("last_attempt_at", System.currentTimeMillis()).apply()
        Log.i(TAG, "Nightly backup started; attempt=${runAttemptCount + 1}")

        try {
            val account = GoogleSignIn.getLastSignedInAccount(context)
                ?: return@withContext failure("google_login_required")
            if (!GoogleSignIn.hasPermissions(account, Scope(DriveScopes.DRIVE_APPDATA))) {
                return@withContext failure("drive_consent_required")
            }
            if (account.id != user.providerData.firstOrNull { it.providerId == "google.com" }?.uid) {
                return@withContext failure("google_account_mismatch")
            }
            val helper = GoogleDriveHelper(context)
            val drive = helper.getDriveService(account)
            val backupManager = BackupRestoreManager(context)
            val backup = backupManager.createBackup()
            // A new or cleared phone must not replace a good backup with little or no data.
            when (val check = BackupGuard.check(backup, helper.downloadBackupOrThrow(drive))) {
                is BackupCheck.LocalEmpty -> {
                    if (check.remoteRecords == 0) {
                        return@withContext Result.success(workDataOf("status" to "nothing_to_back_up"))
                    }
                    showActionNeededNotification()
                    return@withContext failure("restore_needed_before_backup")
                }
                is BackupCheck.DifferentData -> {
                    showActionNeededNotification()
                    return@withContext failure("drive_has_different_data")
                }
                BackupCheck.SafeToUpload -> Unit
            }
            if (!ReminderScheduler.isAutoBackupEnabled(context) ||
                FirebaseAuth.getInstance().currentUser?.uid != expectedUid) {
                return@withContext Result.success()
            }
            helper.uploadBackupOrThrow(drive, backupManager.toJson(backup))
            val completedAt = System.currentTimeMillis()
            context.getSharedPreferences("nightly_backup_status", Context.MODE_PRIVATE).edit()
                .putLong("last_success_at", completedAt).remove("last_error").apply()
            Log.i(TAG, "Nightly backup completed")
            // Notification permission must never decide whether backup itself succeeds.
            showSuccessNotification()
            Result.success(workDataOf("completed_at" to completedAt))
        } catch (e: CancellationException) {
            throw e
        } catch (e: GoogleJsonResponseException) {
            val reasons = e.details?.errors?.mapNotNull { it.reason }.orEmpty()
            val transient = e.statusCode == 429 || e.statusCode in 500..599 ||
                (e.statusCode == 403 && reasons.any {
                    it == "rateLimitExceeded" || it == "userRateLimitExceeded" || it == "backendError"
                })
            if (transient) retryOrFail("drive_http_${e.statusCode}")
            else failure("drive_http_${e.statusCode}")
        } catch (e: IOException) {
            retryOrFail("network_or_auth_unavailable")
        } catch (e: Exception) {
            // Record an error category without account details, tokens, or backup contents.
            failure("backup_${e.javaClass.simpleName}")
        }
    }

    private fun retryOrFail(reason: String): Result {
        recordFailure(reason)
        return if (runAttemptCount + 1 < MAX_ATTEMPTS) Result.retry()
        else Result.failure(workDataOf("error" to reason))
    }

    private fun failure(reason: String): Result {
        recordFailure(reason)
        return Result.failure(workDataOf("error" to reason))
    }

    private fun recordFailure(reason: String) {
        Log.w(TAG, "Nightly backup unavailable: $reason")
        context.getSharedPreferences("nightly_backup_status", Context.MODE_PRIVATE)
            .edit().putString("last_error", reason).apply()
    }

    private fun showSuccessNotification() = showNotification(
        context.getString(R.string.backup_success_title),
        context.getString(R.string.backup_success_desc)
    )

    private fun showActionNeededNotification() = showNotification(
        context.getString(R.string.backup_paused_title),
        context.getString(R.string.backup_paused_desc)
    )

    private fun showNotification(title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED) return
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(NotificationChannel(
                CHANNEL_ID, context.getString(R.string.backup_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ))
            manager.notify(101, NotificationAppearance.apply(context, NotificationCompat.Builder(context, CHANNEL_ID))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(PendingIntent.getActivity(
                    context, 101, Intent(context, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                ))
                .setAutoCancel(true)
                .build())
        } catch (e: RuntimeException) {
            Log.w(TAG, "Backup notification unavailable")
        }
    }
}
