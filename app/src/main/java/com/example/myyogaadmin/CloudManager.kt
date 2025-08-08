package com.example.myyogaadmin

import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue

// Singleton class to manage Firebase synchronization for courses and instances
class CloudManager private constructor() {
    companion object {
        @Volatile
        private var instance: CloudManager? = null

        // Get singleton instance of CloudManager
        fun getInstance(): CloudManager =
            instance ?: synchronized(this) {
                instance ?: CloudManager().also { instance = it }
            }
    }

    // Initialize Firebase database reference
    private val firebaseDatabase = try {
        FirebaseDatabase.getInstance()
    } catch (e: Exception) {
        Log.e("CloudManager", "Failed to initialize FirebaseDatabase: ${e.message}")
        throw e
    }
    private val firebaseCourseRef: DatabaseReference = firebaseDatabase.getReference("Course")
    private val firebaseInstanceRef: DatabaseReference = firebaseDatabase.getReference("Instance")
    private val executor: ExecutorService = Executors.newSingleThreadExecutor() // Single-thread executor for sync tasks
    private val syncQueue: LinkedBlockingQueue<SyncTask> = LinkedBlockingQueue() // Queue for offline sync tasks

    init {
        Log.d("CloudManager", "Firebase Database URL:")
        beginSyncProcessor() // Start processing sync tasks
    }

    // Data class to represent a sync task
    data class SyncTask(
        val entityType: String, // "course" or "instance"
        val operation: Operation, // ADD, UPDATE, DELETE
        val entity: Any, // Entity to sync
        val key: String, // Unique key (e.g., course ID)
        val callback: ((Boolean, String?) -> Unit)? = null // Callback for success/failure
    )

    // Enum for sync operations
    enum class Operation {
        ADD,
        UPDATE,
        DELETE
    }

    // Queue a sync task, checking Firebase connection status
    fun queueSyncTask(task: SyncTask) {
        try {
            firebaseDatabase.getReference(".info/connected").addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val connected = snapshot.getValue(Boolean::class.java) ?: false
                    if (connected) {
                        Log.d("CloudManager", "Firebase connected, queuing task ${task.key}")
                    } else {
                        Log.w("CloudManager", "No Firebase connection, queuing task ${task.key} for offline sync")
                    }
                    syncQueue.offer(task) // Add task to queue
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e("CloudManager", "Connection check cancelled: ${error.message}")
                    syncQueue.offer(task) // Queue anyway
                    task.callback?.invoke(false, "Connection check cancelled: ${error.message}")
                }
            })
        } catch (e: Exception) {
            Log.e("CloudManager", "Error checking connection: ${e.message}")
            syncQueue.offer(task) // Queue anyway
            task.callback?.invoke(false, "Failed to check connection: ${e.message}")
        }
    }

    // Start processing sync tasks in the background
    private fun beginSyncProcessor() {
        executor.execute {
            try {
                while (!Thread.currentThread().isInterrupted) {
                    val task = syncQueue.take() // Retrieve next task
                    processTask(task) // Process the task
                }
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                Log.w("CloudManager", "Sync processor interrupted")
            }
        }
    }

    // Process a sync task based on entity type
    private fun processTask(task: SyncTask) {
        try {
            when (task.entityType.lowercase()) {
                "course" -> requestCourseTask(task)
                "instance" -> requestInstanceTask(task)
            }
        } catch (e: Exception) {
            Log.e("CloudManager", "Error processing task ${task.key}: ${e.message}")
            task.callback?.invoke(false, e.message)
        }
    }

    // Handle course sync tasks (add/update/delete)
    private fun requestCourseTask(task: SyncTask) {
        val courseId = task.key
        when (task.operation) {
            Operation.ADD, Operation.UPDATE -> {
                // Add or update course in Firebase
                firebaseCourseRef.child(courseId).setValue(task.entity)
                    .addOnFailureListener { e ->
                        Log.e("CloudManager", "Failed to set course $courseId: ${e.message}")
                        task.callback?.invoke(false, e.message)
                    }
                    .addOnSuccessListener {
                        Log.d("CloudManager", "Course $courseId synced successfully")
                        task.callback?.invoke(true, null)
                    }
            }
            Operation.DELETE -> {
                // Delete associated instances first, then the course
                firebaseInstanceRef.orderByChild("courseId").equalTo(courseId)
                    .addListenerForSingleValueEvent(object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            for (classSnapshot in snapshot.children) {
                                classSnapshot.ref.removeValue() // Remove each instance
                            }
                            // Delete the course
                            firebaseCourseRef.child(courseId).removeValue()
                                .addOnFailureListener { e ->
                                    Log.e("CloudManager", "Failed to delete course $courseId: ${e.message}")
                                    task.callback?.invoke(false, e.message)
                                }
                                .addOnSuccessListener {
                                    Log.d("CloudManager", "Course $courseId deleted successfully")
                                    task.callback?.invoke(true, null)
                                }
                        }

                        override fun onCancelled(error: DatabaseError) {
                            Log.e("CloudManager", "Course deletion cancelled: ${error.message}")
                            task.callback?.invoke(false, error.message)
                        }
                    })
            }
        }
    }

    // Handle instance sync tasks (add/update/delete)
    private fun requestInstanceTask(task: SyncTask) {
        val classInstanceId = task.key
        when (task.operation) {
            Operation.ADD, Operation.UPDATE -> {
                // Add or update instance in Firebase
                firebaseInstanceRef.child(classInstanceId).setValue(task.entity)
                    .addOnFailureListener { e ->
                        Log.e("CloudManager", "Failed to set instance $classInstanceId: ${e.message}")
                        task.callback?.invoke(false, e.message)
                    }
                    .addOnSuccessListener {
                        Log.d("CloudManager", "Instance $classInstanceId synced successfully")
                        task.callback?.invoke(true, null)
                    }
            }
            Operation.DELETE -> {
                // Delete instance from Firebase
                firebaseInstanceRef.child(classInstanceId).removeValue()
                    .addOnFailureListener { e ->
                        Log.e("CloudManager", "Failed to delete instance $classInstanceId: ${e.message}")
                        task.callback?.invoke(false, e.message)
                    }
                    .addOnSuccessListener {
                        Log.d("CloudManager", "Instance $classInstanceId deleted successfully")
                        task.callback?.invoke(true, null)
                    }
            }
        }
    }

    // Shutdown the executor service
    fun shutdown() {
        executor.shutdown()
        Log.d("CloudManager", "Executor shutdown")
    }

    // Test Firebase connection status
    fun testFirebaseConnection() {
        try {
            firebaseDatabase.getReference(".info/connected").addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val connected = snapshot.getValue(Boolean::class.java) ?: false
                    if (connected) {
                        Log.d("CloudManager", "Firebase is connected!")
                    } else {
                        Log.w("CloudManager", "Firebase is NOT connected!")
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.e("CloudManager", "Firebase connection error: ${error.message}")
                }
            })
        } catch (e: Exception) {
            Log.e("CloudManager", "Error testing Firebase connection: ${e.message}")
        }
    }
}