package com.example.myyogaadmin

import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

// Activity for adding a new yoga course with input fields and validation
class AddCourseActivity : AppCompatActivity() {

    // Declare UI components as lateinit to initialize in onCreate
    private lateinit var spinnerDay: Spinner
    private lateinit var spinnerType: Spinner
    private lateinit var spinnerLevel: Spinner
    private lateinit var etTime: EditText
    private lateinit var etCapacity: EditText
    private lateinit var etDuration: EditText
    private lateinit var etPrice: EditText
    private lateinit var etDescription: EditText
    private lateinit var btnSetTime: Button
    private lateinit var btnSubmit: Button
    private lateinit var btnBack: ImageButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_course)

        // Initialize UI components by finding views from layout
        spinnerDay = findViewById(R.id.spinnerDay)
        spinnerType = findViewById(R.id.spinnerType)
        spinnerLevel = findViewById(R.id.spinnerLevel)
        etTime = findViewById(R.id.etTime)
        etCapacity = findViewById(R.id.etCapacity)
        etDuration = findViewById(R.id.etDuration)
        etPrice = findViewById(R.id.etPrice)
        etDescription = findViewById(R.id.etDescription)
        btnSetTime = findViewById(R.id.btnSetTime)
        btnSubmit = findViewById(R.id.btnSubmit)
        btnBack = findViewById(R.id.btnBack)

        // Set back button to close the activity and return to previous screen
        btnBack.setOnClickListener {
            finish()
        }

        // Show time picker dialog when Set Time button is clicked
        btnSetTime.setOnClickListener {
            val calendar = Calendar.getInstance()
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            val minute = calendar.get(Calendar.MINUTE)
            // Display 24-hour time picker and set selected time in EditText
            TimePickerDialog(this, { _, hourOfDay, minute ->
                val time = String.format("%02d:%02d", hourOfDay, minute)
                etTime.setText(time)
            }, hour, minute, true).show()
        }

        // Handle Submit button to validate inputs and pass data to ConfirmCourseActivity
        btnSubmit.setOnClickListener {
            if (validateInputs()) {
                // Create intent to pass course details to confirmation screen
                val intent = Intent(this, ConfirmCourseActivity::class.java).apply {
                    putExtra("day", spinnerDay.selectedItem.toString())
                    putExtra("time", etTime.text.toString())
                    putExtra("capacity", etCapacity.text.toString())
                    putExtra("duration", etDuration.text.toString())
                    putExtra("price", etPrice.text.toString())
                    putExtra("type", spinnerType.selectedItem.toString())
                    putExtra("level", spinnerLevel.selectedItem.toString())
                    putExtra("description", etDescription.text.toString())
                }
                startActivity(intent)
            }
        }
    }

    // Utility function to find the index of a value in a Spinner
    private fun getIndex(spinner: Spinner, value: String): Int {
        for (i in 0 until spinner.count) {
            if (spinner.getItemAtPosition(i).toString().equals(value, ignoreCase = true)) return i
        }
        return 0 // Return 0 if value not found
    }

    // Validate user inputs to ensure required fields are filled
    private fun validateInputs(): Boolean {
        var isValid = true
        // Check if time is empty and set error message if so
        if (etTime.text.toString().trim().isEmpty()) {
            etTime.error = "Time is required"
            isValid = false
        } else etTime.error = null

        // Check if capacity is empty
        if (etCapacity.text.toString().trim().isEmpty()) {
            etCapacity.error = "Capacity is required"
            isValid = false
        } else etCapacity.error = null

        // Check if duration is empty
        if (etDuration.text.toString().trim().isEmpty()) {
            etDuration.error = "Duration is required"
            isValid = false
        } else etDuration.error = null

        // Check if price is empty
        if (etPrice.text.toString().trim().isEmpty()) {
            etPrice.error = "Price is required"
            isValid = false
        } else etPrice.error = null
        return isValid
    }
}