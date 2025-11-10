package com.example.classtrekprog1

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.*

class SettingsActivity : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toggle: ActionBarDrawerToggle
    private lateinit var navView: NavigationView
    private lateinit var db: FirebaseFirestore

    private lateinit var reminderSpinner: Spinner
    private lateinit var saveButton: Button
    private lateinit var testButton: Button
    private lateinit var switchClass: SwitchCompat
    private lateinit var switchAssignment: SwitchCompat

    private val prefsName = "lecturer_settings"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        // ==== Toolbar ====
        val toolbar: androidx.appcompat.widget.Toolbar = findViewById(R.id.lecturerSettingsToolbar)
        setSupportActionBar(toolbar)

        // ==== Drawer ====
        drawerLayout = findViewById(R.id.lecturerSettingsDrawerLayout)
        navView = findViewById(R.id.lecturerSettingsNavView)
        toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open, R.string.navigation_drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        LecturerNavigationHelper.setupNavigation(this, drawerLayout, navView, R.id.nav_settings)

        // ==== Permissions ====
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
        }

        db = FirebaseFirestore.getInstance()

        // ==== Bind Views ====
        reminderSpinner = findViewById(R.id.reminderTimeSpinner)
        saveButton = findViewById(R.id.saveSettingsButton)
        testButton = findViewById(R.id.testReminderButton)
        switchClass = findViewById(R.id.switchClassReminders)
        switchAssignment = findViewById(R.id.switchAssignmentReminders)

        // Load and assign saved states
        loadSavedSettings()

        // ==== Button Actions ====
        saveButton.setOnClickListener { saveSettings() }
        testButton.setOnClickListener { testNotification() }
    }

    private fun loadSavedSettings() {
        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        reminderSpinner.setSelection(prefs.getInt("reminder_index", 2))
        switchClass.isChecked = prefs.getBoolean("class_reminders_enabled", true)
        switchAssignment.isChecked = prefs.getBoolean("assignment_reminders_enabled", true)
    }

    private fun saveSettings() {
        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        prefs.edit().apply {
            putInt("reminder_index", reminderSpinner.selectedItemPosition)
            putBoolean("class_reminders_enabled", switchClass.isChecked)
            putBoolean("assignment_reminders_enabled", switchAssignment.isChecked)
            apply()
        }

        val user = FirebaseAuth.getInstance().currentUser ?: return
        val settingsData = hashMapOf(
            "reminderTime" to reminderSpinner.selectedItem.toString(),
            "classReminders" to switchClass.isChecked,
            "assignmentReminders" to switchAssignment.isChecked
        )

        db.collection("users").document(user.uid)
            .collection("settings").document("lecturer_preferences")
            .set(settingsData)
            .addOnSuccessListener {
                Toast.makeText(this, "Settings saved successfully", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to save settings", Toast.LENGTH_SHORT).show()
            }
    }

    private fun testNotification() {
        Toast.makeText(this, "Test reminder clicked", Toast.LENGTH_SHORT).show()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                Toast.makeText(this, "Please allow exact alarm permission in settings", Toast.LENGTH_LONG).show()
                val intent = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                startActivity(intent)
                return
            }
        }

        val intent = Intent(this, ReminderReceiver::class.java).apply {
            putExtra("title", "Test Reminder")
            putExtra("message", "This is a test notification — it should appear in 5 seconds.")
        }

        val pendingIntent = PendingIntent.getBroadcast(
            this,
            Random().nextInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerTime = System.currentTimeMillis() + 5000
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
        Toast.makeText(this, "Test reminder will appear in 5 seconds", Toast.LENGTH_SHORT).show()
    }
}
