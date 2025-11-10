package com.example.classtrekprog1

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class SimpleClassAdapter(
    private val classNames: List<String>,
    private val classIds: List<String> // 🔥 new list for Firestore document IDs
) : RecyclerView.Adapter<SimpleClassAdapter.ClassViewHolder>() {

    class ClassViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val className: TextView = itemView.findViewById(R.id.classNameText)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ClassViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_class, parent, false)
        return ClassViewHolder(view)
    }

    override fun onBindViewHolder(holder: ClassViewHolder, position: Int) {
        holder.className.text = classNames[position]

        // ✅ When user taps a class → open details page
        holder.itemView.setOnClickListener { _ ->
            val context = holder.itemView.context
            val intent = Intent(context, ClassDetailsActivity::class.java)
            intent.putExtra("CLASS_ID", classIds[position])
            intent.putExtra("CLASS_NAME", classNames[position])
            context.startActivity(intent)
        }
    }

    override fun getItemCount(): Int = classNames.size
}
