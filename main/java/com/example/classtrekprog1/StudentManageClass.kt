package com.example.classtrekprog1

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.widget.*
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class StudentManageClass : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toggle: ActionBarDrawerToggle
    private lateinit var navView: NavigationView
    private lateinit var fabAddClass: FloatingActionButton
    private lateinit var classContainer: LinearLayout

    private val classList = mutableListOf<String>()
    private val prefsName = "student_classes"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_student_manage_class)

        // ==== Drawer & Toolbar ====
        drawerLayout = findViewById(R.id.studentDrawerLayout)
        navView = findViewById(R.id.studentNavView)
        val toolbar: androidx.appcompat.widget.Toolbar = findViewById(R.id.studentToolbar)
        setSupportActionBar(toolbar)

        toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open, R.string.navigation_drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        NavigationHelper.setupNavigation(this, navView)

        // ==== UI ====
        classContainer = findViewById(R.id.classContainer)
        fabAddClass = findViewById(R.id.fabAddClass)

        // Load saved classes
        loadClasses()

        // Add new class via AutoComplete dialog
        fabAddClass.setOnClickListener {
            showAddClassDialog()
        }
    }

    // =================== ADD CLASS DIALOG =================== //
    private fun showAddClassDialog() {
        val db = FirebaseFirestore.getInstance()

        // Inflate dialog layout
        val dialogLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 24)
        }

        val input = AutoCompleteTextView(this).apply {
            hint = "Select existing class"
            setPadding(16, 24, 16, 24)
            setBackgroundResource(android.R.drawable.edit_text)
            threshold = 1 // show suggestions after 1 character
        }

        dialogLayout.addView(input)

        // 🔹 Load all existing classes for auto-suggest
        db.collection("classes")
            .get()
            .addOnSuccessListener { snapshot ->
                val classNames = snapshot.documents.mapNotNull { it.getString("name") }
                val adapter = ArrayAdapter(
                    this,
                    android.R.layout.simple_dropdown_item_1line,
                    classNames
                )
                input.setAdapter(adapter)
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to load class list", Toast.LENGTH_SHORT).show()
            }

        AlertDialog.Builder(this)
            .setTitle("Join Existing Class")
            .setView(dialogLayout)
            .setPositiveButton("Join") { _, _ ->
                val className = input.text.toString().trim()
                if (className.isEmpty()) {
                    Toast.makeText(this, "Please select a class name", Toast.LENGTH_SHORT).show()
                } else {
                    saveClass(className)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // =================== SAVE CLASS =================== //
    private fun saveClass(className: String) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            Toast.makeText(this, "Error: Not logged in", Toast.LENGTH_SHORT).show()
            return
        }

        val db = FirebaseFirestore.getInstance()

        // 🔍 Step 1: Check if class exists in Firestore
        db.collection("classes")
            .whereEqualTo("name", className)
            .get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.isEmpty) {
                    Toast.makeText(this, "No existing class found named \"$className\"", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                // ✅ Class exists — join the first match
                val classDoc = snapshot.documents.first()
                val classId = classDoc.id

                val joinedClass = hashMapOf(
                    "name" to className,
                    "classId" to classId,
                    "joinedAt" to System.currentTimeMillis()
                )

                db.collection("users").document(user.uid)
                    .collection("joinedClasses")
                    .document(classId)
                    .set(joinedClass)
                    .addOnSuccessListener {
                        addClassView(className, classId)
                        Toast.makeText(this, "Successfully joined $className", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Failed to join class: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error fetching class: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // =================== LOAD JOINED CLASSES =================== //
    private fun loadClasses() {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            Toast.makeText(this, "Error: No user logged in", Toast.LENGTH_SHORT).show()
            return
        }

        val db = FirebaseFirestore.getInstance()
        val userId = user.uid
        val joinedClassesRef = db.collection("users").document(userId).collection("joinedClasses")

        joinedClassesRef.get()
            .addOnSuccessListener { snapshot ->
                classList.clear()
                classContainer.removeAllViews()

                if (snapshot.isEmpty) {
                    Toast.makeText(this, "You haven't joined any classes yet.", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                for (doc in snapshot.documents) {
                    val className = doc.getString("name") ?: "Unnamed Class"
                    val classId = doc.id
                    classList.add(className)
                    addClassView(className, classId)
                }

                Toast.makeText(this, "Loaded ${snapshot.size()} joined classes", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                val msg = e.message ?: "Unknown error"
                Toast.makeText(this, "Error loading classes: $msg", Toast.LENGTH_LONG).show()
                Log.e("StudentManageClass", "Failed to load joined classes", e)
            }
    }

    // =================== ADD CLASS ITEM TO UI =================== //
    private fun addClassView(className: String, classId: String = "") {
        val inflater = LayoutInflater.from(this)
        val itemView = inflater.inflate(R.layout.item_joined_class, classContainer, false)

        val nameText = itemView.findViewById<TextView>(R.id.classNameText)
        val unjoinBtn = itemView.findViewById<ImageButton>(R.id.unjoinButton)

        nameText.text = className

        // 🔹 Tap to open details
        nameText.setOnClickListener {
            if (classId.isEmpty()) {
                Toast.makeText(this, "Invalid class ID", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val intent = Intent(this, StudentClassDetailsActivity::class.java)
            intent.putExtra("classId", classId)
            intent.putExtra("className", className)
            startActivity(intent)
        }

        // 🔹 Tap delete icon to unjoin
        unjoinBtn.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Unjoin Class")
                .setMessage("Do you want to unjoin \"$className\"?")
                .setPositiveButton("Yes") { _, _ ->
                    unjoinClass(classId, className)
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        classContainer.addView(itemView)
    }

    // =================== UNJOIN CLASS =================== //
    private fun unjoinClass(classId: String, className: String) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val db = FirebaseFirestore.getInstance()

        db.collection("users").document(user.uid)
            .collection("joinedClasses").document(classId)
            .delete()
            .addOnSuccessListener {
                Toast.makeText(this, "Unjoined $className", Toast.LENGTH_SHORT).show()
                loadClasses() // Refresh list
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to unjoin: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }
}
