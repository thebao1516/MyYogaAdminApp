package com.example.myyogaadmin

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ListView
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

// Activity for searching class instances by teacher, date, or day
class SearchActivity : AppCompatActivity() {

    private lateinit var etTeacher: EditText
    private lateinit var etDate: EditText
    private lateinit var spinnerDay: Spinner
    private lateinit var btnSearch: Button
    private lateinit var btnSetDate: Button
    private lateinit var listViewResults: ListView
    private lateinit var dbHelper: DatabaseHelper
    private var results: List<Pair<Instance, Course>> = emptyList() // Search results

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search)

        // Initialize UI components
        etTeacher = findViewById(R.id.etTeacher)
        etDate = findViewById(R.id.etDate)
        spinnerDay = findViewById(R.id.spinnerDay)
        btnSearch = findViewById(R.id.btnSearch)
        btnSetDate = findViewById(R.id.btnSetDate)
        listViewResults = findViewById(R.id.listViewResults)
        dbHelper = DatabaseHelper(this)

        // Initialize back button
        val btnBack: ImageButton = findViewById(R.id.btnBack)
        btnBack.setOnClickListener {
            finish()
        }

        // Setup day spinner with "Any" option
        val days = arrayOf("Any", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        spinnerDay.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, days)

        // Show date picker for date input
        btnSetDate.setOnClickListener {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)
            DatePickerDialog(this, { _, y, m, d ->
                val date = String.format("%04d-%02d-%02d", y, m + 1, d)
                etDate.setText(date)
            }, year, month, day).show()
        }

        // Perform search on button click
        btnSearch.setOnClickListener {
            performSearch()
        }

        // Navigate to course details on result click
        listViewResults.setOnItemClickListener { _, _, position, _ ->
            val (instance, course) = results.getOrNull(position) ?: return@setOnItemClickListener
            val intent = Intent(this, CourseDetailsActivity::class.java).apply {
                putExtra("course_id", course.id)
                putExtra("instance_id", instance.id)
                putExtra("instance_date", instance.date)
                putExtra("instance_teacher", instance.teacher)
                putExtra("instance_comments", instance.comments)
            }
            startActivity(intent)
        }
    }

    // Execute search query based on user inputs
    private fun performSearch() {
        val teacher = etTeacher.text.toString().trim()
        val date = etDate.text.toString().trim()
        val day = spinnerDay.selectedItem.toString()

        // Build dynamic SQL query
        val selection = StringBuilder()
        val selectionArgs = mutableListOf<String>()

        if (teacher.isNotEmpty()) {
            selection.append("i.teacher LIKE ?")
            selectionArgs.add("%$teacher%")
        }
        if (date.isNotEmpty()) {
            if (selection.isNotEmpty()) selection.append(" AND ")
            selection.append("i.date = ?")
            selectionArgs.add(date)
        }
        if (day != "Any") {
            if (selection.isNotEmpty()) selection.append(" AND ")
            selection.append("c.day = ?")
            selectionArgs.add(day)
        }

        val query = """
            SELECT i.*, c.*
            FROM instances i
            JOIN courses c ON i.course_id = c.id
            ${if (selection.isNotEmpty()) "WHERE $selection" else ""}
        """.trimIndent()

        Log.d("SearchActivity", "Query: $query, Args: $selectionArgs")

        results = mutableListOf()
        val db = dbHelper.readableDatabase
        try {
            // Execute query and parse results
            db.rawQuery(query, selectionArgs.toTypedArray()).use { cursor ->
                while (cursor.moveToNext()) {
                    val instance = Instance(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                        courseId = cursor.getLong(cursor.getColumnIndexOrThrow("course_id")),
                        date = cursor.getString(cursor.getColumnIndexOrThrow("date")) ?: "",
                        teacher = cursor.getString(cursor.getColumnIndexOrThrow("teacher")) ?: "",
                        comments = cursor.getString(cursor.getColumnIndexOrThrow("comments")) ?: ""
                    )
                    val course = Course(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                        day = cursor.getString(cursor.getColumnIndexOrThrow("day")) ?: "",
                        time = cursor.getString(cursor.getColumnIndexOrThrow("time")) ?: "",
                        capacity = cursor.getInt(cursor.getColumnIndexOrThrow("capacity")),
                        duration = cursor.getInt(cursor.getColumnIndexOrThrow("duration")),
                        price = cursor.getDouble(cursor.getColumnIndexOrThrow("price")),
                        type = cursor.getString(cursor.getColumnIndexOrThrow("type")) ?: "",
                        level = cursor.getString(cursor.getColumnIndexOrThrow("level")) ?: "",
                        description = cursor.getString(cursor.getColumnIndexOrThrow("description")) ?: ""
                    )
                    results = results + (instance to course)
                }
            }
            Log.d("SearchActivity", "Found ${results.size} results")
        } catch (e: Exception) {
            Log.e("SearchActivity", "Error searching: ${e.message}")
            Toast.makeText(this, "Search failed", Toast.LENGTH_SHORT).show()
            return
        } finally {
            db.close()
        }

        // Display results in ListView
        listViewResults.adapter = SearchResultAdapter(this, results)
        if (results.isEmpty()) {
            Toast.makeText(this, "No matching classes found", Toast.LENGTH_SHORT).show()
        }
    }
}