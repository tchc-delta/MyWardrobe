package com.mywardrobe.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    FolderEntity::class,
    ClothingTypeEntity::class,
    ClothingSubTypeEntity::class,
    MaterialEntity::class,
    ClothingItemEntity::class
  ],
  version = 3,
  exportSchema = false
)

abstract class WardrobeDatabase : RoomDatabase() {
  abstract fun wardrobeDao(): WardrobeDao
  
  companion object {
    @Volatile
    private var INSTANCE: WardrobeDatabase? = null
    private val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE clothing_items ADD COLUMN image_path TEXT")
      }
    }
    private val MIGRATION_2_3 = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE folders ADD COLUMN color_rgb INTEGER")
        db.execSQL("ALTER TABLE clothing_items ADD COLUMN full_image_path TEXT")
      }
    }

    fun getInstance(context: Context): WardrobeDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          WardrobeDatabase::class.java,
          "my_wardrobe.db"
        )
          .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
          .build()
          .also { INSTANCE = it }
      }
    }

    fun getInstance(context: Context): WardrobeDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          WardrobeDatabase::class.java,
          "my_wardrobe.db"
        ).addMigrations(MIGRATION_1_2)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
