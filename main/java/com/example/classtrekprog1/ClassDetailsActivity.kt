package com.example.classtrekprog1

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.*

class ClassDetailsActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var assignmentRecyclerView: RecyclerView
    private lateinit var noDataTextView: TextView
    private lateinit var fab: FloatingActionButton
    private lateinit var deleteClassButton: Button
    private val assignmentList = mutableListOf<Assignment>()
    private lateinit var adapter: AssignmentAdapter
    private var classId: String? = null
    private var className: String? = null
    private var isLecturer: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_class_details)

        db = FirebaseFirestore.getInstance()
        val currentUser = FirebaseAuth.getInstance().currentUser

        // Retrieve intent data
        classId = intent.getStringExtra("classId")
        className = intent.getStringExtra("className")

        // Bind UI
        assignmentRecyclerView = findViewById(R.id.assignmentRecyclerView)
        noDataTextView = findViewById(R.id.noDataTextView)
        fab = findViewById(R.id.addAssignmentFab)
        deleteClassButton = findViewById(R.id.deleteClassButton)
        val classTitleTextView: TextView = findViewById(R.id.classTitleTextView)
        classTitleTextView.text = className ?: "Class Details"

        // Toolbar setup
        val toolbar: androidx.appcompat.widget.Toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = className ?: "Class Details"
        toolbar.setNavigationOnClickListener { onBackPressed() }

        // Set up RecyclerView
        adapter = AssignmentAdapter(assignmentList, classId ?: "", isEditable = false)
        assignmentRecyclerView.layoutManager = LinearLayoutManager(this)
        assignmentRecyclerView.adapter = adapter

        // Hide controls until verification completes
        fab.visibility = View.GONE
        deleteClassButton.visibility = View.GONE

        if (classId == null || currentUser == null) {
            Toast.makeText(this, "Invalid class or user", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Verify access based on role and ownership
        verifyClassAccess(classId!!, currentUser.uid) { role ->
            isLecturer = role == "lecturer"
            adapter.setEditable(isLecturer)

            if (isLecturer) {
                fab.visibility = View.VISIBLE
                deleteClassButton.visibility = View.VISIBLE
                fab.setOnClickListener { showAddAssignmentDialog() }
                deleteClassButton.setOnClickListener { confirmDeleteClass() }
            } else {
                fab.visibility = View.GONE
                deleteClassButton.visibility = View.GONE
            }

            loadAssignments(classId!!)
        }
    }

    private fun verifyClassAccess(classId: String, userId: String, callback: (String) -> Unit) {
        db.collection("users").document(userId).get()
            .addOnSuccessListener { userDoc ->
                val role = userDoc.getString("role") ?: "student"
                if (role == "student") {
                    callback("student")
                    return@addOnSuccessListener
                }

                // If lecturer, verify ownership
                db.collection("classes").document(classId).get()
                    .addOnSuccessListener { classDoc ->
                        val lecturerId = classDoc.getString("lecturerId")
                        if (lecturerId == userId) {
                            callback("lecturer")
                        } else {
                            Toast.makeText(this, "Access denied", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, "Error verifying class", Toast.LENGTH_SHORT).show()
                        finish()
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Error verifying user", Toast.LENGTH_SHORT).show()
                finish()
            }
    }

    private fun loadAssignments(classId: String) {
        db.collection("classes").document(classId)
            .collection("assignments")
            .orderBy("timestamp")
            .get()
            .addOnSuccessListener { documents ->
                assignmentList.clear()
                if (documents.isEmpty) {
                    noDataTextView.visibility = View.VISIBLE
                } else {
                    noDataTextView.visibility = View.GONE
                    for (doc in documents) {
                        val title = doc.getString("title") ?: "Untitled"
                        val dueDate = doc.getString("dueDate") ?: "No due date"
                        assignmentList.add(Assignment(title, dueDate))
                    }
                }
                adapter.notifyDataSetChanged()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Failed to load assignments: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showAddAssignmentDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_assignment, null)
        val titleInput = dialogView.findViewById<EditText>(R.id.assignmentTitleInput)
        val dateInput = dialogView.findViewById<EditText>(R.id.assignmentDateInput)

        // Date picker for due date
        dateInput.setOnClickListener {
            val calendar = Calendar.getInstance()
            DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    dateInput.setText("$dayOfMonth/${month + 1}/$year")
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        AlertDialog.Builder(this)
            .setTitle("Add Assignment")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val title = titleInput.text.toString().trim()
                val dueDate = dateInput.text.toString().trim()
                if (title.isNotEmpty() && dueDate.isNotEmpty()) {
                    val data = hashMapOf(
                        "title" to title,
                        "dueDate" to dueDate,
                        "timestamp" to System.currentTimeMillis()
                    )
                    db.collection("classes").document(classId!!)
                        .collection("assignments")
                        .add(data)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Assignment added!", Toast.LENGTH_SHORT).show()
                            loadAssignments(classId!!)
                        }
                        .addOnFailureListener {
                            Toast.makeText(this, "Failed to add: ${it.message}", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmDeleteClass() {
        AlertDialog.Builder(this)
            .setTitle("Delete Class")
            .setMessage("Are you sure you want to permanently delete this class?")
            .setPositiveButton("Delete") { _, _ ->
                db.collection("classes").document(classId!!)
                    .delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Class deleted successfully", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed to delete: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
