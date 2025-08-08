package com.example.myyogaadmin

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView

// Custom adapter to display instances in a ListView
class InstanceAdapter(context: Context, instances: List<Instance>) :
    ArrayAdapter<Instance>(context, 0, instances) {

    // Create view for each instance item
    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val instance = getItem(position) ?: return convertView ?: View(context) // Handle null instance
        // Inflate or reuse view
        val view = convertView ?: LayoutInflater.from(context)
            .inflate(android.R.layout.simple_list_item_1, parent, false)
        // Set instance details in TextView
        val textView = view.findViewById<TextView>(android.R.id.text1)
        textView.text = "${instance.date} - ${instance.teacher}"
        return view
    }
}