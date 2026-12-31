package com.mywardrobe.app.data

import kotlinx.coroutines.flow.Flow

class WardrobeRepository(private val dao: WardrobeDao) {

  val folders: Flow<List<FolderEntity>> = dao.observeAllFolders()
  val types: Flow<List<ClothingTypeEntity>> = dao.observeTypes()
  val subTypes: Flow<List<ClothingSubTypeEntity>> = dao.observeSubTypes()
  val materials: Flow<List<MaterialEntity>> = dao.observeMaterials()
  val items: Flow<List<ClothingItemEntity>> = dao.observeAllItems()
  
  suspend fun seedDefaultsIfEmpty() {
    if (dao.countTypes() > 0) return
    
    val torsoId = dao.insertType(ClothingTypeEntity(name = "Torso"))
    val legsId = dao.insertType(ClothingTypeEntity(name = "Legs"))
    val accId = dao.insertType(ClothingTypeEntity(name = "Accessories"))
    
    listOf("T-shirt", "Shirt", "Jacket").forEach {
      dao.insertSubType(ClothingSubTypeEntity(typeId = torsoId, name = it))
    }
    listOf("Trousers", "Jeans", "Shorts").forEach {
      dao.insertSubType(ClothingSubTypeEntity(typeId = legsId, name = it))
    }
    listOf("Necklace", "Watch", "Hat").forEach {
      dao.insertSubType(ClothingSubTypeEntity(typeId = accId, name = it))
    }
    listOf("Cotton", "Denim", "Wool", "Linen", "Polyester", "Leather").forEach {
      dao.insertMaterial(MaterialEntity(name = it))
    }
  }
  
  suspend fun createFolder(name: String, parentId: Long?, colorRgb: Int? = null) {
    dao.insertFolder(
      FolderEntity(
        name = name.trim(),
        parentId = parentId,
        colorRgb = colorRgb
      )
    )
  }
  
  suspend fun updateFolder(folder: FolderEntity) = dao.updateFolder(folder)
  
  suspend fun deleteFolderSafely(folder: FolderEntity) = dao.deleteFolderSafely(folder)
  
  suspend fun addType(name: String) =
    dao.insertType(ClothingTypeEntity(name = name.trim(), isCustom = true))
  
  suspend fun addSubType(typeId: Long, name: String) =
    dao.insertSubType(ClothingSubTypeEntity(typeId = typeId, name = name.trim(), isCustom = true))
  
  suspend fun addMaterial(name: String, swatchPath: String?) =
    dao.insertMaterial(
      MaterialEntity(
        name = name.trim(),
        swatchImagePath = swatchPath,
        isCustom = true
      )
    )
  
  suspend fun saveItem(item: ClothingItemEntity) {
    if (item.id == 0L) dao.insertItem(item) else dao.updateItem(item)
  }
  
  suspend fun deleteItem(item: ClothingItemEntity) = dao.deleteItem(item)

  suspend fun updateType(type: ClothingTypeEntity) = dao.updateType(type)

  suspend fun deleteType(type: ClothingTypeEntity) = dao.deleteType(type)

  suspend fun updateSubType(subType: ClothingSubTypeEntity) = dao.updateSubType(subType)

  suspend fun deleteSubType(subType: ClothingSubTypeEntity) = dao.deleteSubType(subType)

  suspend fun updateMaterial(material: MaterialEntity) = dao.updateMaterial(material)

  suspend fun deleteMaterial(material: MaterialEntity) = dao.deleteMaterial(material)

}
