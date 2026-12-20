package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.CurveDifficulty

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val hour: Int,
    val minute: Int,
    val label: String,
    val enabled: Boolean = true,
    val repeatDaysMask: Int = 0,
    val difficultyName: String = CurveDifficulty.STANDARD.name,
    val snoozeMinutes: Int = 5,
    val vibrate: Boolean = true,
    val playBriefingAfterDismiss: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val difficulty: CurveDifficulty
        get() = CurveDifficulty.fromName(difficultyName)

    fun formattedTime(): String = String.format("%02d:%02d", hour, minute)
}
