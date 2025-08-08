package com.example.myyogaadmin

import android.content.Intent
import android.net.ConnectivityManager
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.android.volley.Request
import com.android.volley.toolbox.JsonObjectRequest
import com.android.volley.toolbox.Volley
import org.json.JSONArray
import org.json.JSONObject

// Main entry point of the app with navigation and cloud upload
class MainActivity : AppCompatActivity() {

    private lateinit var dbHelper: DatabaseHelper
    private val token = "your_auth_token_here" // Placeholder for Firebase auth token
    private val baseUrl = "https://console.firebase.google.com/project/myyogaadmin/database/myyogaadmin-default-rtdb/data/~2F?utm_source=studio" // Incorrect URL, should be Firebase REST API endpoint

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Initialize database helper
        dbHelper = DatabaseHelper(this)

        // Navigate to ViewCoursesActivity
        findViewById<Button>(R.id.btnViewCourses).setOnClickListener {
            startActivity(Intent(this, ViewCoursesActivity::class.java))
        }

        // Navigate to SearchActivity
        findViewById<Button>(R.id.btnSearch).setOnClickListener {
            startActivity(Intent(this, SearchActivity::class.java))
        }

        // Upload data to cloud if network is available
        findViewById<Button>(R.id.btnUpload).setOnClickListener {
            if (isNetworkAvailable()) {
                uploadData()
            } else {
                Toast.makeText(this, "No network connection", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Check network connectivity
    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = connectivityManager.activeNetworkInfo
        return activeNetwork?.isConnected == true
    }

    // Upload courses and instances to Firebase via Volley
    private fun uploadData() {
        val courses = dbHelper.getAllCourses()
        val instances = dbHelper.getAllInstances()

        val coursesJson = coursesToJson(courses)
        val instancesJson = instancesToJson(instances)

        val queue = Volley.newRequestQueue(this)

        // Upload courses
        val coursesRequest = object : JsonObjectRequest(
            Method.POST, "${baseUrl}courses", coursesJson,
            { response ->
                Toast.makeText(this, "Courses uploaded successfully", Toast.LENGTH_SHORT).show()
            },
            { error ->
                Toast.makeText(this, "Failed to upload courses: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> {
                val headers = HashMap<String, String>()
                headers["Authorization"] = "Bearer $token"
                return headers
            }
        }
        queue.add(coursesRequest)

        // Upload instances
        val instancesRequest = object : JsonObjectRequest(
            Method.POST, "${baseUrl}instances", instancesJson,
            { response ->
                Toast.makeText(this, "Instances uploaded successfully", Toast.LENGTH_SHORT).show()
            },
            { error ->
                Toast.makeText(this, "Failed to upload instances: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        ) {
            override fun getHeaders(): MutableMap<String, String> {
                val headers = HashMap<String, String>()
                headers["Authorization"] = "Bearer $token"
                return headers
            }
        }
        queue.add(instancesRequest)
    }

    // Convert courses to JSON for upload
    private fun coursesToJson(courses: List<Course>): JSONObject {
        val json = JSONObject()
        val array = JSONArray()
        for (course in courses) {
            val courseJson = JSONObject().apply {
                put("id", course.id)
                put("day", course.day)
                put("time", course.time)
                put("capacity", course.capacity)
                put("duration", course.duration)
                put("price", course.price)
                put("type", course.type)
                put("level", course.level)
                put("description", course.description)
            }
            array.put(courseJson)
        }
        json.put("courses", array)
        return json
    }

    // Convert instances to JSON
    private fun instancesToJson(instances: List<Instance>): JSONObject {
        val json = JSONObject()
        val array = JSONArray()
        for (instance in instances) {
            val instanceJson = JSONObject().apply {
                put("id", instance.id)
                put("courseId", instance.courseId)
                put("date", instance.date)
                put("teacher", instance.teacher)
                put("comments", instance.comments)
            }
            array.put(instanceJson)
        }
        json.put("instances", array)
        return json
    }
}