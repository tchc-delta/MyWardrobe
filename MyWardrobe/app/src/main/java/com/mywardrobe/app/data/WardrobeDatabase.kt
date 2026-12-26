package com.mywardrobe.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    FolderEntity::class,
    ClothingTypeEntity::class,
    ClothingSubTypeEntity::class,
    MaterialEntity::class,
    ClothingItemEntity::class
  ],
  version = 1,
  exportSchema = false
)

abstract class WardrobeDatabase : RoomDatabase() {
  abstract fun wardrobeDao(): WardrobeDao
  
  companion object {
    @Volatile
    private var INSTANCE: WardrobeDatabase? = null
    
    fun getInstance(context: Context): WardrobeDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          WardrobeDatabase::class.java,
          "my_wardrobe.db"
        ).build().also { INSTANCE = it }
      }
    }
  }
}
