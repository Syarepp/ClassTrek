package com.example.classtrekprog1

import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth
import kotlin.jvm.java

object NavigationHelper {

    fun setupNavigation(context: Context, navView: NavigationView) {
        navView.setNavigationItemSelectedListener {
            when (it.itemId) {
                R.id.nav_home -> {
                    context.startActivity(Intent(context, StudentHome::class.java))
                    true
                }
                R.id.nav_manage_class -> {
                    context.startActivity(Intent(context, StudentManageClass::class.java))
                    true
                }
                R.id.nav_settings -> {
                    context.startActivity(Intent(context, StudentSettings::class.java))
                    true
                }
                R.id.nav_logout -> {
                    FirebaseAuth.getInstance().signOut()
                    Toast.makeText(context, "Logged out", Toast.LENGTH_SHORT).show()

                    val intent = Intent(context, LoginPage::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    context.startActivity(intent)
                    true
                }
                else -> false
            }
        }
    }
}
