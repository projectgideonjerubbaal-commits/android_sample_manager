package com.samplemanager.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [SampleEntity::class, FolderEntity::class, SampleSetEntity::class, SetEntryEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class SampleDatabase : RoomDatabase() {
    abstract fun sampleDao(): SampleDao
    abstract fun folderDao(): FolderDao
    abstract fun setDao(): SetDao

    companion object {
        @Volatile private var instance: SampleDatabase? = null

        fun get(context: Context): SampleDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SampleDatabase::class.java,
                    "library.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
