package com.mywardrobe.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WardrobeDao {
  
  // --- Folders ---
  @Query("SELECT * FROM folders ORDER BY is_pinned DESC, name COLLATE NOCASE ASC")
  fun observeAllFolders(): Flow<List<FolderEntity>>
  
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertFolder(folder: FolderEntity): Long
  
  @Update
  suspend fun updateFolder(folder: FolderEntity)
  
  @Query("UPDATE folders SET parent_id = :newParentId WHERE parent_id = :oldParentId")
  suspend fun reparentChildFolders(oldParentId: Long, newParentId: Long?)
  
  @Query("UPDATE clothing_items SET folder_id = :newFolderId WHERE folder_id = :oldFolderId")
  suspend fun reparentItemsInFolder(oldFolderId: Long, newFolderId: Long?)
  
  @Delete
  suspend fun deleteFolder(folder: FolderEntity)
  
  @Transaction
  suspend fun deleteFolderSafely(folder: FolderEntity) {
    reparentChildFolders(folder.id, folder.parentId)
    reparentItemsInFolder(folder.id, folder.parentId)
    deleteFolder(folder)
  }
  
  // --- Clothing Types & Sub-Types ---
  @Query("SELECT * FROM clothing_types ORDER BY name COLLATE NOCASE ASC")
  fun observeTypes(): Flow<List<ClothingTypeEntity>>
  
  @Query("SELECT COUNT(*) FROM clothing_types")
  suspend fun countTypes(): Int
  
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertType(type: ClothingTypeEntity): Long
  
  @Query("SELECT * FROM clothing_subtypes ORDER BY name COLLATE NOCASE ASC")
  fun observeSubTypes(): Flow<List<ClothingSubTypeEntity>>
  
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSubType(subType: ClothingSubTypeEntity): Long
  
  // --- Materials ---
  @Query("SELECT * FROM materials ORDER BY name COLLATE NOCASE ASC")
  fun observeMaterials(): Flow<List<MaterialEntity>>
  
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMaterial(material: MaterialEntity): Long
  
  // --- Clothing Items ---
  @Query("SELECT * FROM clothing_items ORDER BY name COLLATE NOCASE ASC")
  fun observeAllItems(): Flow<List<ClothingItemEntity>>
  
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertItem(item: ClothingItemEntity): Long
  
  @Update
  suspend fun updateItem(item: ClothingItemEntity)
  
  @Delete
  suspend fun deleteItem(item: ClothingItemEntity)

  @Update
  suspend fun updateType(type: ClothingTypeEntity)

  @Delete
  suspend fun deleteType(type: ClothingTypeEntity)

  @Update
  suspend fun updateSubType(subType: ClothingSubTypeEntity)

  @Delete
  suspend fun deleteSubType(subType: ClothingSubTypeEntity)

  @Update
  suspend fun updateMaterial(material: MaterialEntity)

  @Delete
  suspend fun deleteMaterial(material: MaterialEntity)

}
