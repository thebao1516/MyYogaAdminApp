package com.example.myyogaadmin

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log

// SQLite database helper for managing courses and instances
class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {
    val cloudManager: CloudManager = CloudManager.getInstance() // Firebase sync manager

    companion object {
        private const val DATABASE_NAME = "yoga_courses.db"
        private const val DATABASE_VERSION = 4
        private const val TABLE_COURSES = "courses"
        private const val TABLE_INSTANCES = "instances"
        private const val COLUMN_ID = "id"
        private const val COLUMN_DAY = "day"
        private const val COLUMN_TIME = "time"
        private const val COLUMN_CAPACITY = "capacity"
        private const val COLUMN_DURATION = "duration"
        private const val COLUMN_PRICE = "price"
        private const val COLUMN_TYPE = "type"
        private const val COLUMN_LEVEL = "level"
        private const val COLUMN_DESCRIPTION = "description"
        private const val COLUMN_COURSE_ID = "course_id"
        private const val COLUMN_DATE = "date"
        private const val COLUMN_TEACHER = "teacher"
        private const val COLUMN_COMMENTS = "comments"
        private const val COLUMN_SYNCED = "synced"
    }

    // SQL to create courses table
    private val CREATE_COURSE_TABLE = """
    CREATE TABLE $TABLE_COURSES (
        $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
        $COLUMN_DAY TEXT NOT NULL,
        $COLUMN_TIME TEXT NOT NULL,
        $COLUMN_CAPACITY INTEGER NOT NULL,
        $COLUMN_DURATION INTEGER NOT NULL,
        $COLUMN_PRICE REAL NOT NULL,
        $COLUMN_TYPE TEXT NOT NULL,
        $COLUMN_LEVEL TEXT NOT NULL,
        $COLUMN_DESCRIPTION TEXT,
        $COLUMN_SYNCED INTEGER DEFAULT 0
    )
"""

    // SQL to create instances table
    private val CREATE_INSTANCE_TABLE = """
                CREATE TABLE $TABLE_INSTANCES (
                    $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                    $COLUMN_COURSE_ID INTEGER NOT NULL,
                    $COLUMN_DATE TEXT NOT NULL,
                    $COLUMN_TEACHER TEXT NOT NULL,
                    $COLUMN_COMMENTS TEXT,
                    FOREIGN KEY($COLUMN_COURSE_ID) REFERENCES $TABLE_COURSES($COLUMN_ID)
                )
            """

