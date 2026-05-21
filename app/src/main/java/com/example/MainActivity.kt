package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import com.example.data.PharmacyDatabase
import com.example.data.PharmacyRepository
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.PharmacyViewModel
import com.example.ui.PharmacyViewModelFactory
import com.example.ui.PharmacyWorkspace

class MainActivity : ComponentActivity() {
    
    private val database by lazy {
        Room.databaseBuilder(
            applicationContext,
            PharmacyDatabase::class.java,
            "pharmacy_db"
        )
        .fallbackToDestructiveMigration()
        .build()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val repository = PharmacyRepository(database.pharmacyDao())
        val factory = PharmacyViewModelFactory(repository)
        val viewModel = ViewModelProvider(this, factory)[PharmacyViewModel::class.java]

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                PharmacyWorkspace(
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
