package com.example.myyogaadmin

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView

// Custom adapter to display search results (instance and course pairs)
class SearchResultAdapter(context: Context, results: List<Pair<Instance, Course>>) :
    ArrayAdapter<Pair<Instance, Course>>(context, 0, results) {

    // Create view for each search result
    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val (instance, course) = getItem(position) ?: return convertView ?: View(context) // Handle null result
        // Inflate or reuse view
        val view = convertView ?: LayoutInflater.from(context)
            .inflate(android.R.layout.simple_list_item_1, parent, false)
        // Set result details in TextView
        val textView = view.findViewById<TextView>(android.R.id.text1)
        textView.text = "${instance.date} - ${instance.teacher} - ${course.type} (${course.level})"
        return view
    }
}