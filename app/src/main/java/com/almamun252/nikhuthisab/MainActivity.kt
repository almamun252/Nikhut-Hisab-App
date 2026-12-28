package com.almamun252.nikhuthisab

import android.Manifest
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.almamun252.nikhuthisab.data.LanguagePreferences
import com.almamun252.nikhuthisab.data.ThemeMode
import com.almamun252.nikhuthisab.data.ThemePreferences
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import com.almamun252.nikhuthisab.ui.theme.NikhutHisabTheme
import com.almamun252.nikhuthisab.view.LanguageSelectionScreen
import com.almamun252.nikhuthisab.view.LoginScreen
import com.almamun252.nikhuthisab.view.MainScreen
import com.almamun252.nikhuthisab.worker.ReminderScheduler
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val backupAuthListener = FirebaseAuth.AuthStateListener { auth ->
        if (auth.currentUser != null) {
            ReminderScheduler.scheduleDailyAutoBackup(applicationContext)
        } else {
            ReminderScheduler.cancelAutoBackup(applicationContext)
        }
    }

    override fun onDestroy() {
        FirebaseAuth.getInstance().removeAuthStateListener(backupAuthListener)
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // অ্যাপ ক্র্যাশ রোধ করতে ফায়ারবেস সবার আগে ইনিশিয়ালাইজ করা হলো
        FirebaseApp.initializeApp(this)
        FirebaseAuth.getInstance().addAuthStateListener(backupAuthListener)

        enableEdgeToEdge()

        // প্রতিদিন রাত ৮টার রিমাইন্ডার চালু করা
        ReminderScheduler.scheduleDailyReminder(this)

        // আগের ভার্সনের দেনা-পাওনার রিমাইন্ডারগুলো একবার নতুন করে বসানো
        lifecycleScope.launch { ReminderScheduler.rebuildLegacyDebtReminders(applicationContext) }

        // ভাষা নির্বাচনের প্রেফারেন্স ইনিশিয়ালাইজ করা
        val languagePreferences = LanguagePreferences(this)

        setContent {
            val themeMode by ThemePreferences.get(this).mode.collectAsState()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            // স্ট্যাটাস বার ও নেভিগেশন বারের আইকন যেন ফোনের নয়, অ্যাপের থিমের সাথে মেলে
            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        Color.argb(0xE6, 0xFF, 0xFF, 0xFF), Color.argb(0x80, 0x1B, 0x1B, 0x1B)
                    ) { darkTheme }
                )
            }

            NikhutHisabTheme(darkTheme = darkTheme) {

                // DataStore থেকে চেক করা হচ্ছে ইউজার আগে ভাষা নির্বাচন করেছে কি না
                val isLangSelected by languagePreferences.isLanguageSelected.collectAsState(initial = null)

                // --- Android 13+ এর জন্য গ্লোবাল Notification Permission ---
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { isGranted ->
                    // পারমিশন দেওয়া হলে বা না হলে যা করার তা এখানে করা যায়
                }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // DataStore লোড হওয়ার জন্য একটু অপেক্ষা করা হচ্ছে
                    if (isLangSelected == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        return@Surface
                    }

                    // ১. চেক করা হচ্ছে ইউজার আগে থেকে লগইন করা আছে কি না
                    val currentUser = FirebaseAuth.getInstance().currentUser

                    // ২. চেক করা হচ্ছে ইউজার লগ-ইন স্কিপ বা Never Show Again করেছে কি না
                    val sharedPref = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                    val neverShowLogin = sharedPref.getBoolean("never_show_login", false)

                    // স্টার্ট ডেস্টিনেশন লজিক:
                    // ১. ভাষা সিলেক্ট না করলে Language Screen
                    // ২. লগইন করা থাকলে অথবা "Never Show Again" এ চাপ দিলে Main Screen
                    // ৩. নাহলে Login Screen (শুধু "লগ-ইন ছাড়া চালিয়ে যান" চাপলে পরেরবার আবার লগ-ইন স্ক্রিন আসবে)
                    val startDestination = when {
                        isLangSelected == false -> "language_selection"
                        currentUser != null || neverShowLogin -> "main" // 🔥 এখানে নতুন লজিক আপডেট করা হয়েছে
                        else -> "login"
                    }

                    // একটি টপ-লেভেল নেভিগেশন কন্ট্রোলার তৈরি করা হলো
                    val topLevelNavController = rememberNavController()

                    NavHost(navController = topLevelNavController, startDestination = startDestination) {

                        // ভাষা নির্বাচনের স্ক্রিন
                        composable("language_selection") {
                            LanguageSelectionScreen(navController = topLevelNavController)
                        }

                        // লগইন স্ক্রিন
                        composable("login") {
                            LoginScreen(navController = topLevelNavController)
                        }

                        // মেইন স্ক্রিন
                        composable("main") {
                            MainScreen(onLogout = {
                                // 🔥 লগ-আউট করলে সব ডাটা আবার রিসেট করে দেওয়া হচ্ছে, যাতে লগ-ইন স্ক্রিন আবার আসে
                                sharedPref.edit()
                                    .putBoolean("is_guest_mode", false)
                                    .putBoolean("never_show_login", false)
                                    .apply()

                                topLevelNavController.navigate("login") {
                                    popUpTo("main") { inclusive = true }
                                }
                            })
                        }
                    }
                }
            }
        }
    }
}