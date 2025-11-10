package com.example.classtrekprog1

import android.content.Intent
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.navigation.NavigationView
import com.google.firebase.auth.FirebaseAuth

object LecturerNavigationHelper {

    fun setupNavigation(
        activity: AppCompatActivity,
        drawerLayout: DrawerLayout,
        navView: NavigationView,
        checkedItemId: Int
    ) {
        navView.setCheckedItem(checkedItemId)

        navView.setNavigationItemSelectedListener { menuItem ->
            if (!menuItem.isCheckable) {
                menuItem.isCheckable = true
            }
            if (!menuItem.isChecked) {
                menuItem.isChecked = true
            }

            val handled = when (menuItem.itemId) {
                R.id.nav_home -> {
                    if (activity !is LecturerHome) {
                        val intent = Intent(activity, LecturerHome::class.java)
                        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                        activity.startActivity(intent)
                    }
                    true
                }

                R.id.nav_manage -> {
                    if (activity !is ManageClassActivity) {
                        val intent = Intent(activity, ManageClassActivity::class.java)
                        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                        activity.startActivity(intent)
                    }
                    true
                }

                R.id.nav_settings -> {
                    if (activity !is SettingsActivity) {
                        val intent = Intent(activity, SettingsActivity::class.java)
                        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                        activity.startActivity(intent)
                    }
                    true
                }

                R.id.nav_logout -> {
                    FirebaseAuth.getInstance().signOut()
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.logged_out_message),
                        Toast.LENGTH_SHORT
                    ).show()

                    val intent = Intent(activity, LoginPage::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    activity.startActivity(intent)
                    activity.finish()
                    true
                }

                else -> false
            }

            if (handled) {
                drawerLayout.closeDrawer(GravityCompat.START)
            }
            handled
        }
    }
}
