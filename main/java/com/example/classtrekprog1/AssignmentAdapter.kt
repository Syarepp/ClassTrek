package com.example.classtrekprog1

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore
import java.util.*

class AssignmentAdapter(
    private val assignmentList: MutableList<Assignment>,
    private val classId: String,
    private var isEditable: Boolean = true
) : RecyclerView.Adapter<AssignmentAdapter.AssignmentViewHolder>() {

    private val db = FirebaseFirestore.getInstance()

    class AssignmentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val titleText: TextView = itemView.findViewById(R.id.assignmentTitle)
        val dateText: TextView = itemView.findViewById(R.id.assignmentDueDate)
        val menuBtn: ImageButton = itemView.findViewById(R.id.assignmentMenuBtn)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AssignmentViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_assignment, parent, false)
        return AssignmentViewHolder(view)
    }

    override fun onBindViewHolder(holder: AssignmentViewHolder, position: Int) {
        val assignment = assignmentList[position]
        holder.titleText.text = assignment.title.ifEmpty { "Untitled" }
        holder.dateText.text = "Due: ${assignment.dueDate.ifEmpty { "No due date" }}"
        holder.menuBtn.visibility = if (isEditable) View.VISIBLE else View.GONE

        if (isEditable) {
            holder.menuBtn.setOnClickListener {
                showPopupMenu(holder.itemView.context, it, assignment)
            }
        }
    }

    override fun getItemCount(): Int = assignmentList.size

    fun setEditable(editable: Boolean) {
        isEditable = editable
        notifyDataSetChanged()
    }

    private fun showPopupMenu(context: Context, anchor: View, assignment: Assignment) {
        val popup = PopupMenu(context, anchor)
        popup.menuInflater.inflate(R.menu.assignment_item_menu, popup.menu)
        popup.setOnMenuItemClickListener {
            when (it.itemId) {
                R.id.menu_edit -> {
                    showEditDialog(context, assignment)
                    true
                }
                R.id.menu_delete -> {
                    confirmDelete(context, assignment)
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun showEditDialog(context: Context, assignment: Assignment) {
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_add_assignment, null)
        val titleInput = dialogView.findViewById<EditText>(R.id.assignmentTitleInput)
        val dueDateInput = dialogView.findViewById<EditText>(R.id.assignmentDateInput)

        titleInput.setText(assignment.title)
        dueDateInput.setText(assignment.dueDate)

        dueDateInput.setOnClickListener {
            val calendar = Calendar.getInstance()
            DatePickerDialog(
                context,
                { _, year, month, day -> dueDateInput.setText("$day/${month + 1}/$year") },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        AlertDialog.Builder(context)
            .setTitle("Edit Assignment")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val newTitle = titleInput.text.toString().trim()
                val newDueDate = dueDateInput.text.toString().trim()
                if (newTitle.isNotEmpty() && newDueDate.isNotEmpty()) {
                    db.collection("classes").document(classId)
                        .collection("assignments")
                        .whereEqualTo("title", assignment.title)
                        .whereEqualTo("dueDate", assignment.dueDate)
                        .get()
                        .addOnSuccessListener { result ->
                            for (doc in result) {
                                db.collection("classes").document(classId)
                                    .collection("assignments").document(doc.id)
                                    .update(mapOf("title" to newTitle, "dueDate" to newDueDate))
                            }
                            Toast.makeText(context, "Assignment updated", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    Toast.makeText(context, "Please fill all fields", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmDelete(context: Context, assignment: Assignment) {
        AlertDialog.Builder(context)
            .setTitle("Delete Assignment")
            .setMessage("Are you sure you want to delete this assignment?")
            .setPositiveButton("Yes") { _, _ ->
                db.collection("classes").document(classId)
                    .collection("assignments")
                    .whereEqualTo("title", assignment.title)
                    .whereEqualTo("dueDate", assignment.dueDate)
                    .get()
                    .addOnSuccessListener { result ->
                        for (doc in result) {
                            db.collection("classes").document(classId)
                                .collection("assignments").document(doc.id).delete()
                        }
                        Toast.makeText(context, "Deleted successfully", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(context, "Failed to delete: ${it.message}", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("No", null)
            .show()
    }
}
