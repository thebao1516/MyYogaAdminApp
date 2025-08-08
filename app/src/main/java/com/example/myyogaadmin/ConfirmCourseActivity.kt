package com.example.myyogaadmin

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

// Activity to confirm course details before saving to database
class ConfirmCourseActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_confirm_course)

        // Initialize back button to close activity
        val btnBack: ImageButton = findViewById(R.id.btnBack)
        btnBack.setOnClickListener {
            finish()
        }

        // Retrieve course details from intent
        val day = intent.getStringExtra("day") ?: ""
        val time = intent.getStringExtra("time") ?: ""
        val capacity = intent.getStringExtra("capacity")?.toIntOrNull() ?: 0
        val duration = intent.getStringExtra("duration")?.toIntOrNull() ?: 0
        val price = intent.getStringExtra("price")?.toDoubleOrNull() ?: 0.0
        val type = intent.getStringExtra("type") ?: ""
        val level = intent.getStringExtra("level") ?: ""
        val description = intent.getStringExtra("description") ?: ""

        // Display course details in TextView
        val tvDetails: TextView = findViewById(R.id.tvDetails)
        tvDetails.text = """
            Day: $day
            Time: $time
            Capacity: $capacity
            Duration: $duration minutes
            Price: £$price
            Type: $type
            Level: $level
            Description: ${if (description.isEmpty()) "None" else description}
        """.trimIndent()

        // Edit button to return to AddCourseActivity with current details
        findViewById<Button>(R.id.btnEdit).setOnClickListener {
            val editIntent = Intent(this, AddCourseActivity::class.java).apply {
                putExtra("day", day)
                putExtra("time", time)
                putExtra("capacity", capacity.toString())
                putExtra("duration", duration.toString())
                putExtra("price", price.toString())
                putExtra("type", type)
                putExtra("level", level)
                putExtra("description", description)
            }
            startActivity(editIntent)
            finish() // Close current activity
        }

        // Confirm button to save course to database
        findViewById<Button>(R.id.btnConfirm).setOnClickListener {
            // Create Course object with entered details
            val course = Course(
                day = day,
                time = time,
                capacity = capacity,
                duration = duration,
                price = price,
                type = type,
                level = level,
                description = description
            )
            val dbHelper = DatabaseHelper(this)
            val result = dbHelper.insertCourse(course) // Insert course into SQLite
            if (result != -1L) {
                Toast.makeText(this, "Course added successfully", Toast.LENGTH_SHORT).show()
                val intent = Intent(this, ViewCoursesActivity::class.java)
                startActivity(intent) // Navigate to course list
                finish()
            } else {
                Toast.makeText(this, "Error adding course", Toast.LENGTH_SHORT).show()
            }
        }
    }
}