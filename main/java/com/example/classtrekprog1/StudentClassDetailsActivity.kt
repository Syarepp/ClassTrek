package com.example.classtrekprog1

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore

class StudentClassDetailsActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var assignmentRecyclerView: RecyclerView
    private lateinit var noDataTextView: TextView
    private val assignmentList = mutableListOf<Assignment>()
    private lateinit var adapter: AssignmentAdapter
    private var classId: String? = null
    private var className: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_class_details)

        db = FirebaseFirestore.getInstance()
        classId = intent.getStringExtra("classId")
        className = intent.getStringExtra("className")

        // Bind UI
        assignmentRecyclerView = findViewById(R.id.assignmentRecyclerView)
        noDataTextView = findViewById(R.id.noDataTextView)
        val classTitleTextView: TextView = findViewById(R.id.classTitleTextView)
        val toolbar: androidx.appcompat.widget.Toolbar = findViewById(R.id.toolbar)
        val deleteButton: View = findViewById(R.id.deleteClassButton)
        val fab: View = findViewById(R.id.addAssignmentFab)

        // Hide editing buttons for students
        deleteButton.visibility = View.GONE
        fab.visibility = View.GONE

        classTitleTextView.text = className ?: "Class Details"
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = className ?: "Class Details"
        toolbar.setNavigationOnClickListener { onBackPressed() }

        // Set up RecyclerView (read-only)
        adapter = AssignmentAdapter(assignmentList, classId ?: "", isEditable = false)
        assignmentRecyclerView.layoutManager = LinearLayoutManager(this)
        assignmentRecyclerView.adapter = adapter

        if (classId != null) {
            loadAssignments(classId!!)
        } else {
            Toast.makeText(this, "Invalid class ID", Toast.LENGTH_SHORT).show()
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
                Toast.makeText(this, "Failed to load: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }
}
