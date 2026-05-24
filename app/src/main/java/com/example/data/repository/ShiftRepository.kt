package com.example.data.repository

import com.example.data.dao.CustomPayDateDao
import com.example.data.dao.ShiftConfigDao
import com.example.data.dao.UserEventDao
import com.example.data.entity.CustomPayDate
import com.example.data.entity.ShiftConfig
import com.example.data.entity.UserEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull

class ShiftRepository(
    private val shiftConfigDao: ShiftConfigDao,
    private val userEventDao: UserEventDao,
    private val customPayDateDao: CustomPayDateDao
) {
    val shiftConfig: Flow<ShiftConfig?> = shiftConfigDao.getShiftConfig()
    val allEvents: Flow<List<UserEvent>> = userEventDao.getAllEvents()
    val allPayDates: Flow<List<CustomPayDate>> = customPayDateDao.getAllPayDates()

    fun getEventsForDate(date: String): Flow<List<UserEvent>> = userEventDao.getEventsForDate(date)

    suspend fun saveShiftConfig(config: ShiftConfig) {
        shiftConfigDao.insertOrUpdate(config)
    }

    suspend fun insertEvent(event: UserEvent): Long = userEventDao.insertEvent(event)

    suspend fun deleteEvent(event: UserEvent) = userEventDao.deleteEvent(event)

    suspend fun insertPayDate(payDate: CustomPayDate) = customPayDateDao.insertPayDate(payDate)

    suspend fun deletePayDate(payDate: CustomPayDate) = customPayDateDao.deletePayDate(payDate)

    suspend fun clearAllPayDates() = customPayDateDao.clearAllPayDates()

    suspend fun insertPayDates(payDates: List<CustomPayDate>) = customPayDateDao.insertPayDates(payDates)

    suspend fun checkAndPrepopulate() {
        // Prepopulate ShiftConfig
        val currentConfig = shiftConfigDao.getShiftConfigSuspended()
        if (currentConfig == null) {
            shiftConfigDao.insertOrUpdate(ShiftConfig())
        }

        // Prepopulate Pay Dates for 2026
        val payDates = allPayDates.firstOrNull() ?: emptyList()
        if (payDates.isEmpty()) {
            val defaults = listOf(
                // Enero
                CustomPayDate(date = "2026-01-13", label = "I Quincena de Enero"),
                CustomPayDate(date = "2026-01-23", label = "Salario Escolar"),
                CustomPayDate(date = "2026-01-28", label = "II Quincena de Enero"),
                // Febrero
                CustomPayDate(date = "2026-02-13", label = "I Quincena de Febrero"),
                CustomPayDate(date = "2026-02-25", label = "II Quincena de Febrero"),
                // Marzo
                CustomPayDate(date = "2026-03-13", label = "I Quincena de Marzo"),
                CustomPayDate(date = "2026-03-26", label = "II Quincena de Marzo"),
                // Abril
                CustomPayDate(date = "2026-04-14", label = "I Quincena de Abril"),
                CustomPayDate(date = "2026-04-27", label = "II Quincena de Abril"),
                // Mayo
                CustomPayDate(date = "2026-05-14", label = "I Quincena de Mayo"),
                CustomPayDate(date = "2026-05-27", label = "II Quincena de Mayo"),
                // Junio
                CustomPayDate(date = "2026-06-12", label = "I Quincena de Junio"),
                CustomPayDate(date = "2026-06-26", label = "II Quincena de Junio"),
                // Julio
                CustomPayDate(date = "2026-07-14", label = "I Quincena de Julio"),
                CustomPayDate(date = "2026-07-28", label = "II Quincena de Julio"),
                // Agosto
                CustomPayDate(date = "2026-08-14", label = "I Quincena de Agosto"),
                CustomPayDate(date = "2026-08-26", label = "II Quincena de Agosto"),
                // Septiembre
                CustomPayDate(date = "2026-09-14", label = "I Quincena de Septiembre"),
                CustomPayDate(date = "2026-09-28", label = "II Quincena de Septiembre"),
                // Octubre
                CustomPayDate(date = "2026-10-14", label = "I Quincena de Octubre"),
                CustomPayDate(date = "2026-10-28", label = "II Quincena de Octubre"),
                // Noviembre
                CustomPayDate(date = "2026-11-13", label = "I Quincena de Noviembre"),
                CustomPayDate(date = "2026-11-26", label = "II Quincena de Noviembre"),
                // Diciembre
                CustomPayDate(date = "2026-12-04", label = "Aguinaldo"),
                CustomPayDate(date = "2026-12-14", label = "I Quincena de Diciembre"),
                CustomPayDate(date = "2026-12-24", label = "II Quincena de Diciembre")
            )
            customPayDateDao.insertPayDates(defaults)
        }
    }
}
