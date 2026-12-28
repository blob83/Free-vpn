package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.VpnRelay

@Database(entities = [VpnRelay::class], version = 1, exportSchema = false)
abstract class GlassGateDatabase : RoomDatabase() {
    abstract fun relayDao(): VpnRelayDao

    companion object {
        @Volatile
        private var INSTANCE: GlassGateDatabase? = null

        fun getInstance(context: Context): GlassGateDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GlassGateDatabase::class.java,
                    "glassgate.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
