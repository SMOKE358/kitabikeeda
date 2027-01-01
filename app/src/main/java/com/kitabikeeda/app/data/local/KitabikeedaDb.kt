package com.kitabikeeda.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LibraryBookEntity::class,
        BookmarkEntity::class,
        SourceConfigEntity::class,
        CollectionEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class KitabikeedaDb : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun sourceDao(): SourceDao
    abstract fun collectionDao(): CollectionDao

    companion object {
        @Volatile
        private var instance: KitabikeedaDb? = null

        fun getInstance(context: Context): KitabikeedaDb {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    KitabikeedaDb::class.java,
                    "kitabikeeda.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
