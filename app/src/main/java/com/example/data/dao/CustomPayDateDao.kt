package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.entity.CustomPayDate
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomPayDateDao {
    @Query("SELECT * FROM custom_pay_dates ORDER BY date ASC")
    fun getAllPayDates(): Flow<List<CustomPayDate>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayDate(payDate: CustomPayDate)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayDates(payDates: List<CustomPayDate>)

    @Delete
    suspend fun deletePayDate(payDate: CustomPayDate)

    @Query("DELETE FROM custom_pay_dates")
    suspend fun clearAllPayDates()
}
