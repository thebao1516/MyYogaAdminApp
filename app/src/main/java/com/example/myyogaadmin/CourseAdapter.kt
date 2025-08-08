package com.example.myyogaadmin

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView

// Custom adapter to display courses in a ListView
class CourseAdapter(context: Context, courses: List<Course>) :
    ArrayAdapter<Course>(context, 0, courses) {

    // Create view for each course item in the ListView
    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val course = getItem(position) ?: return convertView ?: View(context) // Handle null course
        // Inflate or reuse view
        val view = convertView ?: LayoutInflater.from(context)
            .inflate(android.R.layout.simple_list_item_1, parent, false)
        // Set course details in TextView
        val textView = view.findViewById<TextView>(android.R.id.text1)
        textView.text = "${course.day} - ${course.time} - ${course.type} (${course.level})"
        return view
    }
}