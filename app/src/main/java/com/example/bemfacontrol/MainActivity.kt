package com.example.bemfacontrol

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.example.bemfacontrol.ui.main.MainFragment
import com.example.bemfacontrol.ui.mine.MineFragment
import com.example.bemfacontrol.ui.set.SetFragment

class MainActivity : AppCompatActivity() {

    private lateinit var bottomNavigation: BottomNavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bottomNavigation = findViewById(R.id.bottomNavigation)

        // 默认显示主页
        replaceFragment(MainFragment())

        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_main -> {
                    replaceFragment(MainFragment())
                    true
                }
                R.id.nav_set -> {
                    replaceFragment(SetFragment())
                    true
                }
                R.id.nav_mine -> {
                    replaceFragment(MineFragment())
                    true
                }
                else -> false
            }
        }
    }

    private fun replaceFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
}
