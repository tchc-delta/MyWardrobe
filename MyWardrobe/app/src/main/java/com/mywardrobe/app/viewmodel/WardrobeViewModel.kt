package com.mywardrobe.app.viewmodel

import android.app.Application
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mywardrobe.app.data.ClothingItemEntity
import com.mywardrobe.app.data.ClothingSubTypeEntity
import com.mywardrobe.app.data.ClothingTypeEntity
import com.mywardrobe.app.data.FolderEntity
import com.mywardrobe.app.data.ImageStorageHelper
import com.mywardrobe.app.data.MaterialEntity
import com.mywardrobe.app.data.WardrobeDatabase
import com.mywardrobe.app.data.WardrobeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.sqrt

enum class SortOption(val label: String) {
  NAME("Name (A-Z)"),
  TYPE("Type & Sub-Type"),
  MATERIAL("Material"),
  COLOR("Colour Match")
}
enum class SortOrder(val label: String) {
    ASCENDING("Ascending"),
    DESCENDING("Descending")
}

data class FilterState(
  val currentFolderId: Long? = null,
  val includeSubfolders: Boolean = false,
  val searchQuery: String = "",
  val selectedTypeId: Long? = null,
  val selectedSubTypeId: Long? = null,
  val selectedMaterialId: Long? = null,
  val useColorFilter: Boolean = false,
  val targetColorRgb: Int = AndroidColor.rgb(43, 65, 98),
  val sortOption: SortOption = SortOption.NAME
  val sortOrder: SortOrder = SortOrder.ASCENDING
)

data class WardrobeUiState(
  val allFolders: List<FolderEntity> = emptyList(),
  val allItems: List<ClothingItemEntity> = emptyList(),
  val visibleFolders: List<FolderEntity> = emptyList(),
  val breadcrumbs: List<FolderEntity> = emptyList(),
  val visibleItems: List<ClothingItemEntity> = emptyList(),
  val types: List<ClothingTypeEntity> = emptyList(),
  val subTypes: List<ClothingSubTypeEntity> = emptyList(),
  val materials: List<MaterialEntity> = emptyList(),
  val filter: FilterState = FilterState()
)


class WardrobeViewModel(application: Application) : AndroidViewModel(application) {
  
  private val repository = WardrobeRepository(
    WardrobeDatabase.getInstance(application).wardrobeDao()
  )
  
  private val filterFlow = MutableStateFlow(FilterState())
  
  init {
    viewModelScope.launch {
      repository.seedDefaultsIfEmpty()
    }
  }
  
