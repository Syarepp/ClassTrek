package com.example.classtrekprog1

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import java.util.*

object NotificationScheduler {

    fun scheduleClassReminder(context: Context, className: String, classDay: String, classHour: String) {
        val prefs = context.getSharedPreferences("student_settings", Context.MODE_PRIVATE)
        val selectedIndex = prefs.getInt("reminder_index", 2)
        val minutesBefore = when (selectedIndex) {
            0 -> 15
            1 -> 30
            2 -> 60
            3 -> 120
            4 -> 180
            5 -> 360
            6 -> 720   // 12 hours before
            else -> 60
        }

        try {
            val dayMap = mapOf(
                "Monday" to Calendar.MONDAY,
                "Tuesday" to Calendar.TUESDAY,
                "Wednesday" to Calendar.WEDNESDAY,
                "Thursday" to Calendar.THURSDAY,
                "Friday" to Calendar.FRIDAY
            )

            val targetDay = dayMap[classDay] ?: return
            val parts = classHour.replace(" ", "").split(":")
            val classHourInt = parts[0].toInt()
            val classMinuteInt = parts[1].toInt()

            // Set class time
            val now = Calendar.getInstance()
            val classTime = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_WEEK, targetDay)
                set(Calendar.HOUR_OF_DAY, classHourInt)
                set(Calendar.MINUTE, classMinuteInt)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            // If it's past this week's class, move to next week
            if (classTime.timeInMillis <= now.timeInMillis) {
                classTime.add(Calendar.WEEK_OF_YEAR, 1)
            }

            // Apply reminder offset
            val reminderTime = classTime.timeInMillis - (minutesBefore * 60 * 1000)
            if (reminderTime <= System.currentTimeMillis()) return

            // ----- Smart text formatting -----
            val diffMillis = classTime.timeInMillis - now.timeInMillis
            val diffHours = diffMillis / (1000 * 60 * 60)
            val diffDays = diffHours / 24

            val timeFormat = java.text.SimpleDateFormat("h:mm a", Locale.getDefault())
            val classTimeStr = timeFormat.format(classTime.time)

            val dayMessage = when {
                diffDays == 0L -> "today at $classTimeStr"
                diffDays == 1L -> "tomorrow at $classTimeStr"
                diffDays > 1L -> "in $diffDays days at $classTimeStr"
                else -> "soon at $classTimeStr"
            }

            val message = "$className starts $dayMessage!"

            // Intent for notification receiver
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra("title", "Upcoming Class")
                putExtra("message", message)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                (className + classDay + classHour).hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderTime, pendingIntent)

            Toast.makeText(context, "Reminder set for $className ($dayMessage)", Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Toast.makeText(context, "Failed to schedule reminder: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun scheduleAssignmentReminder(context: Context, assignmentTitle: String, dueDateString: String) {
        try {
            // Expecting format: "dd/MM/yyyy" or "dd/MM/yyyy HH:mm"
            val dateFormats = listOf(
                java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()),
                java.text.SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            )

            var dueDate: Date? = null
            for (format in dateFormats) {
                try {
                    dueDate = format.parse(dueDateString)
                    if (dueDate != null) break
                } catch (_: Exception) { }
            }
            if (dueDate == null) return

            // Reminder offset from settings
            val prefs = context.getSharedPreferences("student_settings", Context.MODE_PRIVATE)
            val index = prefs.getInt("reminder_index", 2)
            val minutesBefore = when (index) {
                0 -> 15
                1 -> 30
                2 -> 60
                3 -> 120
                4 -> 180
                5 -> 360
                6 -> 720   // 12 hours before
                else -> 60
            }

            val reminderTime = dueDate.time - (minutesBefore * 60 * 1000)
            if (reminderTime <= System.currentTimeMillis()) return

            // ----- Smart text formatting -----
            val now = Calendar.getInstance()
            val due = Calendar.getInstance().apply { time = dueDate }

            val diffMillis = due.timeInMillis - now.timeInMillis
            val diffHours = diffMillis / (1000 * 60 * 60)
            val diffDays = diffHours / 24

            val timeFormat = java.text.SimpleDateFormat("h:mm a", Locale.getDefault())
            val dueTimeStr = timeFormat.format(due.time)

            val dueMessage: String = when {
                diffDays == 0L -> "due today at $dueTimeStr"
                diffDays == 1L -> "due tomorrow at $dueTimeStr"
                diffDays > 1L -> "due in $diffDays days at $dueTimeStr"
                else -> "due soon"
            }

            val message = "$assignmentTitle is $dueMessage!"

            // Intent for the receiver
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra("title", "Assignment Reminder")
                putExtra("message", message)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                (assignmentTitle + dueDateString).hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderTime, pendingIntent)

            Toast.makeText(context, "Assignment reminder set for $assignmentTitle", Toast.LENGTH_SHORT).show()

        } catch (e: Exception) {
            Toast.makeText(context, "Failed to schedule assignment reminder", Toast.LENGTH_SHORT).show()
        }
    }


}
