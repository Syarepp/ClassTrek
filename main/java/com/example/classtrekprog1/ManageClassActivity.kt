package com.example.classtrekprog1

import android.app.AlertDialog
import android.os.Bundle
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.drawerlayout.widget.DrawerLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import android.content.Intent
import android.view.View


class ManageClassActivity : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toggle: ActionBarDrawerToggle
    private lateinit var navView: NavigationView
    private lateinit var recyclerView: RecyclerView
    private lateinit var fab: FloatingActionButton

    private val classList = mutableListOf<String>()
    private lateinit var adapter: SimpleClassAdapter
    private lateinit var db: FirebaseFirestore
    private var listenerRegistration: ListenerRegistration? = null
    private val classIds = mutableListOf<String>() // 🔥 new list


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_manage_class)

        // Initialize Firebase
        db = FirebaseFirestore.getInstance()
        val currentUser = FirebaseAuth.getInstance().currentUser

        // Initialize Views
        drawerLayout = findViewById(R.id.drawerLayout)
        navView = findViewById(R.id.navView)
        recyclerView = findViewById(R.id.classRecyclerView)
        fab = findViewById(R.id.fab)
        val toolbar: androidx.appcompat.widget.Toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)

        // Drawer setup (same as before)
        toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open, R.string.navigation_drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        LecturerNavigationHelper.setupNavigation(this, drawerLayout, navView, R.id.nav_manage)

        // ✅ RecyclerView setup
        adapter = SimpleClassAdapter(classList, classIds)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        // ✅ Handle clicks on class items
        recyclerView.addOnItemTouchListener(
            RecyclerItemClickListener(this, recyclerView,
                object : RecyclerItemClickListener.OnItemClickListener {
                    override fun onItemClick(view: View, position: Int) {
                        val intent = Intent(this@ManageClassActivity, ClassDetailsActivity::class.java)
                        intent.putExtra("classId", classIds[position])
                        intent.putExtra("className", classList[position])
                        startActivity(intent)
                    }

                    override fun onLongItemClick(view: View?, position: Int) {
                        // You can later add long-press actions here (e.g. delete class)
                    }
                })
        )


        // ✅ Firestore data listener
        if (currentUser != null) {
            listenToClasses(currentUser.uid)
        }

        // ✅ Add Class button
        fab.setOnClickListener {
            if (currentUser != null) {
                showCreateDialog(currentUser.uid)
            } else {
                Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Function to show the "Create Class" dialog
    private fun showCreateDialog(userId: String) {
        val input = EditText(this)
        input.hint = "Enter class name"

        AlertDialog.Builder(this)
            .setTitle("Create New Class")
            .setView(input)
            .setPositiveButton("Add") { _, _ ->
                val className = input.text.toString().trim()
                if (className.isNotEmpty()) {
                    val newClass = hashMapOf(
                        "name" to className,
                        "lecturerId" to userId,
                        "timestamp" to System.currentTimeMillis()
                    )

                    db.collection("classes")
                        .add(newClass)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Class added successfully!", Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener {
                            Toast.makeText(this, "Error adding class: ${it.message}", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    Toast.makeText(this, "Class name cannot be empty", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // Real-time listener for class data
    private fun listenToClasses(userId: String) {
        listenerRegistration = db.collection("classes")
            .whereEqualTo("lecturerId", userId)
            .orderBy("timestamp")
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    Toast.makeText(this, "Error fetching data: ${error.message}", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                classList.clear()
                classIds.clear()

                for (doc in snapshots!!) {
                    val className = doc.getString("name") ?: "Unnamed Class"
                    classList.add(className)
                    classIds.add(doc.id) // 🔥 save Firestore document ID
                }

                adapter.notifyDataSetChanged()

            }
    }

    override fun onDestroy() {
        super.onDestroy()
        listenerRegistration?.remove()
    }
}