  val uiState: StateFlow<WardrobeUiState> = combine(
    repository.folders,
    repository.items,
    repository.types,
    repository.subTypes,
    repository.materials,
    filterFlow
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    val allFolders = values[0] as List<FolderEntity>
    @Suppress("UNCHECKED_CAST")
    val allItems = values[1] as List<ClothingItemEntity>
    @Suppress("UNCHECKED_CAST")
    val types = values[2] as List<ClothingTypeEntity>
    @Suppress("UNCHECKED_CAST")
    val subTypes = values[3] as List<ClothingSubTypeEntity>
    @Suppress("UNCHECKED_CAST")
    val materials = values[4] as List<MaterialEntity>
    val filter = values[5] as FilterState

    val query = filter.searchQuery.trim()
    val visibleFolders = allFolders
      .filter { it.parentId == filter.currentFolderId }
      .filter { folder ->
        query.isBlank() || folder.name.contains(query, ignoreCase = true)
      }
    val breadcrumbs = buildBreadcrumbs(allFolders, filter.currentFolderId)
    
    val allowedFolderIds: Set<Long?>? = when {
      filter.currentFolderId != null && filter.includeSubfolders ->
        getDescendantIds(allFolders, filter.currentFolderId) + filter.currentFolderId
      filter.currentFolderId != null -> setOf(filter.currentFolderId)
      !filter.includeSubfolders -> setOf(null)
      else -> null
    }
    
    val subTypeMap = subTypes.associateBy { it.id }
    val typeMap = types.associateBy { it.id }
    val materialMap = materials.associateBy { it.id }
    
    val filteredItems = allItems.filter { item ->
      val sub = subTypeMap[item.subtypeId]
      val matchesFolder = allowedFolderIds == null || item.folderId in allowedFolderIds
      val matchesSearch = query.isBlank() ||
        item.name.contains(query, ignoreCase = true) ||
        item.notes.contains(query, ignoreCase = true)
      val matchesType = filter.selectedTypeId == null || sub?.typeId == filter.selectedTypeId
      val matchesSubType = filter.selectedSubTypeId == null || item.subtypeId == filter.selectedSubTypeId
      val matchesMaterial = filter.selectedMaterialId == null || item.materialId == filter.selectedMaterialId
      val matchesColor = !filter.useColorFilter ||
        colorDistance(item.colorRgb, filter.targetColorRgb) <= 100.0
      
      matchesFolder && matchesSearch && matchesType && matchesSubType && matchesMaterial && matchesColor
    }.sortedWith { a, b ->
      val sortedItems = when (filter.sortOption) {
        SortOption.NAME -> filteredItems.sortedBy { it.name.lowercase() }
        SortOption.TYPE -> filteredItems.sortedBy {
          val sub = subTypeMap[it.subtypeId]
          val typeName = typeMap[sub?.typeId]?.name.orEmpty()
          "$typeName ${sub?.name.orEmpty()}".lowercase()
        }
        SortOption.MATERIAL -> filteredItems.sortedBy {
          materialMap[it.materialId]?.name.orEmpty().lowercase()
        }
        SortOption.COLOR -> filteredItems.sortedBy {
          rgbDistance(it.colorRgb, filter.targetColorRgb)
        }
      }.let { list ->
        if (filter.sortOrder == SortOrder.DESCENDING) list.reversed() else list
      }
    }
    
    WardrobeUiState(
        allFolders = allFolders,
        allItems = allItems,
        visibleFolders = visibleFolders,
        breadcrumbs = breadcrumbs,
        visibleItems = filteredItems,
        types = types,
        subTypes = subTypes,
        materials = materials,
        filter = filter
    )

  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = WardrobeUiState()
  )
  
  // --- Navigation & Filter Updates ---
  fun navigateToFolder(folderId: Long?) {
  filterFlow.value = filterFlow.value.copy(currentFolderId = folderId)
  }
  
  fun updateFilter(transform: (FilterState) -> FilterState) {
  filterFlow.value = transform(filterFlow.value)
  }
  
  // --- Folder Operations ---
  fun createFolder(name: String, colorRgb: Int? = null) {
    if (name.isBlank()) return
    viewModelScope.launch {
      repository.createFolder(name, filterFlow.value.currentFolderId, colorRgb)
    }
  }

  fun updateFolderColor(folder: FolderEntity, colorRgb: Int?) {
    viewModelScope.launch {
      repository.updateFolder(folder.copy(colorRgb = colorRgb))
    }
  }

  fun saveClothingImages(
    sourceUri: Uri,
    croppedBitmap: Bitmap,
    onSaved: (thumbPath: String?, fullPath: String?) -> Unit
  ) {
    viewModelScope.launch {
      val thumbPath = ImageStorageHelper.saveCroppedSquareJpeg(
        context = getApplication(),
        croppedBitmap = croppedBitmap,
        subDir = "clothing",
        targetSizePx = 256
      )
      val fullPath = ImageStorageHelper.saveFullImageUnder500Kb(
        context = getApplication(),
        sourceUri = sourceUri
      )
      onSaved(thumbPath, fullPath)
    }
  }
  
  fun renameFolder(folder: FolderEntity, newName: String) {
    if (newName.isBlank()) return
    viewModelScope.launch {
      repository.updateFolder(folder.copy(name = newName.trim()))
    }
  }
  fun togglePinFolder(folder: FolderEntity) {
    viewModelScope.launch {
      repository.updateFolder(folder.copy(isPinned = !folder.isPinned))
    }
  }
  
