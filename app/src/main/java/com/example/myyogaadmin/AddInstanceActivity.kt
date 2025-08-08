package com.example.myyogaadmin

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

// Activity for adding or updating a class instance for a specific course
class AddInstanceActivity : AppCompatActivity() {
    // Declare UI components and variables
    private lateinit var etDate: EditText
    private lateinit var etTeacher: EditText
    private lateinit var etComments: EditText
    private lateinit var btnSetDate: Button
    private lateinit var btnSubmit: Button
    private lateinit var btnDelete: Button
    private var courseId: Long = -1 // Course ID passed from intent
    private var instanceId: Long = -1 // Instance ID for updates
    private lateinit var courseDay: String // Day of the course for date validation
    private lateinit var btnBack: ImageButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_instance)

        // Initialize UI components
        etDate = findViewById(R.id.etDate)
        etTeacher = findViewById(R.id.etTeacher)
        etComments = findViewById(R.id.etComments)
        btnSetDate = findViewById(R.id.btnSetDate)
        btnSubmit = findViewById(R.id.btnSubmit)
        btnDelete = findViewById(R.id.btnDelete)
        btnBack = findViewById(R.id.btnBack)

        // Set back button to close the activity
        btnBack.setOnClickListener {
            finish()
        }

        // Get course ID from intent and validate
        courseId = intent.getLongExtra("course_id", -1)
        if (courseId == -1L) {
            Toast.makeText(this, "Invalid course", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Initialize database helper and fetch course details
        val dbHelper = DatabaseHelper(this)
        val course = dbHelper.getCourseById(courseId)
        if (course == null) {
            Toast.makeText(this, "Course not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        courseDay = course.day // Store course day for date validation

        // Show date picker dialog when Set Date button is clicked
        btnSetDate.setOnClickListener {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)
            // Set selected date in EditText
            DatePickerDialog(this, { _, y, m, d ->
                val date = String.format("%04d-%02d-%02d", y, m + 1, d)
                etDate.setText(date)
            }, year, month, day).show()
        }

        // Check if editing an existing instance
        instanceId = intent.getLongExtra("instance_id", -1)
        if (instanceId != -1L) {
            // Update mode: populate fields and show Delete button
            btnSubmit.text = "Update"
            btnDelete.visibility = android.view.View.VISIBLE
            etDate.setText(intent.getStringExtra("date"))
            etTeacher.setText(intent.getStringExtra("teacher"))
            etComments.setText(intent.getStringExtra("comments"))
        }

        // Handle Submit button to save or update instance
        btnSubmit.setOnClickListener {
            if (validateInputs()) {
                // Create instance object with entered data
                val instance = Instance(
                    id = if (instanceId != -1L) instanceId else 0,
                    courseId = courseId,
                    date = etDate.text.toString(),
                    teacher = etTeacher.text.toString(),
                    comments = etComments.text.toString()
                )
                if (instanceId != -1L) {
                    // Update existing instance in database
                    dbHelper.updateInstance(instance)
                    Toast.makeText(this, "Instance updated", Toast.LENGTH_SHORT).show()
                } else {
                    // Insert new instance
                    dbHelper.insertInstance(instance)
                    Toast.makeText(this, "Instance added", Toast.LENGTH_SHORT).show()
                }
                finish() // Close activity after saving
            }
        }

        // Handle Delete button to remove instance
        btnDelete.setOnClickListener {
            if (instanceId != -1L) {
                val rowsDeleted = dbHelper.deleteInstance(instanceId)
                if (rowsDeleted > 0) {
                    Toast.makeText(this, "Instance deleted", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    Toast.makeText(this, "Failed to delete instance", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Validate inputs, including date matching course day
    private fun validateInputs(): Boolean {
        var isValid = true
        val date = etDate.text.toString()
        // Check if date is empty
        if (date.isEmpty()) {
            etDate.error = "Date is required"
            isValid = false
        } else {
            val parts = date.split("-")
            if (parts.size == 3) {
                try {
                    // Parse date and check if it matches course day
                    val calendar = Calendar.getInstance()
                    calendar.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
                    val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)

                    // Fixed: Calendar.DAY_OF_WEEK returns 1=Sunday, 2=Monday, etc.
                    // Array index 0=Sunday, 1=Monday, etc.
                    val dayNames = arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
                    val selectedDay = dayNames[dayOfWeek - 1]

                    if (selectedDay != courseDay) {
                        etDate.error = "Date must be a $courseDay"
                        isValid = false
                    }
                } catch (e: Exception) {
                    etDate.error = "Invalid date format"
                    isValid = false
                }
            } else {
                etDate.error = "Invalid date format"
                isValid = false
            }
        }

        // Check if teacher is empty
        if (etTeacher.text.toString().trim().isEmpty()) {
            etTeacher.error = "Teacher is required"
            isValid = false
        }
        return isValid
    }
}