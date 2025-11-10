package com.example.classtrekprog1

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore

class StudentHome : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toggle: ActionBarDrawerToggle
    private lateinit var navView: NavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_student_home)

        // ==== Toolbar ====
        val toolbar: androidx.appcompat.widget.Toolbar = findViewById(R.id.studentToolbar)
        setSupportActionBar(toolbar)

        // ==== Drawer ====
        drawerLayout = findViewById(R.id.studentDrawerLayout)
        navView = findViewById(R.id.studentNavView)

        toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open, R.string.navigation_drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        // ==== Request notification permission (Android 13+) ====
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
        }

        // ==== Navigation ====
        NavigationHelper.setupNavigation(this, navView)

        // ==== Create Timetable ====
        createTimetable()

        // ==== Load data ====
        listenForTimetableUpdates()
        listenForAssignmentReminders()
    }

    private fun createTimetable() {
        val hours = arrayOf("8:00", "9:00", "10:00", "11:00", "12:00", "1:00", "2:00", "3:00", "4:00", "5:00")
        val days = arrayOf("Mon", "Tue", "Wed", "Thu", "Fri")
        val table = findViewById<TableLayout>(R.id.studentTimetableTable)

        val cellWidth = 130
        val cellHeight = 100

        // Header Row
        val headerRow = TableRow(this)
        val corner = TextView(this).apply {
            text = ""
            width = 100
            height = cellHeight
            setBackgroundColor(getColor(android.R.color.darker_gray))
        }
        headerRow.addView(corner)

        for (hour in hours) {
            val header = TextView(this).apply {
                text = hour
                textSize = 16f
                gravity = android.view.Gravity.CENTER
                width = cellWidth
                height = cellHeight
                setBackgroundResource(android.R.drawable.dialog_holo_light_frame)
                setTextColor(getColor(android.R.color.black))
            }
            headerRow.addView(header)
        }
        table.addView(headerRow)

        // Rows
        for (day in days) {
            val row = TableRow(this)
            val dayLabel = TextView(this).apply {
                text = day
                textSize = 16f
                gravity = android.view.Gravity.CENTER
                width = 100
                height = cellHeight
                setBackgroundColor(getColor(android.R.color.darker_gray))
                setTextColor(getColor(android.R.color.white))
            }
            row.addView(dayLabel)

            for (hour in hours) {
                val cell = TextView(this).apply {
                    text = ""
                    width = cellWidth
                    height = cellHeight
                    gravity = android.view.Gravity.CENTER
                    setBackgroundResource(android.R.drawable.dialog_holo_light_frame)
                }
                row.addView(cell)
            }
            table.addView(row)
        }
    }

    private fun listenForTimetableUpdates() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val db = FirebaseFirestore.getInstance()
        val prefs = getSharedPreferences("student_settings", MODE_PRIVATE)
        val classRemindersEnabled = prefs.getBoolean("class_reminders_enabled", true)

        db.collection("users").document(user.uid)
            .collection("joinedClasses")
            .addSnapshotListener { joinedSnapshot, _ ->
                if (joinedSnapshot == null) return@addSnapshotListener

                val joinedIds = joinedSnapshot.documents.mapNotNull { it.id }

                if (joinedIds.isEmpty()) {
                    clearTimetableCells()
                    Toast.makeText(this, "You haven't joined any classes yet.", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                db.collection("classes")
                    .whereIn(FieldPath.documentId(), joinedIds)
                    .addSnapshotListener { classSnapshot, error ->
                        if (error != null || classSnapshot == null) return@addSnapshotListener

                        clearTimetableCells()

                        for (doc in classSnapshot.documents) {
                            val className = doc.getString("name") ?: continue
                            val slots = doc.get("timetableSlots") as? List<Map<String, Any>> ?: continue

                            for (slot in slots) {
                                val day = slot["day"] as? String ?: continue
                                val hour = slot["hour"] as? String ?: continue

                                // ✅ Place class on timetable
                                placeClassInCell(day, hour, className)

                                if (!classRemindersEnabled) continue // 🚫 Skip scheduling if disabled

                                // ✅ Ask for exact alarm permission if not granted
                                var canSchedule = true
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
                                    canSchedule = alarmManager.canScheduleExactAlarms()
                                    if (!canSchedule) {
                                        Toast.makeText(this, "Please allow exact alarms to enable reminders", Toast.LENGTH_LONG).show()
                                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                        startActivity(intent)
                                    }
                                }

                                // ✅ Schedule reminder safely
                                if (canSchedule) {
                                    NotificationScheduler.scheduleClassReminder(this, className, day, hour)
                                }
                            }
                        }
                    }
            }
    }

    private fun listenForAssignmentReminders() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val db = FirebaseFirestore.getInstance()
        val prefs = getSharedPreferences("student_settings", MODE_PRIVATE)
        val assignmentRemindersEnabled = prefs.getBoolean("assignment_reminders_enabled", true)

        if (!assignmentRemindersEnabled) return // 🚫 Skip entirely if off

        db.collection("users").document(user.uid)
            .collection("joinedClasses")
            .addSnapshotListener { joinedSnapshot, _ ->
                if (joinedSnapshot == null) return@addSnapshotListener

                val joinedIds = joinedSnapshot.documents.mapNotNull { it.id }
                if (joinedIds.isEmpty()) return@addSnapshotListener

                db.collection("classes")
                    .whereIn(FieldPath.documentId(), joinedIds)
                    .get()
                    .addOnSuccessListener { classSnapshot ->
                        for (classDoc in classSnapshot.documents) {
                            val classId = classDoc.id
                            db.collection("classes").document(classId)
                                .collection("assignments")
                                .get()
                                .addOnSuccessListener { assignments ->
                                    for (assignment in assignments) {
                                        val title = assignment.getString("title") ?: continue
                                        val dueDate = assignment.getString("dueDate") ?: continue
                                        NotificationScheduler.scheduleAssignmentReminder(
                                            this, title, dueDate
                                        )
                                    }
                                }
                        }
                    }
            }
    }

    private fun clearTimetableCells() {
        val table = findViewById<TableLayout>(R.id.studentTimetableTable)
        for (i in 1 until table.childCount) {
            val row = table.getChildAt(i) as TableRow
            for (j in 1 until row.childCount) {
                val cell = row.getChildAt(j) as TextView
                cell.text = ""
            }
        }
    }

    private fun placeClassInCell(day: String, hour: String, className: String) {
        val table = findViewById<TableLayout>(R.id.studentTimetableTable)
        val days = arrayOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday")
        val hours = arrayOf("8:00", "9:00", "10:00", "11:00", "12:00", "1:00", "2:00", "3:00", "4:00", "5:00")

        val rowIndex = days.indexOf(day) + 1
        val colIndex = hours.indexOf(hour) + 1
        if (rowIndex <= 0 || colIndex <= 0) return

        val row = table.getChildAt(rowIndex) as TableRow
        val cell = row.getChildAt(colIndex) as TextView
        cell.text = className
        cell.setBackgroundColor(getColor(android.R.color.holo_blue_light))
    }
}