  /**
  * Cycle prevention: returns false if targetParentId is the folder itself
  * or any of its descendants.
  */
  fun canMoveFolderTo(folderId: Long, targetParentId: Long?): Boolean {
    if (targetParentId == null) return true
    if (folderId == targetParentId) return false
    val descendants = getDescendantIds(uiState.value.allFolders, folderId)
    return targetParentId !in descendants
  }
  
  fun moveFolder(folder: FolderEntity, targetParentId: Long?) {
    if (!canMoveFolderTo(folder.id, targetParentId)) return
    viewModelScope.launch {
      repository.updateFolder(folder.copy(parentId = targetParentId))
    }
  }
  
  fun deleteFolder(folder: FolderEntity) {
    viewModelScope.launch {
      if (filterFlow.value.currentFolderId == folder.id) {
        filterFlow.value = filterFlow.value.copy(currentFolderId = folder.parentId)
      }
      repository.deleteFolderSafely(folder)
    }
  }
  
  // --- Item Operations ---
  fun saveClothingItem(item: ClothingItemEntity) {
    viewModelScope.launch {
      repository.saveItem(item)
    }
  }
  
  fun moveClothingItem(item: ClothingItemEntity, targetFolderId: Long?) {
    viewModelScope.launch {
      repository.saveItem(item.copy(folderId = targetFolderId))
    }
  }
  
  fun deleteClothingItem(item: ClothingItemEntity) {
    viewModelScope.launch {
      repository.deleteItem(item)
    }
  }
  
  // --- Custom Categories & Materials ---
  fun addType(name: String) {
    if (name.isBlank()) return
    viewModelScope.launch { repository.addType(name) }
  }
  
  fun addSubType(typeId: Long, name: String) {
    if (name.isBlank()) return
    viewModelScope.launch { repository.addSubType(typeId, name) }
  }
  
  fun addMaterial(name: String, swatchUri: Uri?) {
    if (name.isBlank()) return
    viewModelScope.launch {
      val savedPath = swatchUri?.let {
        ImageStorageHelper.saveCompressedSwatchJpeg(getApplication(), it)
      }
      repository.addMaterial(name, savedPath)
    }
  }

  fun canMoveSelectedFoldersTo(folderIds: Set<Long>, targetParentId: Long?): Boolean {
      return folderIds.all { id -> canMoveFolderTo(id, targetParentId) }
  }

  fun moveSelectedElements(
      folderIds: Set<Long>,
      itemIds: Set<Long>,
      targetFolderId: Long?
  ) {
      viewModelScope.launch {
          val currentFolders = uiState.value.allFolders
          val currentItems = uiState.value.allItems

          currentFolders.filter { it.id in folderIds }.forEach { folder ->
              if (canMoveFolderTo(folder.id, targetFolderId)) {
                  repository.updateFolder(folder.copy(parentId = targetFolderId))
              }
          }
          currentItems.filter { it.id in itemIds }.forEach { item ->
              repository.saveItem(item.copy(folderId = targetFolderId))
          }
      }
  }

  fun deleteSelectedElements(folderIds: Set<Long>, itemIds: Set<Long>) {
      viewModelScope.launch {
          val currentFolders = uiState.value.allFolders
          val currentItems = uiState.value.allItems

          currentItems.filter { it.id in itemIds }.forEach { item ->
              repository.deleteItem(item)
          }
          currentFolders.filter { it.id in folderIds }.forEach { folder ->
              if (filterFlow.value.currentFolderId == folder.id) {
                  filterFlow.value = filterFlow.value.copy(currentFolderId = folder.parentId)
              }
              repository.deleteFolderSafely(folder)
          }
      }
  }

  fun updateType(type: ClothingTypeEntity, newName: String) {
      if (newName.isBlank()) return
      viewModelScope.launch { repository.updateType(type.copy(name = newName.trim())) }
  }

  fun deleteType(type: ClothingTypeEntity, onError: (String) -> Unit) {
      viewModelScope.launch {
          runCatching { repository.deleteType(type) }
              .onFailure { onError("Cannot delete \"${type.name}\" while clothing items use its sub-types.") }
      }
  }

