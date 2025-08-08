package com.example.myyogaadmin

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.ListView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

// Activity to list and manage instances for a specific course
class CourseInstancesActivity : AppCompatActivity() {
    private lateinit var listView: ListView
    private lateinit var btnAddInstance: Button
    private lateinit var dbHelper: DatabaseHelper
    private var instances: List<Instance> = emptyList() // List of instances for the course
    private var courseId: Long = -1 // Course ID from intent

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_course_instances)

        // Initialize back button
        val btnBack: ImageButton = findViewById(R.id.btnBack)
        btnBack.setOnClickListener {
            finish()
        }

        // Validate course ID
        courseId = intent.getLongExtra("course_id", -1)
        if (courseId == -1L) {
            Toast.makeText(this, "Invalid course", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Initialize UI components and database helper
        listView = findViewById(R.id.listViewInstances)
        btnAddInstance = findViewById(R.id.btnAddInstance)
        dbHelper = DatabaseHelper(this)

        // Navigate to AddInstanceActivity to create a new instance
        btnAddInstance.setOnClickListener {
            val intent = Intent(this, AddInstanceActivity::class.java).apply {
                putExtra("course_id", courseId)
            }
            startActivity(intent)
        }

        // Handle click on instance to edit
        listView.setOnItemClickListener { _, _, position, _ ->
            val instance = instances.getOrNull(position) ?: return@setOnItemClickListener
            val intent = Intent(this, AddInstanceActivity::class.java).apply {
                putExtra("instance_id", instance.id)
                putExtra("course_id", instance.courseId)
                putExtra("date", instance.date)
                putExtra("teacher", instance.teacher)
                putExtra("comments", instance.comments)
            }
            startActivity(intent)
        }

        // Handle long click to delete instance
        listView.setOnItemLongClickListener { _, _, position, _ ->
            val instance = instances.getOrNull(position) ?: return@setOnItemLongClickListener false
            dbHelper.deleteInstance(instance.id)
            loadInstances() // Refresh list
            Toast.makeText(this, "Instance deleted", Toast.LENGTH_SHORT).show()
            true
        }

        loadInstances() // Load initial list of instances
    }

    // Reload instances when activity resumes
    override fun onResume() {
        super.onResume()
        loadInstances()
    }

    // Load instances for the course and update ListView
    private fun loadInstances() {
        instances = dbHelper.getInstancesForCourse(courseId)
        listView.adapter = InstanceAdapter(this, instances)
        if (instances.isEmpty()) {
            Toast.makeText(this, "No instances found", Toast.LENGTH_SHORT).show()
        }
    }
}