package com.mohamed.tracking.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A person in my circle, added by name only. Stored locally, never uploaded. */
@Entity(tableName = "circle_people")
data class CirclePerson(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val addedAt: Long = System.currentTimeMillis()
)
