package io.github.yeiner00.rolendario.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.ShiftChangeCodec
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.dao.ShiftConfigDao
import io.github.yeiner00.rolendario.data.dao.DayNoteDao
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig

class Converters {
    @TypeConverter
    fun fromChanges(changes: List<ShiftChange>): String = ShiftChangeCodec.encode(changes)

    @TypeConverter
    fun toChanges(value: String): List<ShiftChange> = ShiftChangeCodec.decode(value)

    @TypeConverter
    fun fromRef(v: ReferenceType): String = v.name

    @TypeConverter
    fun toRef(s: String?): ReferenceType = ShiftConfigRules.parseReferenceType(s)
}

@Database(entities = [ShiftConfig::class, DayNote::class], version = 1, exportSchema = true)
@TypeConverters(Converters::class)
// Esquema inicial v1. Cada cambio futuro de entidades debe subir la versión y
// añadir una Migration probada: los datos de los usuarios no se descartan.
abstract class AppDatabase : RoomDatabase() {
    abstract fun shiftConfigDao(): ShiftConfigDao
    abstract fun dayNoteDao(): DayNoteDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return@synchronized it }
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rolendario_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
