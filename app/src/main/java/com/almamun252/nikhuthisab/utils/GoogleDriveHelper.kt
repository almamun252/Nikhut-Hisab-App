package com.almamun252.nikhuthisab.utils

import android.content.Context
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.ByteArrayContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.google.api.services.drive.model.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Collections

class GoogleDriveHelper(private val context: Context) {

    // এই ফাংশনটি Google Sign-In অ্যাকাউন্ট ব্যবহার করে Drive Service তৈরি করবে
    fun getDriveService(account: GoogleSignInAccount): Drive {
        val credential = GoogleAccountCredential.usingOAuth2(
            context,
            Collections.singletonList(DriveScopes.DRIVE_APPDATA) // Hidden ফোল্ডার এক্সেস
        )

        // !! ব্যবহার করা হলো কারণ লগ-ইন সাকসেসফুল হলেই কেবল এখানে ডাটা আসবে
        credential.selectedAccount = account.account!!

        return Drive.Builder(
            NetHttpTransport(), // AndroidHttp এর বদলে আধুনিক NetHttpTransport ব্যবহার করা হলো
            GsonFactory.getDefaultInstance(),
            com.google.api.client.http.HttpRequestInitializer { request ->
                credential.initialize(request)
                request.connectTimeout = 60_000
                request.readTimeout = 60_000
            }
        )
            .setApplicationName("Nikhut Hisab")
            .build()
    }

    // Manual callers retain Boolean results; the worker needs typed failures for retry decisions.
    suspend fun uploadBackup(driveService: Drive, jsonData: String): Boolean {
        return try {
            uploadBackupOrThrow(driveService, jsonData)
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun uploadBackupOrThrow(driveService: Drive, jsonData: String) {
        withContext(Dispatchers.IO) {
            val content = ByteArrayContent.fromString("application/json", jsonData)
            val existingId = findBackupFileId(driveService)
            if (existingId != null) {
                driveService.files().update(existingId, null, content).execute()
            } else {
                val metadata = File().apply {
                    name = "nikhut_hisab_backup.json"
                    parents = listOf("appDataFolder")
                }
                driveService.files().create(metadata, content).execute()
            }
        }
    }

    // Upload and download must agree on the file, so both look it up here.
    private fun findBackupFileId(driveService: Drive): String? =
        driveService.files().list()
            .setQ("name='nikhut_hisab_backup.json' and trashed=false")
            .setSpaces("appDataFolder")
            .setOrderBy("modifiedTime desc")
            .setFields("files(id)")
            .execute()
            .files.firstOrNull()?.id

    /**
     * Returns the stored backup, or null when the account has none. Network and Drive errors are
     * thrown, so that a failed download is never mistaken for a missing backup.
     */
    suspend fun downloadBackupOrThrow(driveService: Drive): String? = withContext(Dispatchers.IO) {
        findBackupFileId(driveService)?.let { fileId ->
            val outputStream = ByteArrayOutputStream()
            driveService.files().get(fileId).executeMediaAndDownloadTo(outputStream)
            outputStream.toString("UTF-8")
        }
    }

    // 🔥 ড্রাইভ থেকে ব্যাকআপ ফাইলের সর্বশেষ মডিফাই করার সময় জানার ফাংশন
    suspend fun getLastBackupTime(driveService: Drive): Long? {
        return withContext(Dispatchers.IO) {
            try {
                val query = "name='nikhut_hisab_backup.json'"
                // খেয়াল করুন: শুধু ফাইলের লিস্ট নয়, আমরা 'modifiedTime' ফিল্ডটিও রিকোয়েস্ট করছি
                val fileList = driveService.files().list()
                    .setQ(query)
                    .setSpaces("appDataFolder")
                    .setFields("files(id, name, modifiedTime)")
                    .execute()

                if (fileList.files.isNotEmpty()) {
                    val file = fileList.files[0]
                    // গুগল ড্রাইভের modifiedTime হলো DateTime অবজেক্ট, সেটিকে Milliseconds এ কনভার্ট করছি
                    file.modifiedTime?.value
                } else {
                    null // ফাইল না থাকলে null রিটার্ন করবে
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }
}