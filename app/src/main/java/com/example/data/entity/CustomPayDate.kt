package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_pay_dates")
data class CustomPayDate(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: String,  // Format: YYYY-MM-DD
    val label: String  // Label: e.g., "I Quincena", "II Quincena", "Salario Escolar", "Aguinaldo"
)