    // Create database tables
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(CREATE_COURSE_TABLE)
        db.execSQL(CREATE_INSTANCE_TABLE)
    }

    // Upgrade database by dropping and recreating tables
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        try {
            db.execSQL("DROP TABLE IF EXISTS $TABLE_INSTANCES")
            db.execSQL("DROP TABLE IF EXISTS $TABLE_COURSES")
            onCreate(db)
        } catch (e: SQLiteException) {
            Log.e("DatabaseHelper", "Error upgrading database: ${e.message}")
        }
    }

    // Insert a new course into SQLite and queue for Firebase sync
    fun insertCourse(course: Course): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_DAY, course.day)
            put(COLUMN_TIME, course.time)
            put(COLUMN_CAPACITY, course.capacity)
            put(COLUMN_DURATION, course.duration)
            put(COLUMN_PRICE, course.price)
            put(COLUMN_TYPE, course.type)
            put(COLUMN_LEVEL, course.level)
            put(COLUMN_DESCRIPTION, course.description)
            put(COLUMN_SYNCED, 0) // Mark as not synced
        }

        return try {
            val newRowId = db.insert(TABLE_COURSES, null, values)
            if (newRowId == -1L) {
                Log.e("DatabaseHelper", "Failed to insert course into SQLite")
                return -1L
            }

            val updatedCourse = course.copy(id = newRowId)

            // Queue course for Firebase sync
            cloudManager.queueSyncTask(
                CloudManager.SyncTask(
                    entityType = "course",
                    operation = CloudManager.Operation.ADD,
                    entity = updatedCourse,
                    key = newRowId.toString(),
                    callback = { success, error ->
                        if (success) {
                            Log.d("DatabaseHelper", "Course synced to Firebase successfully")
                            try {
                                val updateValues = ContentValues().apply {
                                    put(COLUMN_SYNCED, 1)
                                }
                                writableDatabase.update(
                                    TABLE_COURSES,
                                    updateValues,
                                    "$COLUMN_ID = ?",
                                    arrayOf(newRowId.toString())
                                )
                            } catch (e: SQLiteException) {
                                Log.e("DatabaseHelper", "Error updating synced status: ${e.message}")
                            }
                        } else {
                            Log.e("DatabaseHelper", "Failed to sync course to Firebase: $error")
                        }
                    }
                )
            )
            newRowId
        } catch (e: SQLiteException) {
            Log.e("DatabaseHelper", "Error inserting course: ${e.message}")
            -1L
        }
    }

    // Delete a course and its instances
    fun deleteCourse(id: Long): Int {
        val db = writableDatabase
        return try {
            db.beginTransaction()
            try {
                // Get instance IDs for Firebase deletion
                val instanceIds = mutableListOf<Long>()
                val instanceCursor = db.query(
                    TABLE_INSTANCES,
                    arrayOf(COLUMN_ID),
                    "$COLUMN_COURSE_ID = ?",
                    arrayOf(id.toString()),
                    null,
                    null,
                    null
                )
                while (instanceCursor.moveToNext()) {
                    instanceIds.add(instanceCursor.getLong(instanceCursor.getColumnIndexOrThrow(COLUMN_ID)))
                }
                instanceCursor.close()

                // Delete instances
                val instancesDeleted = db.delete(
                    TABLE_INSTANCES,
                    "$COLUMN_COURSE_ID = ?",
                    arrayOf(id.toString())
                )
                // Delete course
                val rowsDeleted = db.delete(
                    TABLE_COURSES,
                    "$COLUMN_ID = ?",
                    arrayOf(id.toString())
                )
                if (rowsDeleted > 0) {
                    // Queue course deletion for Firebase
                    cloudManager.queueSyncTask(
                        CloudManager.SyncTask(
                            entityType = "course",
                            operation = CloudManager.Operation.DELETE,
                            entity = id,
                            key = id.toString(),
                            callback = { success, error ->
                                if (success) {
                                    Log.d("DatabaseHelper", "Course $id deleted from Firebase successfully")
                                } else {
                                    Log.e("DatabaseHelper", "Failed to delete course $id from Firebase: $error")
                                }
                            }
                        )
                    )
                    // Queue instance deletions
                    instanceIds.forEach { instanceId ->
                        cloudManager.queueSyncTask(
                            CloudManager.SyncTask(
                                entityType = "instance",
                                operation = CloudManager.Operation.DELETE,
                                entity = instanceId,
                                key = instanceId.toString(),
                                callback = { success, error ->
                                    if (success) {
                                        Log.d("DatabaseHelper", "Instance $instanceId deleted from Firebase")
                                    } else {
                                        Log.e("DatabaseHelper", "Failed to delete instance $instanceId from Firebase: $error")
                                    }
                                }
                            )
                        )
                    }
                    Log.d("DatabaseHelper", "Course $id and $instancesDeleted instances deleted from SQLite")
                } else {
                    Log.w("DatabaseHelper", "Course $id not found in SQLite")
                }
                db.setTransactionSuccessful()
                rowsDeleted
            } finally {
                db.endTransaction()
            }
        } catch (e: SQLiteException) {
            Log.e("DatabaseHelper", "Error deleting course $id: ${e.message}")
            0
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Unexpected error deleting course $id: ${e.message}")
            0
        } finally {
            db.close()
        }
    }

    // Retrieve all courses
    fun getAllCourses(): List<Course> {
        val courses = mutableListOf<Course>()
        val db = readableDatabase
        val cursor = try {
            db.query(TABLE_COURSES, null, null, null, null, null, null)
        } catch (e: SQLiteException) {
            Log.e("DatabaseHelper", "Error querying courses: ${e.message}")
            return emptyList()
        }
        try {
            while (cursor.moveToNext()) {
                val course = Course(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID)),
                    day = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_DAY)) ?: "",
                    time = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_TIME)) ?: "",
                    capacity = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_CAPACITY)),
                    duration = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_DURATION)),
                    price = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_PRICE)),
                    type = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_TYPE)) ?: "",
                    level = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_LEVEL)) ?: "",
                    description = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_DESCRIPTION)) ?: ""
                )
                courses.add(course)
            }
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Error parsing courses: ${e.message}")
        } finally {
            cursor.close()
            db.close()
        }
        return courses
    }

    // Retrieve a course by ID
    fun getCourseById(id: Long): Course? {
        val db = readableDatabase
        val cursor = try {
            db.query(
                TABLE_COURSES,
                null,
                "$COLUMN_ID = ?",
                arrayOf(id.toString()),
                null,
                null,
                null
            )
        } catch (e: SQLiteException) {
            Log.e("DatabaseHelper", "Error querying course by ID: ${e.message}")
            return null
        }
        return try {
            if (cursor.moveToFirst()) {
                Course(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID)),
                    day = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_DAY)) ?: "",
                    time = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_TIME)) ?: "",
                    capacity = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_CAPACITY)),
                    duration = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_DURATION)),
                    price = cursor.getDouble(cursor.getColumnIndexOrThrow(COLUMN_PRICE)),
                    type = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_TYPE)) ?: "",
                    level = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_LEVEL)) ?: "",
                    description = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_DESCRIPTION)) ?: ""
                )
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Error parsing course: ${e.message}")
            null
        } finally {
            cursor.close()
            db.close()
        }
    }

    // Update a course
    fun updateCourse(course: Course): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_DAY, course.day)
            put(COLUMN_TIME, course.time)
            put(COLUMN_CAPACITY, course.capacity)
            put(COLUMN_DURATION, course.duration)
            put(COLUMN_PRICE, course.price)
            put(COLUMN_TYPE, course.type)
            put(COLUMN_LEVEL, course.level)
            put(COLUMN_DESCRIPTION, course.description)
        }
        return try {
            db.beginTransaction()
            try {
                val rowsUpdated = db.update(
                    TABLE_COURSES,
                    values,
                    "$COLUMN_ID = ?",
                    arrayOf(course.id.toString())
                )
                if (rowsUpdated > 0) {
                    // Queue update for Firebase
                    cloudManager.queueSyncTask(
                        CloudManager.SyncTask(
                            entityType = "course",
                            operation = CloudManager.Operation.UPDATE,
                            entity = course,
                            key = course.id.toString(),
                            callback = { success, error ->
                                if (success) {
                                    Log.d("DatabaseHelper", "Course ${course.id} updated in Firebase")
                                } else {
                                    Log.e("DatabaseHelper", "Failed to update course ${course.id} in Firebase: $error")
                                }
                            }
                        )
                    )
                    Log.d("DatabaseHelper", "Course ${course.id} updated in SQLite")
                } else {
                    Log.w("DatabaseHelper", "Course ${course.id} not found in SQLite")
                }
                db.setTransactionSuccessful()
                rowsUpdated
            } finally {
                db.endTransaction()
            }
        } catch (e: SQLiteException) {
            Log.e("DatabaseHelper", "Error updating course ${course.id} in SQLite: ${e.message}")
            0
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Unexpected error updating course ${course.id}: ${e.message}")
            0
        } finally {
            db.close()
        }
    }

    // Delete all courses and instances
    fun deleteAllCourses() {
        val db = writableDatabase
        try {
            // Get course IDs for Firebase deletion
            val courseIds = mutableListOf<Long>()
            val courseCursor = db.query(TABLE_COURSES, arrayOf(COLUMN_ID), null, null, null, null, null)
            while (courseCursor.moveToNext()) {
                courseIds.add(courseCursor.getLong(courseCursor.getColumnIndexOrThrow(COLUMN_ID)))
            }
            courseCursor.close()

            // Get instance IDs
            val instanceIds = mutableListOf<Long>()
            val instanceCursor = db.query(TABLE_INSTANCES, arrayOf(COLUMN_ID), null, null, null, null, null)
            while (instanceCursor.moveToNext()) {
                instanceIds.add(instanceCursor.getLong(instanceCursor.getColumnIndexOrThrow(COLUMN_ID)))
            }
            instanceCursor.close()

            // Delete all data
            db.beginTransaction()
            try {
                db.execSQL("DELETE FROM $TABLE_INSTANCES")
                db.execSQL("DELETE FROM $TABLE_COURSES")
                db.setTransactionSuccessful()
                Log.d("DatabaseHelper", "All courses and instances deleted from SQLite")
            } finally {
                db.endTransaction()
            }

            // Queue course deletions for Firebase
            courseIds.forEach { courseId ->
                cloudManager.queueSyncTask(
                    CloudManager.SyncTask(
                        entityType = "course",
                        operation = CloudManager.Operation.DELETE,
                        entity = courseId,
                        key = courseId.toString(),
                        callback = { success, error ->
                            if (success) {
                                Log.d("DatabaseHelper", "Course $courseId deleted from Firebase")
                            } else {
                                Log.e("DatabaseHelper", "Failed to delete course $courseId from Firebase: $error")
                            }
                        }
                    )
                )
            }

            // Queue instance deletions
            instanceIds.forEach { instanceId ->
                cloudManager.queueSyncTask(
                    CloudManager.SyncTask(
                        entityType = "instance",
                        operation = CloudManager.Operation.DELETE,
                        entity = instanceId,
                        key = instanceId.toString(),
                        callback = { success, error ->
                            if (success) {
                                Log.d("DatabaseHelper", "Instance $instanceId deleted from Firebase")
                            } else {
                                Log.e("DatabaseHelper", "Failed to delete instance $instanceId from Firebase: $error")
                            }
                        }
                    )
                )
            }
        } catch (e: SQLiteException) {
            Log.e("DatabaseHelper", "Error resetting database: ${e.message}")
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Unexpected error while deleting all courses: ${e.message}")
        } finally {
            db.close()
        }
    }

    // Insert a new instance
    fun insertInstance(instance: Instance): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_COURSE_ID, instance.courseId)
            put(COLUMN_DATE, instance.date)
            put(COLUMN_TEACHER, instance.teacher)
            put(COLUMN_COMMENTS, instance.comments)
        }
        return try {
            db.beginTransaction()
            try {
                val newRowId = db.insert(TABLE_INSTANCES, null, values)
                if (newRowId != -1L) {
                    // Queue instance for Firebase sync
                    cloudManager.queueSyncTask(
                        CloudManager.SyncTask(
                            entityType = "instance",
                            operation = CloudManager.Operation.ADD,
                            entity = instance.copy(id = newRowId),
                            key = newRowId.toString(),
                            callback = { success, error ->
                                if (success) {
                                    Log.d("DatabaseHelper", "Instance $newRowId inserted into Firebase")
                                } else {
                                    Log.e("DatabaseHelper", "Failed to insert instance $newRowId into Firebase: $error")
                                }
                            }
                        )
                    )
                    Log.d("DatabaseHelper", "Instance $newRowId inserted into SQLite")
                } else {
                    Log.w("DatabaseHelper", "Failed to insert instance into SQLite")
                }
                db.setTransactionSuccessful()
                newRowId
            } finally {
                db.endTransaction()
            }
        } catch (e: SQLiteException) {
            Log.e("DatabaseHelper", "Error inserting instance into SQLite: ${e.message}")
            -1
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Unexpected error inserting instance: ${e.message}")
            -1
        } finally {
            db.close()
        }
    }

    // Retrieve instances for a course
    fun getInstancesForCourse(courseId: Long): List<Instance> {
        val instances = mutableListOf<Instance>()
        val db = readableDatabase
        val cursor = try {
            db.query(
                TABLE_INSTANCES,
                null,
                "$COLUMN_COURSE_ID = ?",
                arrayOf(courseId.toString()),
                null,
                null,
                null
            )
        } catch (e: SQLiteException) {
            Log.e("DatabaseHelper", "Error querying instances: ${e.message}")
            return emptyList()
        }
        try {
            while (cursor.moveToNext()) {
                val instance = Instance(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID)),
                    courseId = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_COURSE_ID)),
                    date = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_DATE)) ?: "",
                    teacher = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_TEACHER)) ?: "",
                    comments = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_COMMENTS)) ?: ""
                )
                instances.add(instance)
            }
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Error parsing instances: ${e.message}")
        } finally {
            cursor.close()
            db.close()
        }
        return instances
    }

    // Update an instance
    fun updateInstance(instance: Instance): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_COURSE_ID, instance.courseId)
            put(COLUMN_DATE, instance.date)
            put(COLUMN_TEACHER, instance.teacher)
            put(COLUMN_COMMENTS, instance.comments)
        }
        return try {
            db.beginTransaction()
            try {
                val rowsUpdated = db.update(
                    TABLE_INSTANCES,
                    values,
                    "$COLUMN_ID = ?",
                    arrayOf(instance.id.toString())
                )
                if (rowsUpdated > 0) {
                    // Queue update for Firebase
                    cloudManager.queueSyncTask(
                        CloudManager.SyncTask(
                            entityType = "instance",
                            operation = CloudManager.Operation.UPDATE,
                            entity = instance,
                            key = instance.id.toString(),
                            callback = { success, error ->
                                if (success) {
                                    Log.d("DatabaseHelper", "Instance ${instance.id} updated in Firebase")
                                } else {
                                    Log.e("DatabaseHelper", "Failed to update instance ${instance.id} in Firebase: $error")
                                }
                            }
                        )
                    )
                    Log.d("DatabaseHelper", "Instance ${instance.id} updated in SQLite")
                } else {
                    Log.w("DatabaseHelper", "Instance ${instance.id} not found in SQLite")
                }
                db.setTransactionSuccessful()
                rowsUpdated
            } finally {
                db.endTransaction()
            }
        } catch (e: SQLiteException) {
            Log.e("DatabaseHelper", "Error updating instance ${instance.id} in SQLite: ${e.message}")
            0
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Unexpected error updating instance ${instance.id}: ${e.message}")
            0
        } finally {
            db.close()
        }
    }

    // Delete an instance
    fun deleteInstance(id: Long): Int {
        val db = writableDatabase
        return try {
            db.beginTransaction()
            try {
                val rowsDeleted = db.delete(
                    TABLE_INSTANCES,
                    "$COLUMN_ID = ?",
                    arrayOf(id.toString())
                )
                if (rowsDeleted > 0) {
                    // Queue deletion for Firebase
                    cloudManager.queueSyncTask(
                        CloudManager.SyncTask(
                            entityType = "instance",
                            operation = CloudManager.Operation.DELETE,
                            entity = id,
                            key = id.toString(),
                            callback = { success, error ->
                                if (success) {
                                    Log.d("DatabaseHelper", "Instance $id deleted from Firebase")
                                } else {
                                    Log.e("DatabaseHelper", "Failed to delete instance $id from Firebase: $error")
                                }
                            }
                        )
                    )
                    Log.d("DatabaseHelper", "Instance $id deleted from SQLite")
                } else {
                    Log.w("DatabaseHelper", "Instance $id not found in SQLite")
                }
                db.setTransactionSuccessful()
                rowsDeleted
            } finally {
                db.endTransaction()
            }
        } catch (e: SQLiteException) {
            Log.e("DatabaseHelper", "Error deleting instance $id from SQLite: ${e.message}")
            0
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Unexpected error deleting instance $id: ${e.message}")
            0
        } finally {
            db.close()
        }
    }

    // Retrieve all instances
    fun getAllInstances(): List<Instance> {
        val instances = mutableListOf<Instance>()
        val db = readableDatabase
        val cursor = try {
            db.query(TABLE_INSTANCES, null, null, null, null, null, null)
        } catch (e: SQLiteException) {
            Log.e("DatabaseHelper", "Error querying all instances: ${e.message}")
            return emptyList()
        }
        try {
            while (cursor.moveToNext()) {
                val instance = Instance(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID)),
                    courseId = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_COURSE_ID)),
                    date = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_DATE)) ?: "",
                    teacher = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_TEACHER)) ?: "",
                    comments = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_COMMENTS)) ?: ""
                )
                instances.add(instance)
            }
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Error parsing instances: ${e.message}")
        } finally {
            cursor.close()
            db.close()
        }
        return instances
    }
}

// Data class for Course entity
data class Course(
    val id: Long = 0,
    val day: String,
    val time: String,
    val capacity: Int,
    val duration: Int,
    val price: Double,
    val type: String,
    val level: String,
    val description: String
)

// Data class for Instance entity
data class Instance(
    val id: Long = 0,
    val courseId: Long,
    val date: String,
    val teacher: String,
    val comments: String
)