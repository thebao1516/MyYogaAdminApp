package com.example.myyogaadmin

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.ListView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

// Activity to display a list of all courses and provide options to add or reset the database
class ViewCoursesActivity : AppCompatActivity() {

    // Declare UI components and database helper as lateinit to initialize in onCreate
    private lateinit var listView: ListView
    private lateinit var btnAddCourse: Button
    private lateinit var btnReset: Button
    private lateinit var dbHelper: DatabaseHelper
    // List to store courses retrieved from the database
    private var courses: List<Course> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Set the layout for the activity
        setContentView(R.layout.activity_view_courses)

        // Initialize back button to close the activity and return to previous screen
        val btnBack: ImageButton = findViewById(R.id.btnBack)
        btnBack.setOnClickListener {
            finish()
        }

        // Initialize UI components by finding views from the layout
        listView = findViewById(R.id.listViewCourses)
        btnAddCourse = findViewById(R.id.btnAddCourse)
        btnReset = findViewById(R.id.btnReset)
        // Initialize database helper for SQLite operations
        dbHelper = DatabaseHelper(this)

        // Set click listener for Add Course button to navigate to AddCourseActivity
        btnAddCourse.setOnClickListener {
            val intent = Intent(this, AddCourseActivity::class.java)
            startActivity(intent)
        }

        // Set click listener for Reset button to delete all courses and instances
        btnReset.setOnClickListener {
            // Delete all data from the database
            dbHelper.deleteAllCourses()
            // Reload the course list to reflect changes
            loadCourses()
            // Show confirmation to user
            Toast.makeText(this, "Database reset", Toast.LENGTH_SHORT).show()
        }

        // Set item click listener for ListView to navigate to CourseDetailsActivity
        listView.setOnItemClickListener { _, _, position, _ ->
            // Get the selected course, or return if null
            val course = courses.getOrNull(position) ?: return@setOnItemClickListener
            // Create intent to pass course ID to details screen
            val intent = Intent(this, CourseDetailsActivity::class.java).apply {
                putExtra("course_id", course.id)
            }
            startActivity(intent)
        }

        // Load initial list of courses
        loadCourses()
    }

    // Reload courses when the activity resumes (e.g., after adding a course)
    override fun onResume() {
        super.onResume()
        loadCourses()
    }

    // Load courses from the database and update the ListView
    private fun loadCourses() {
        // Retrieve all courses from SQLite
        courses = dbHelper.getAllCourses()
        // Set ListView adapter to display courses
        listView.adapter = CourseAdapter(this, courses)
        // Show a message if no courses are found
        if (courses.isEmpty()) {
            Toast.makeText(this, "No courses found", Toast.LENGTH_SHORT).show()
        }
    }
}