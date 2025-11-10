package com.example.classtrekprog1

import android.app.AlertDialog
import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.DragEvent
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class LecturerHome : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toggle: ActionBarDrawerToggle
    private lateinit var navView: NavigationView
    private lateinit var classWidgetContainer: LinearLayout
    private lateinit var db: FirebaseFirestore
    private var classListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lecturer_home)

        drawerLayout = findViewById(R.id.drawerLayout)
        navView = findViewById(R.id.navView)
        classWidgetContainer = findViewById(R.id.lecturerClassWidgetContainer)
        val toolbar: androidx.appcompat.widget.Toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)

        db = FirebaseFirestore.getInstance()

        val clearButton: Button = findViewById(R.id.clearTimetableButton)
        clearButton.setOnClickListener { showClearOptionsDialog() }

        val refreshButton: Button = findViewById(R.id.refreshTimetableButton)
        refreshButton.setOnClickListener { refreshTimetable() }

        toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open, R.string.navigation_drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        navView.setNavigationItemSelectedListener {
            when (it.itemId) {
                R.id.nav_home -> Toast.makeText(this, "Already at Home", Toast.LENGTH_SHORT).show()
                R.id.nav_manage -> startActivity(Intent(this, ManageClassActivity::class.java))
                R.id.nav_settings -> startActivity(Intent(this, SettingsActivity::class.java))
                R.id.nav_logout -> logoutLecturer()
            }
            drawerLayout.closeDrawers()
            true
        }

        createTimetable()
        loadLecturerClasses()
        refreshTimetable()

        // ✅ Schedule reminders based on lecturer settings
        scheduleLecturerReminders()
    }

    // ------------------ Reminder Scheduling ------------------

    private fun scheduleLecturerReminders() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val prefs = getSharedPreferences("lecturer_settings", MODE_PRIVATE)
        val classRemindersEnabled = prefs.getBoolean("class_reminders_enabled", true)
        val assignmentRemindersEnabled = prefs.getBoolean("assignment_reminders_enabled", true)

        if (!classRemindersEnabled && !assignmentRemindersEnabled) return

        // Check alarm permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                Toast.makeText(this, "Please allow exact alarm permission in settings", Toast.LENGTH_LONG).show()
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                startActivity(intent)
                return
            }
        }

        db.collection("classes")
            .whereEqualTo("lecturerId", user.uid)
            .get()
            .addOnSuccessListener { snapshot ->
                var classCount = 0
                var assignmentCount = 0

                for (doc in snapshot.documents) {
                    val className = doc.getString("name") ?: continue
                    val slots = doc.get("timetableSlots") as? List<Map<String, Any>> ?: emptyList()

                    if (classRemindersEnabled) {
                        for (slot in slots) {
                            val day = slot["day"] as? String ?: continue
                            val hour = slot["hour"] as? String ?: continue
                            NotificationScheduler.scheduleClassReminder(this, className, day, hour)
                            classCount++
                        }
                    }

                    if (assignmentRemindersEnabled) {
                        db.collection("classes").document(doc.id)
                            .collection("assignments")
                            .get()
                            .addOnSuccessListener { assignments ->
                                for (assignment in assignments) {
                                    val title = assignment.getString("title") ?: continue
                                    val dueDate = assignment.getString("dueDate") ?: continue
                                    NotificationScheduler.scheduleAssignmentReminder(this, title, dueDate)
                                    assignmentCount++
                                }
                                if (classCount > 0 || assignmentCount > 0) {
                                    Toast.makeText(
                                        this,
                                        "Reminders set: $classCount classes, $assignmentCount assignments",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                    }
                }
            }
    }

    // ------------------ Create and Refresh Timetable ------------------

    private fun createTimetable() {
        val timetable = findViewById<TableLayout>(R.id.lecturerTimetableTable)
        timetable.removeAllViews()

        val hours = arrayOf("8:00", "9:00", "10:00", "11:00", "12:00", "1:00", "2:00", "3:00", "4:00", "5:00")
        val days = resources.getStringArray(R.array.timetable_days)

        val cellWidth = resources.getDimensionPixelSize(R.dimen.timetable_cell_width)
        val cellHeight = resources.getDimensionPixelSize(R.dimen.timetable_cell_height)
        val dayLabelWidth = resources.getDimensionPixelSize(R.dimen.timetable_day_label_width)

        // Header
        val headerRow = TableRow(this)
        val corner = TextView(this).apply {
            text = getString(R.string.timetable_day_header)
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(getColor(android.R.color.white))
            setBackgroundColor(getColor(android.R.color.darker_gray))
            layoutParams = TableRow.LayoutParams(dayLabelWidth, cellHeight)
        }
        headerRow.addView(corner)

        for (hour in hours) {
            val header = TextView(this).apply {
                text = hour
                textSize = 16f
                gravity = Gravity.CENTER
                setBackgroundResource(android.R.drawable.dialog_holo_light_frame)
                setTextColor(getColor(android.R.color.black))
                layoutParams = TableRow.LayoutParams(cellWidth, cellHeight)
            }
            headerRow.addView(header)
        }
        timetable.addView(headerRow)

        for (day in days) {
            val row = TableRow(this)
            val dayLabel = TextView(this).apply {
                text = day
                textSize = 16f
                gravity = Gravity.CENTER_VERTICAL
                setPadding(8, 8, 8, 8)
                setBackgroundColor(getColor(android.R.color.darker_gray))
                setTextColor(getColor(android.R.color.white))
                layoutParams = TableRow.LayoutParams(dayLabelWidth, cellHeight)
            }
            row.addView(dayLabel)

            val currentDay = day

            for (hour in hours) {
                val cell = TextView(this).apply {
                    text = ""
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setBackgroundResource(android.R.drawable.dialog_holo_light_frame)
                    layoutParams = TableRow.LayoutParams(cellWidth, cellHeight)
                }
                val defaultBackground = cell.background
                val currentHour = hour

                cell.setOnDragListener { v, event ->
                    when (event.action) {
                        DragEvent.ACTION_DRAG_STARTED -> {
                            val desc = event.clipDescription
                            desc != null && desc.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN)
                        }

                        DragEvent.ACTION_DRAG_ENTERED -> {
                            v.setBackgroundColor(ContextCompat.getColor(this, R.color.teal_200))
                            true
                        }

                        DragEvent.ACTION_DRAG_EXITED -> {
                            val c = v as TextView
                            if (c.text.isEmpty()) c.background = defaultBackground
                            else c.setBackgroundColor(ContextCompat.getColor(this, android.R.color.holo_blue_light))
                            true
                        }

                        DragEvent.ACTION_DROP -> {
                            val className = event.clipData.getItemAt(0).text?.toString()
                                ?: event.localState as? String

                            if (!className.isNullOrEmpty()) {
                                (v as TextView).apply {
                                    text = className
                                    setTextColor(getColor(android.R.color.black))
                                    setBackgroundColor(getColor(android.R.color.holo_blue_light))
                                }

                                val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@setOnDragListener true

                                db.collection("classes")
                                    .whereEqualTo("lecturerId", uid)
                                    .whereEqualTo("name", className)
                                    .get()
                                    .addOnSuccessListener { result ->
                                        val docRef = result.documents.firstOrNull()?.reference
                                        if (docRef != null) {
                                            val newSlot = mapOf("day" to currentDay, "hour" to currentHour)
                                            docRef.update("timetableSlots", FieldValue.arrayUnion(newSlot))
                                        }
                                    }
                            }
                            true
                        }

                        DragEvent.ACTION_DRAG_ENDED -> {
                            val c = v as TextView
                            if (c.text.isEmpty()) c.background = defaultBackground
                            else c.setBackgroundColor(getColor(android.R.color.holo_blue_light))
                            true
                        }

                        else -> false
                    }
                }

                row.addView(cell)
            }
            timetable.addView(row)
        }
    }

    private fun refreshTimetable() {
        val timetable = findViewById<TableLayout>(R.id.lecturerTimetableTable)
        createTimetable()

        val user = FirebaseAuth.getInstance().currentUser ?: return

        db.collection("classes")
            .whereEqualTo("lecturerId", user.uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val days = resources.getStringArray(R.array.timetable_days)
                val hours = arrayOf("8:00", "9:00", "10:00", "11:00", "12:00", "1:00", "2:00", "3:00", "4:00", "5:00")

                for (doc in snapshot.documents) {
                    val className = doc.getString("name") ?: continue
                    val slots = doc.get("timetableSlots") as? List<Map<String, Any>> ?: continue

                    for (slot in slots) {
                        val day = slot["day"] as? String ?: continue
                        val hour = slot["hour"] as? String ?: continue
                        val rowIndex = days.indexOf(day) + 1
                        val colIndex = hours.indexOf(hour) + 1
                        if (rowIndex > 0 && colIndex > 0) {
                            val row = timetable.getChildAt(rowIndex) as? TableRow ?: continue
                            val cell = row.getChildAt(colIndex) as? TextView ?: continue
                            cell.text = className
                            cell.setBackgroundColor(getColor(android.R.color.holo_blue_light))
                            cell.setTextColor(getColor(android.R.color.black))
                        }
                    }
                }
            }
    }

    // ------------------ Clear Timetable Options ------------------

    private fun showClearOptionsDialog() {
        val options = arrayOf("Entire Timetable", "Specific Day", "Specific Class")

        AlertDialog.Builder(this)
            .setTitle("Clear Timetable")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> confirmClearAll()
                    1 -> showClearByDayDialog()
                    2 -> showClearByClassDialog()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmClearAll() {
        AlertDialog.Builder(this)
            .setTitle("Clear Entire Timetable")
            .setMessage("Are you sure you want to remove all classes from the timetable?")
            .setPositiveButton("Yes") { _, _ ->
                clearTimetableAll()
                refreshTimetable()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showClearByDayDialog() {
        val days = resources.getStringArray(R.array.timetable_days)

        AlertDialog.Builder(this)
            .setTitle("Select a Day to Clear")
            .setItems(days) { _, index -> clearTimetableByDay(days[index]) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun clearTimetableByDay(dayToClear: String) {
        val user = FirebaseAuth.getInstance().currentUser ?: return

        db.collection("classes")
            .whereEqualTo("lecturerId", user.uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val batch = db.batch()
                for (doc in snapshot.documents) {
                    val slots = doc.get("timetableSlots") as? List<Map<String, Any>> ?: continue
                    val remainingSlots = slots.filterNot { it["day"] == dayToClear }
                    batch.update(doc.reference, "timetableSlots", remainingSlots)
                }
                batch.commit().addOnSuccessListener {
                    createTimetable()
                    refreshTimetable()
                    Toast.makeText(this, "Cleared all slots for $dayToClear", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun showClearByClassDialog() {
        val user = FirebaseAuth.getInstance().currentUser ?: return

        db.collection("classes")
            .whereEqualTo("lecturerId", user.uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val classNames = snapshot.documents.mapNotNull { it.getString("name") }.toTypedArray()

                AlertDialog.Builder(this)
                    .setTitle("Select a Class to Clear")
                    .setItems(classNames) { _, index -> clearTimetableByClass(classNames[index]) }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
    }

    private fun clearTimetableByClass(className: String) {
        val user = FirebaseAuth.getInstance().currentUser ?: return

        db.collection("classes")
            .whereEqualTo("lecturerId", user.uid)
            .whereEqualTo("name", className)
            .get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.isEmpty) {
                    val docRef = snapshot.documents.first().reference
                    docRef.update("timetableSlots", emptyList<Map<String, Any>>())
                        .addOnSuccessListener {
                            createTimetable()
                            refreshTimetable()
                            Toast.makeText(this, "Cleared all slots for $className", Toast.LENGTH_SHORT).show()
                        }
                }
            }
    }

    private fun clearTimetableAll() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        db.collection("classes")
            .whereEqualTo("lecturerId", user.uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val batch = db.batch()
                for (doc in snapshot.documents) {
                    batch.update(doc.reference, "timetableSlots", emptyList<Map<String, Any>>())
                }
                batch.commit().addOnSuccessListener {
                    createTimetable()
                    refreshTimetable()
                    Toast.makeText(this, "All timetable slots cleared", Toast.LENGTH_SHORT).show()
                }
            }
    }

    // ------------------ Class Widgets ------------------

    private fun loadLecturerClasses() {
        val currentUser = FirebaseAuth.getInstance().currentUser ?: return

        classListener?.remove()
        classListener = db.collection("classes")
            .whereEqualTo("lecturerId", currentUser.uid)
            .addSnapshotListener { snapshots, error ->
                classWidgetContainer.removeAllViews()
                if (error != null || snapshots == null || snapshots.isEmpty) {
                    addEmptyWidgetMessage()
                    return@addSnapshotListener
                }
                for (doc in snapshots) {
                    val className = doc.getString("name") ?: "Unnamed Class"
                    classWidgetContainer.addView(createClassWidget(className))
                }
            }
    }

    private fun addEmptyWidgetMessage() {
        val emptyView = TextView(this).apply {
            text = getString(R.string.no_classes_available)
            setPadding(16, 8, 16, 8)
            setTextColor(getColor(android.R.color.darker_gray))
        }
        classWidgetContainer.addView(emptyView)
    }

    private fun createClassWidget(className: String): View {
        val padding = resources.getDimensionPixelSize(R.dimen.class_widget_padding)
        val margin = resources.getDimensionPixelSize(R.dimen.class_widget_margin)

        val widget = TextView(this).apply {
            text = className
            setPadding(padding, padding / 2, padding, padding / 2)
            setBackgroundResource(R.drawable.bg_class_widget)
            setTextColor(getColor(android.R.color.white))
            textSize = 14f
            setOnTouchListener { view, event ->
                if (event.action == MotionEvent.ACTION_DOWN) {
                    val clipData = ClipData.newPlainText("className", className)
                    val shadow = View.DragShadowBuilder(view)
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
                        view.startDragAndDrop(clipData, shadow, className, 0)
                    else
                        @Suppress("DEPRECATION") view.startDrag(clipData, shadow, className, 0)
                    true
                } else false
            }
        }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.setMargins(margin, margin / 2, margin, margin / 2)
        widget.layoutParams = params
        return widget
    }

    private fun logoutLecturer() {
        classListener?.remove()
        classListener = null
        FirebaseAuth.getInstance().signOut()
        Toast.makeText(this, "Logged out", Toast.LENGTH_SHORT).show()
        drawerLayout.postDelayed({
            startActivity(Intent(this, LoginPage::class.java))
            finish()
        }, 150)
    }

    override fun onDestroy() {
        super.onDestroy()
        classListener?.remove()
        classListener = null
    }
}