  fun updateSubType(subType: ClothingSubTypeEntity, newName: String) {
      if (newName.isBlank()) return
      viewModelScope.launch { repository.updateSubType(subType.copy(name = newName.trim())) }
  }

  fun deleteSubType(subType: ClothingSubTypeEntity, onError: (String) -> Unit) {
      viewModelScope.launch {
          runCatching { repository.deleteSubType(subType) }
              .onFailure { onError("Cannot delete \"${subType.name}\" while clothing items use it.") }
      }
  }

  fun saveCroppedClothingImage(bitmap: Bitmap, onSaved: (String?) -> Unit) {
    viewModelScope.launch {
      val path = ImageStorageHelper.saveCroppedSquareJpeg(
        context = getApplication(),
        croppedBitmap = bitmap,
        subDir = "clothing",
        targetSizePx = 512
      )
      onSaved(path)
    }
  }

  fun addMaterialWithBitmap(name: String, croppedSwatch: Bitmap?) {
    if (name.isBlank()) return
    viewModelScope.launch {
      val savedPath = croppedSwatch?.let {
        ImageStorageHelper.saveCroppedSquareJpeg(
          context = getApplication(),
          croppedBitmap = it,
          subDir = "swatches",
          targetSizePx = 256
        )
      }
      repository.addMaterial(name.trim(), savedPath)
    }
  }

  fun updateMaterial(
    material: MaterialEntity,
    newName: String,
    newSwatchBitmap: Bitmap? = null,
    removeSwatch: Boolean = false
  ) {
    if (newName.isBlank()) return
    viewModelScope.launch {
      val updatedPath = when {
        removeSwatch -> null
        newSwatchBitmap != null -> ImageStorageHelper.saveCroppedSquareJpeg(
          context = getApplication(),
          croppedBitmap = newSwatchBitmap,
          subDir = "swatches",
          targetSizePx = 256
        )
        else -> material.swatchImagePath
      }
      repository.updateMaterial(
        material.copy(
          name = newName.trim(),
          swatchImagePath = updatedPath
        )
      )
    }
  }

  fun deleteMaterial(material: MaterialEntity, onError: (String) -> Unit) {
      viewModelScope.launch {
          runCatching { repository.deleteMaterial(material) }
              .onFailure { onError("Cannot delete \"${material.name}\" while clothing items use it.") }
      }
  }
  
  // --- Helpers ---
  private fun getDescendantIds(allFolders: List<FolderEntity>, rootId: Long): Set<Long> {
    val result = mutableSetOf<Long>()
    val stack = ArrayDeque<Long>()
    stack.add(rootId)
    while (stack.isNotEmpty()) {
      val curr = stack.removeLast()
      allFolders.filter { it.parentId == curr }.forEach { child ->
        if (result.add(child.id)) stack.add(child.id)
      }
    }
    return result
  }
  
  private fun buildBreadcrumbs(allFolders: List<FolderEntity>, currentId: Long?): List<FolderEntity> {
    val map = allFolders.associateBy { it.id }
    val path = mutableListOf<FolderEntity>()
    var curr = currentId
    val visited = mutableSetOf<Long>()
    while (curr != null && visited.add(curr)) {
      val folder = map[curr] ?: break
      path.add(0, folder)
      curr = folder.parentId
    }
    return path
  }
  
  companion object {
    fun colorDistance(c1: Int, c2: Int): Double {
      val dr = (AndroidColor.red(c1) - AndroidColor.red(c2)).toDouble()
      val dg = (AndroidColor.green(c1) - AndroidColor.green(c2)).toDouble()
      val db = (AndroidColor.blue(c1) - AndroidColor.blue(c2)).toDouble()
      return sqrt(dr.pow(2) + dg.pow(2) + db.pow(2))
    }
    
    fun countWords(text: String): Int {
      val trimmed = text.trim()
      if (trimmed.isEmpty()) return 0
      return trimmed.split(Regex("\\s+")).size
    }
  }
}
