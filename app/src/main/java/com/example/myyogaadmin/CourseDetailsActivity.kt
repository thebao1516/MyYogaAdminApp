package com.example.myyogaadmin

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

// Activity to display and manage details of a specific course
class CourseDetailsActivity : AppCompatActivity() {

    private lateinit var dbHelper: DatabaseHelper
    private var courseId: Long = -1 // Course ID from intent
    private var isEditMode = false // Track edit mode state

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_course_details)

        // Initialize back button
        val btnBack: ImageButton = findViewById(R.id.btnBack)
        btnBack.setOnClickListener {
            finish()
        }

        // Initialize database helper and validate course ID
        dbHelper = DatabaseHelper(this)
        courseId = intent.getLongExtra("course_id", -1)
        if (courseId == -1L) {
            Toast.makeText(this, "Invalid course", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Load and display course details
        updateCourseDetails()

        // Navigate to manage instances
        findViewById<Button>(R.id.btnManageInstances).setOnClickListener {
            val intent = Intent(this, CourseInstancesActivity::class.java).apply {
                putExtra("course_id", courseId)
            }
            startActivity(intent)
        }

        // Delete course from database
        findViewById<Button>(R.id.btnDeleteCourse).setOnClickListener {
            val rowsDeleted = dbHelper.deleteCourse(courseId)
            if (rowsDeleted > 0) {
                Toast.makeText(this, "Course deleted successfully", Toast.LENGTH_SHORT).show()
                setResult(RESULT_OK)
                finish()
            } else {
                Toast.makeText(this, "Failed to delete course", Toast.LENGTH_SHORT).show()
            }
        }

        // Toggle edit mode for course details
        val btnUpdateCourse = findViewById<Button>(R.id.btnUpdateCourse)
        val btnSaveCourse = findViewById<Button>(R.id.btnSaveCourse)
        btnUpdateCourse.setOnClickListener {
            isEditMode = !isEditMode
            toggleEditMode(isEditMode)
            btnUpdateCourse.text = if (isEditMode) "Cancel" else "Update Course"
            btnSaveCourse.visibility = if (isEditMode) View.VISIBLE else View.GONE
        }

        // Save updated course details
        btnSaveCourse.setOnClickListener {
            if (updateCourse()) {
                isEditMode = false
                toggleEditMode(false)
                btnUpdateCourse.text = "Update Course"
                btnSaveCourse.visibility = View.GONE
                updateCourseDetails() // Refresh displayed details
            }
        }
    }

    // Load and display course and instance details
    private fun updateCourseDetails() {
        val course = dbHelper.getCourseById(courseId)
        if (course == null) {
            Toast.makeText(this, "Course not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Populate EditText fields with course details
        findViewById<EditText>(R.id.etDay).setText("Day: ${course.day}")
        findViewById<EditText>(R.id.etTime).setText("Time: ${course.time}")
        findViewById<EditText>(R.id.etCapacity).setText("Capacity: ${course.capacity}")
        findViewById<EditText>(R.id.etDuration).setText("Duration: ${course.duration} minutes")
        findViewById<EditText>(R.id.etPrice).setText("Price: $${course.price}")
        findViewById<EditText>(R.id.etType).setText("Type: ${course.type}")
        findViewById<EditText>(R.id.etLevel).setText("Level: ${course.level}")
        findViewById<EditText>(R.id.etDescription).setText("Description: ${course.description}")

        // Display instance details if provided
        val instanceId = intent.getLongExtra("instance_id", -1)
        if (instanceId != -1L) {
            val instanceDate = intent.getStringExtra("instance_date") ?: ""
            val instanceTeacher = intent.getStringExtra("instance_teacher") ?: ""
            val instanceComments = intent.getStringExtra("instance_comments") ?: ""
            findViewById<TextView>(R.id.tvInstanceDetails).text = """
                Instance Details:
                Date: $instanceDate
                Teacher: $instanceTeacher
                Comments: $instanceComments
            """.trimIndent()
        } else {
            findViewById<TextView>(R.id.tvInstanceDetails).text = ""
        }
    }

    // Enable or disable EditText fields based on edit mode
    private fun toggleEditMode(enabled: Boolean) {
        findViewById<EditText>(R.id.etDay).isEnabled = enabled
        findViewById<EditText>(R.id.etTime).isEnabled = enabled
        findViewById<EditText>(R.id.etCapacity).isEnabled = enabled
        findViewById<EditText>(R.id.etDuration).isEnabled = enabled
        findViewById<EditText>(R.id.etPrice).isEnabled = enabled
        findViewById<EditText>(R.id.etType).isEnabled = enabled
        findViewById<EditText>(R.id.etLevel).isEnabled = enabled
        findViewById<EditText>(R.id.etDescription).isEnabled = enabled
    }

    // Update course details in database
    private fun updateCourse(): Boolean {
        try {
            // Extract values, removing prefixes
            val day = findViewById<EditText>(R.id.etDay).text.toString().removePrefix("Day: ").trim()
            val time = findViewById<EditText>(R.id.etTime).text.toString().removePrefix("Time: ").trim()
            val capacityText = findViewById<EditText>(R.id.etCapacity).text.toString().removePrefix("Capacity: ").trim()
            val durationText = findViewById<EditText>(R.id.etDuration).text.toString().removePrefix("Duration: ").removeSuffix(" minutes").trim()
            val priceText = findViewById<EditText>(R.id.etPrice).text.toString().removePrefix("Price: $").trim()
            val type = findViewById<EditText>(R.id.etType).text.toString().removePrefix("Type: ").trim()
            val level = findViewById<EditText>(R.id.etLevel).text.toString().removePrefix("Level: ").trim()
            val description = findViewById<EditText>(R.id.etDescription).text.toString().removePrefix("Description: ").trim()

            // Create updated Course object
            val updatedCourse = Course(
                id = courseId,
                day = day,
                time = time,
                capacity = capacityText.toInt(),
                duration = durationText.toInt(),
                price = priceText.toDouble(),
                type = type,
                level = level,
                description = description
            )

            // Log course data for debugging
            Log.d("CourseDetailsActivity", "Updating course: $updatedCourse")

            // Validate inputs
            if (day.isBlank()) {
                Toast.makeText(this, "Day cannot be empty", Toast.LENGTH_SHORT).show()
                return false
            }
            if (time.isBlank()) {
                Toast.makeText(this, "Time cannot be empty", Toast.LENGTH_SHORT).show()
                return false
            }
            if (capacityText.toIntOrNull() == null || capacityText.toInt() <= 0) {
                Toast.makeText(this, "Capacity must be a positive number", Toast.LENGTH_SHORT).show()
                return false
            }
            if (durationText.toIntOrNull() == null || durationText.toInt() <= 0) {
                Toast.makeText(this, "Duration must be a positive number", Toast.LENGTH_SHORT).show()
                return false
            }
            if (priceText.toDoubleOrNull() == null || priceText.toDouble() < 0) {
                Toast.makeText(this, "Price must be a non-negative number", Toast.LENGTH_SHORT).show()
                return false
            }
            if (type.isBlank()) {
                Toast.makeText(this, "Type cannot be empty", Toast.LENGTH_SHORT).show()
                return false
            }
            if (level.isBlank()) {
                Toast.makeText(this, "Level cannot be empty", Toast.LENGTH_SHORT).show()
                return false
            }

            // Update course in database
            val rowsUpdated = dbHelper.updateCourse(updatedCourse)
            if (rowsUpdated > 0) {
                Toast.makeText(this, "Course updated successfully", Toast.LENGTH_SHORT).show()
                Log.d("CourseDetailsActivity", "Course $courseId queued for Firebase sync")
                return true
            } else {
                Toast.makeText(this, "Failed to update course", Toast.LENGTH_SHORT).show()
                Log.w("CourseDetailsActivity", "Course $courseId not found in SQLite")
                return false
            }
        } catch (e: NumberFormatException) {
            Toast.makeText(this, "Invalid number format for capacity, duration, or price", Toast.LENGTH_SHORT).show()
            Log.e("CourseDetailsActivity", "NumberFormatException: ${e.message}")
            return false
        } catch (e: Exception) {
            Toast.makeText(this, "Error updating course: ${e.message}", Toast.LENGTH_SHORT).show()
            Log.e("CourseDetailsActivity", "Unexpected error: ${e.message}")
            return false
        }
    }
}