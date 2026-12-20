package com.example.data.repository

import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmDao
import com.example.data.local.AlarmEntity
import kotlinx.coroutines.flow.Flow

class AlarmRepository(
    private val alarmDao: AlarmDao,
    private val alarmScheduler: AlarmScheduler,
) {
    val alarmsFlow: Flow<List<AlarmEntity>> = alarmDao.observeAllAlarms()

    suspend fun saveAlarm(alarm: AlarmEntity): AlarmEntity {
        val saved = if (alarm.id == 0) {
            val newId = alarmDao.insertAlarm(alarm).toInt()
            alarm.copy(id = newId)
        } else {
            alarmDao.updateAlarm(alarm)
            alarm
        }
        if (saved.enabled) {
            alarmScheduler.scheduleAlarm(saved)
        } else {
            alarmScheduler.cancelAlarm(saved.id)
        }
        return saved
    }

    suspend fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        val updated = alarm.copy(enabled = enabled)
        alarmDao.updateAlarm(updated)
        if (enabled) {
            alarmScheduler.scheduleAlarm(updated)
        } else {
            alarmScheduler.cancelAlarm(updated.id)
        }
    }

    suspend fun deleteAlarm(alarm: AlarmEntity) {
        alarmScheduler.cancelAlarm(alarm.id)
        alarmDao.deleteAlarm(alarm)
    }

    suspend fun rescheduleAllEnabled() {
        alarmDao.getEnabledAlarms().forEach { alarm ->
            alarmScheduler.scheduleAlarm(alarm)
        }
    }

    suspend fun handleAlarmFired(alarmId: Int) {
        val alarm = alarmDao.getAlarmById(alarmId) ?: return
        if (alarm.repeatDaysMask == 0) {
            alarmDao.updateAlarm(alarm.copy(enabled = false))
        } else {
            alarmScheduler.scheduleAlarm(alarm)
        }
    }
}
