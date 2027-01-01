package com.mywardrobe.app.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mywardrobe.app.R
import coil.compose.AsyncImage
import com.mywardrobe.app.data.ClothingItemEntity
import com.mywardrobe.app.data.ClothingSubTypeEntity
import com.mywardrobe.app.data.ClothingTypeEntity
import com.mywardrobe.app.data.FolderEntity
import com.mywardrobe.app.data.MaterialEntity
import com.mywardrobe.app.viewmodel.FilterState
import com.mywardrobe.app.viewmodel.SortOption
import com.mywardrobe.app.viewmodel.SortOrder
import com.mywardrobe.app.viewmodel.WardrobeUiState
import com.mywardrobe.app.viewmodel.WardrobeViewModel
import java.io.File

@Composable
fun FilterSortPanel(
  state: WardrobeUiState,
  onUpdateFilter: ((FilterState) -> FilterState) -> Unit
) {
  val filter = state.filter
  var r by remember(filter.targetColorRgb) { mutableFloatStateOf(AndroidColor.red(filter.targetColorRgb).toFloat()) }
  var g by remember(filter.targetColorRgb) { mutableFloatStateOf(AndroidColor.green(filter.targetColorRgb).toFloat()) }
  var b by remember(filter.targetColorRgb) { mutableFloatStateOf(AndroidColor.blue(filter.targetColorRgb).toFloat()) }
  
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 6.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      SimpleDropdown(
        label = "Sort By",
        selectedText = filter.sortOption.label,
        options = SortOption.entries,
        optionLabel = { it.label },
        onSelect = { opt -> onUpdateFilter { it.copy(sortOption = opt) } }
      )

      SimpleDropdown(
        label = "Sort Order",
        selectedText = filter.sortOrder.label,
        options = SortOrder.entries,
        optionLabel = { it.label },
        onSelect = { order -> onUpdateFilter { it.copy(sortOrder = order) } }
      )
      
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {
          SimpleDropdown(
            label = "Type",
            selectedText = state.types.find { it.id == filter.selectedTypeId }?.name ?: "All",
            options = listOf<ClothingTypeEntity?>(null) + state.types,
            optionLabel = { it?.name ?: "All" },
            onSelect = { t -> onUpdateFilter { it.copy(selectedTypeId = t?.id, selectedSubTypeId = null) } }
          )
        }
        Box(Modifier.weight(1f)) {
          val subs = filter.selectedTypeId?.let { tid ->
            state.subTypes.filter { it.typeId == tid }
          } ?: state.subTypes
          SimpleDropdown(
            label = "Sub-Type",
            selectedText = subs.find { it.id == filter.selectedSubTypeId }?.name ?: "All",
            options = listOf<ClothingSubTypeEntity?>(null) + subs,
            optionLabel = { it?.name ?: "All" },
            onSelect = { s -> onUpdateFilter { it.copy(selectedSubTypeId = s?.id) } }
          )
        }
      }
      
      SimpleDropdown(
        label = "Material",
        selectedText = state.materials.find { it.id == filter.selectedMaterialId }?.name ?: "All",
        options = listOf<MaterialEntity?>(null) + state.materials,
        optionLabel = { it?.name ?: "All" },
        onSelect = { m -> onUpdateFilter { it.copy(selectedMaterialId = m?.id) } }
      )
      
      var showHsvPicker by remember { mutableStateOf(false) }

      Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
          checked = filter.useColorFilter,
          onCheckedChange = { checked -> onUpdateFilter { it.copy(useColorFilter = checked) } }
        )
        Text("Filter by RGB Colour", modifier = Modifier.weight(1f))
        Box(
          modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(r.toInt(), g.toInt(), b.toInt()))
            .border(1.dp, Color.Gray, RoundedCornerShape(4.dp))
            .clickable { showHsvPicker = true }
        )
      }

      if (showHsvPicker) {
        HsvColorPickerDialog(
          initialColorRgb = AndroidColor.rgb(r.toInt(), g.toInt(), b.toInt()),
          onDismiss = { showHsvPicker = false },
          onSelect = { pickedRgb ->
            r = AndroidColor.red(pickedRgb).toFloat()
            g = AndroidColor.green(pickedRgb).toFloat()
            b = AndroidColor.blue(pickedRgb).toFloat()
            onUpdateFilter { it.copy(targetColorRgb = pickedRgb, useColorFilter = true) }
            showHsvPicker = false
          }
        )
      }

      
      if (filter.useColorFilter) {
        RgbSliderGroup(r, g, b) { nr, ng, nb ->
          r = nr; g = ng; b = nb
          onUpdateFilter { it.copy(targetColorRgb = AndroidColor.rgb(nr.toInt(), ng.toInt(), nb.toInt())) }
        }
      }
    }
  }
}

@Composable
fun FolderNameDialog(
  title: String,
  initialName: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit
) {
  var text by remember { mutableStateOf(initialName) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text("Folder Name") },
        singleLine = true
      )
    },
    confirmButton = {
      Button(onClick = { if (text.isNotBlank()) onConfirm(text) }) { Text("Save") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
  )
}

@Composable
fun MoveToFolderDialog(
  title: String,
  allFolders: List<FolderEntity>,
  allItems: List<ClothingItemEntity>,
  isAllowed: (Long?) -> Boolean,
  onDismiss: () -> Unit,
  onSelect: (Long?) -> Unit
) {
  val folderMap = remember(allFolders) { allFolders.associateBy { it.id } }
  var browsingFolderId by remember { mutableStateOf<Long?>(null) }
  val historyStack = remember { mutableStateListOf<Long?>() }

  val currentFolderLabel = remember(browsingFolderId, folderMap) {
    if (browsingFolderId == null) {
      "root"
    } else {
      val parts = mutableListOf<String>()
      var curr = browsingFolderId
      val guard = mutableSetOf<Long>()
      while (curr != null && guard.add(curr)) {
        val f = folderMap[curr] ?: break
        parts.add(0, f.name)
        curr = f.parentId
      }
      "root / ${parts.joinToString(" / ")}"
    }
  }

  val childFolders = remember(allFolders, browsingFolderId) {
    allFolders.filter { it.parentId == browsingFolderId }
  }
  val childItems = remember(allItems, browsingFolderId) {
    allItems.filter { it.folderId == browsingFolderId }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title)
        Text(
          text = "Current folder: $currentFolderLabel",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    },
    text = {
      LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
        if (childFolders.isEmpty() && childItems.isEmpty()) {
          item {
            Text(
              "This folder is empty.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(12.dp)
            )
          }
        }

        items(childFolders, key = { "mv_folder_${it.id}" }) { folder ->
          val enabled = isAllowed(folder.id)
          ListItem(
            leadingContent = {
              Icon(
                painter = painterResource(id = R.drawable.folder),
                contentDescription = "Folder",
                modifier = Modifier.size(22.dp),
                tint = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.outline
              )
            },
            headlineContent = {
              Text(
                text = folder.name,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.outline
              )
            },
            supportingContent = if (!enabled) {
              { Text("Cannot move into itself or sub-folder") }
            } else null,
            modifier = Modifier.clickable(enabled = enabled) {
              historyStack.add(browsingFolderId)
              browsingFolderId = folder.id
            }
          )
        }

        items(childItems, key = { "mv_item_${it.id}" }) { item ->
          ListItem(
            leadingContent = {
              Icon(
                painter = painterResource(id = R.drawable.clothing),
                contentDescription = "Clothing",
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
              )
            },
            headlineContent = {
              Text(
                text = item.name,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          )
        }
      }
    },
    confirmButton = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)
      ) {
        OutlinedButton(
          onClick = {
            browsingFolderId = if (historyStack.isNotEmpty()) {
              historyStack.removeAt(historyStack.lastIndex)
            } else {
              folderMap[browsingFolderId]?.parentId
            }
          },
          enabled = browsingFolderId != null,
          modifier = Modifier
            .weight(1f)
            .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
          contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
        ) {
          Text("Back", fontSize = 11.sp, maxLines = 1, softWrap = false)
        }
        Button(
          onClick = { onSelect(browsingFolderId) },
          enabled = isAllowed(browsingFolderId),
          modifier = Modifier
            .weight(1f)
            .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
          contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
        ) {
          Text("Select", fontSize = 11.sp, maxLines = 1, softWrap = false)
        }
        TextButton(
          onClick = onDismiss,
          modifier = Modifier
            .weight(1f)
            .defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
          contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
        ) {
          Text("Cancel", fontSize = 11.sp, maxLines = 1, softWrap = false)
        }
      }
    }
  )
}


@Composable
fun AddEditClothingDialog(
  existingItem: ClothingItemEntity?,
  defaultFolderId: Long?,
  folders: List<FolderEntity>,
  types: List<ClothingTypeEntity>,
  subTypes: List<ClothingSubTypeEntity>,
  materials: List<MaterialEntity>,
  onSaveClothingImages: (Uri, Bitmap, (String?, String?) -> Unit) -> Unit,
  onDismiss: () -> Unit,
  onSave: (ClothingItemEntity) -> Unit
) {
  val existingSub = subTypes.find { it.id == existingItem?.subtypeId }
  var name by remember { mutableStateOf(existingItem?.name ?: "") }
  var selectedTypeId by remember { mutableStateOf(existingSub?.typeId ?: types.firstOrNull()?.id) }
  val filteredSubTypes = remember(selectedTypeId, subTypes) {
    subTypes.filter { it.typeId == selectedTypeId }
  }
  var selectedSubTypeId by remember(selectedTypeId) {
    mutableStateOf(
      if (filteredSubTypes.any { it.id == existingItem?.subtypeId }) existingItem?.subtypeId
      else filteredSubTypes.firstOrNull()?.id
    )
  }
  var selectedMaterialId by remember {
    mutableStateOf(existingItem?.materialId ?: materials.firstOrNull()?.id)
  }
  var selectedFolderId by remember { mutableStateOf(existingItem?.folderId ?: defaultFolderId) }
  
  val initRgb = existingItem?.colorRgb ?: AndroidColor.rgb(43, 65, 98)
  var r by remember { mutableFloatStateOf(AndroidColor.red(initRgb).toFloat()) }
  var g by remember { mutableFloatStateOf(AndroidColor.green(initRgb).toFloat()) }
  var b by remember { mutableFloatStateOf(AndroidColor.blue(initRgb).toFloat()) }
  
  var storeUrl by remember { mutableStateOf(existingItem?.storeUrl ?: "") }
  var notes by remember { mutableStateOf(existingItem?.notes ?: "") }
  val wordCount = WardrobeViewModel.countWords(notes)
  var errorMsg by remember { mutableStateOf<String?>(null) }

  var imagePath by remember { mutableStateOf(existingItem?.imagePath) }
  var fullImagePath by remember { mutableStateOf(existingItem?.fullImagePath) }
  var pendingCropUri by remember { mutableStateOf<Uri?>(null) }

  val clothingPhotoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) pendingCropUri = uri
  }
  
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existingItem == null) "Add Clothing" else "Edit Clothing") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        errorMsg?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Clothing Name *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        
        SimpleDropdown(
          label = "Clothing Type *",
          selectedText = types.find { it.id == selectedTypeId }?.name ?: "Select",
          options = types,
          optionLabel = { it.name },
          onSelect = { selectedTypeId = it.id }
        )
        
        SimpleDropdown(
          label = "Sub-Type *",
          selectedText = filteredSubTypes.find { it.id == selectedSubTypeId }?.name ?: "None",
          options = filteredSubTypes,
          optionLabel = { it.name },
          onSelect = { selectedSubTypeId = it.id }
        )
        
        SimpleDropdown(
          label = "Material *",
          selectedText = materials.find { it.id == selectedMaterialId }?.name ?: "Select",
          options = materials,
          optionLabel = { it.name },
          onSelect = { selectedMaterialId = it.id }
        )
        
        SimpleDropdown(
          label = "Folder",
          selectedText = folders.find { it.id == selectedFolderId }?.name ?: "All Wardrobe (Root)",
          options = listOf<FolderEntity?>(null) + folders,
          optionLabel = { it?.name ?: "All Wardrobe (Root)" },
          onSelect = { selectedFolderId = it?.id }
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          if (!imagePath.isNullOrBlank()) {
            AsyncImage(
              model = File(imagePath!!),
              contentDescription = "Clothing image",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            )
          }
          OutlinedButton(
            onClick = {
              clothingPhotoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            modifier = Modifier.weight(1f)
          ) {
            Text(
              if (imagePath.isNullOrBlank()) "Add Image (Optional)" else "Change Image",
              fontSize = 12.sp,
              maxLines = 1
            )
          }
          if (!imagePath.isNullOrBlank()) {
            TextButton(
              onClick = {
                imagePath = null
                fullImagePath = null
              },
              modifier = Modifier.defaultMinSize(minWidth = 1.dp),
              contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
              Text("Remove", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            }
          }
        }

        var showHsvPicker by remember { mutableStateOf(false) }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Colour: RGB(${r.toInt()}, ${g.toInt()}, ${b.toInt()})", style = MaterialTheme.typography.labelMedium)
          Box(
            modifier = Modifier
              .size(32.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color(r.toInt(), g.toInt(), b.toInt()))
              .border(1.dp, Color.Gray, RoundedCornerShape(6.dp))
              .clickable { showHsvPicker = true }
          )
        }

        if (showHsvPicker) {
          HsvColorPickerDialog(
            initialColorRgb = AndroidColor.rgb(r.toInt(), g.toInt(), b.toInt()),
            onDismiss = { showHsvPicker = false },
            onSelect = { pickedRgb ->
              r = AndroidColor.red(pickedRgb).toFloat()
              g = AndroidColor.green(pickedRgb).toFloat()
              b = AndroidColor.blue(pickedRgb).toFloat()
              showHsvPicker = false
            }
          )
        }

        RgbSliderRow(label = "R", value = r, onValueChange = { r = it })
        RgbSliderRow(label = "G", value = g, onValueChange = { g = it })
        RgbSliderRow(label = "B", value = b, onValueChange = { b = it })

        OutlinedTextField(
          value = storeUrl,
          onValueChange = { storeUrl = it },
          label = { Text("Online Store URL (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Extra Notes ($wordCount / 100 words)") },
          isError = wordCount > 100,
          minLines = 2,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      Button(onClick = {
        when {
          name.isBlank() -> errorMsg = "Please enter a clothing name."
          selectedSubTypeId == null -> errorMsg = "Please select a sub-type."
          selectedMaterialId == null -> errorMsg = "Please select a material."
          wordCount > 100 -> errorMsg = "Extra notes cannot exceed 100 words."
          else -> {
            onSave(
              ClothingItemEntity(
                id = existingItem?.id ?: 0L,
                name = name.trim(),
                folderId = selectedFolderId,
                subtypeId = selectedSubTypeId!!,
                materialId = selectedMaterialId!!,
                colorRgb = AndroidColor.rgb(r.toInt(), g.toInt(), b.toInt()),
                notes = notes.trim(),
                storeUrl = storeUrl.trim(),
                imagePath = imagePath,
                fullImagePath = fullImagePath
              )
            )
          }
        }
      }) { Text("Save") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
  )

  pendingCropUri?.let { uri ->
    SquareImageCropDialog(
      sourceUri = uri,
      outputSizePx = 256,
      onDismiss = { pendingCropUri = null },
      onCropped = { croppedBmp ->
        val pickedUri = uri
        pendingCropUri = null
        onSaveClothingImages(pickedUri, croppedBmp) { savedThumb, savedFull ->
          if (!savedThumb.isNullOrBlank()) imagePath = savedThumb
          if (!savedFull.isNullOrBlank()) fullImagePath = savedFull
        }
      }
    )
  }
}

@Composable
fun ManageCategoriesDialog(
  types: List<ClothingTypeEntity>,
  subTypes: List<ClothingSubTypeEntity>,
  materials: List<MaterialEntity>,
  onAddType: (String) -> Unit,
  onUpdateType: (ClothingTypeEntity, String) -> Unit,
  onDeleteType: (ClothingTypeEntity, (String) -> Unit) -> Unit,
  onAddSubType: (Long, String) -> Unit,
  onUpdateSubType: (ClothingSubTypeEntity, String) -> Unit,
  onDeleteSubType: (ClothingSubTypeEntity, (String) -> Unit) -> Unit,
  onAddMaterial: (String, Bitmap?) -> Unit,
  onUpdateMaterial: (MaterialEntity, String, Bitmap?, Boolean) -> Unit,
  onDeleteMaterial: (MaterialEntity, (String) -> Unit) -> Unit,
  onDismiss: () -> Unit
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var newTypeName by remember { mutableStateOf("") }
  var newSubTypeName by remember { mutableStateOf("") }
  var parentTypeId by remember(types) { mutableStateOf(types.firstOrNull()?.id) }
  var newMaterialName by remember { mutableStateOf("") }
  var newMaterialCroppedSwatch by remember { mutableStateOf<Bitmap?>(null) }
  var pendingNewSwatchCropUri by remember { mutableStateOf<Uri?>(null) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  var editPrompt by remember { mutableStateOf<Pair<String, (String) -> Unit>?>(null) }
  var materialToEdit by remember { mutableStateOf<MaterialEntity?>(null) }
  var deletePrompt by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

  val typeMap = remember(types) { types.associateBy { it.id } }
  val sortedSubTypes = remember(subTypes, typeMap) {
    subTypes.sortedWith(
      compareBy(
        { typeMap[it.typeId]?.name.orEmpty().lowercase() },
        { it.name.lowercase() }
      )
    )
  }

  val photoPicker = rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
      if (uri != null) pendingNewSwatchCropUri = uri
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Categories & Materials") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        errorMsg?.let {
          Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }

        TabRow(selectedTabIndex = selectedTab) {
          listOf("Types", "Sub-Types", "Materials").forEachIndexed { idx, label ->
            Tab(
              selected = selectedTab == idx,
              onClick = { selectedTab = idx; errorMsg = null },
              text = {
                Text(
                  text = label,
                  fontSize = 11.sp,
                  maxLines = 1,
                  softWrap = false,
                  overflow = TextOverflow.Ellipsis
                )
              }
            )
          }
        }

        when (selectedTab) {
          0 -> {
            LazyColumn(Modifier.height(170.dp)) {
              items(types, key = { "t_${it.id}" }) { type ->
                CategoryActionRow(
                  label = type.name,
                  onEdit = {
                    editPrompt = type.name to { updated ->
                      onUpdateType(type, updated)
                    }
                  },
                  onDelete = {
                    deletePrompt = "Type ${type.name} will be deleted" to {
                      onDeleteType(type) { err -> errorMsg = err }
                    }
                  }
                )
              }
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              OutlinedTextField(
                value = newTypeName,
                onValueChange = { newTypeName = it },
                label = { Text("New Type", fontSize = 12.sp) },
                modifier = Modifier.weight(1f),
                singleLine = true
              )
              Button(onClick = {
                if (newTypeName.isNotBlank()) {
                  onAddType(newTypeName)
                  newTypeName = ""
                }
              }) { Text("Add", fontSize = 12.sp) }
            }
          }

          1 -> {
            LazyColumn(Modifier.height(150.dp)) {
              items(sortedSubTypes, key = { "st_${it.id}" }) { s ->
                val parentName = typeMap[s.typeId]?.name ?: ""
                CategoryActionRow(
                  label = "$parentName › ${s.name}",
                  onEdit = {
                    editPrompt = s.name to { updated ->
                      onUpdateSubType(s, updated)
                    }
                  },
                  onDelete = {
                    deletePrompt = "Sub-Type ${s.name} will be deleted" to {
                      onDeleteSubType(s) { err -> errorMsg = err }
                    }
                  }
                )
              }
            }
            SimpleDropdown(
              label = "Parent Type",
              selectedText = types.find { it.id == parentTypeId }?.name ?: "Select",
              options = types,
              optionLabel = { it.name },
              onSelect = { parentTypeId = it.id }
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              OutlinedTextField(
                value = newSubTypeName,
                onValueChange = { newSubTypeName = it },
                label = { Text("New Sub-Type", fontSize = 12.sp) },
                modifier = Modifier.weight(1f),
                singleLine = true
              )
              Button(onClick = {
                if (newSubTypeName.isNotBlank() && parentTypeId != null) {
                  onAddSubType(parentTypeId!!, newSubTypeName)
                  newSubTypeName = ""
                }
              }) { Text("Add", fontSize = 12.sp) }
            }
          }

          2 -> {
            LazyColumn(Modifier.height(160.dp)) {
              items(materials, key = { "m_${it.id}" }) { mat ->
                MaterialActionRow(
                  material = mat,
                  onEdit = { materialToEdit = mat },
                  onDelete = {
                    deletePrompt = "Material ${mat.name} will be deleted" to {
                      onDeleteMaterial(mat) { err -> errorMsg = err }
                    }
                  }
                )
              }
            }
            OutlinedTextField(
              value = newMaterialName,
              onValueChange = { newMaterialName = it },
              label = { Text("Material Name", fontSize = 12.sp) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = {
                  photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                modifier = Modifier.weight(1f)
              ) {
                Text(
                  if (newMaterialCroppedSwatch == null) "Pick Swatch" else "Swatch ✓",
                  fontSize = 12.sp
                )
              }
              Button(onClick = {
                if (newMaterialName.isNotBlank()) {
                  onAddMaterial(newMaterialName, newMaterialCroppedSwatch)
                  newMaterialName = ""
                  newMaterialCroppedSwatch = null
                }
              }) { Text("Add", fontSize = 12.sp) }
            }
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
  )

  pendingNewSwatchCropUri?.let { uri ->
    SquareImageCropDialog(
      sourceUri = uri,
      outputSizePx = 256,
      onDismiss = { pendingNewSwatchCropUri = null },
      onCropped = { bmp ->
        newMaterialCroppedSwatch = bmp
        pendingNewSwatchCropUri = null
      }
    )
  }

  editPrompt?.let { (currentName, onSaveEdit) ->
    FolderNameDialog(
      title = "Edit Name",
      initialName = currentName,
      onDismiss = { editPrompt = null },
      onConfirm = { newName ->
        onSaveEdit(newName)
        editPrompt = null
      }
    )
  }

  materialToEdit?.let { mat ->
    EditMaterialDialog(
      material = mat,
      onDismiss = { materialToEdit = null },
      onSave = { updatedName, newSwatchBmp, removeSwatch ->
        onUpdateMaterial(mat, updatedName, newSwatchBmp, removeSwatch)
        materialToEdit = null
      }
    )
  }

  deletePrompt?.let { (msg, onConfirmDelete) ->
    ConfirmActionDialog(
      message = msg,
      onAccept = {
        onConfirmDelete()
        deletePrompt = null
      },
      onCancel = { deletePrompt = null }
    )
  }
}

@Composable
private fun CategoryActionRow(
  label: String,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      fontSize = 12.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f)
    )
    TextButton(
      onClick = onEdit,
      modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 32.dp),
      contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
    ) {
      Text("Edit", fontSize = 11.sp, maxLines = 1)
    }
    TextButton(
      onClick = onDelete,
      modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 32.dp),
      contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
    ) {
      Text("Delete", fontSize = 11.sp, maxLines = 1, color = MaterialTheme.colorScheme.error)
    }
  }
}

@Composable
private fun MaterialActionRow(
  material: MaterialEntity,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 40.dp)
      .padding(vertical = 3.dp)
  ) {
    Text(
      text = material.name,
      fontSize = 12.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier
        .align(Alignment.CenterStart)
        .fillMaxWidth(0.38f)
    )

    if (!material.swatchImagePath.isNullOrBlank()) {
      AsyncImage(
        model = File(material.swatchImagePath),
        contentDescription = material.name,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .align(Alignment.Center)
          .size(32.dp)
          .clip(RoundedCornerShape(8.dp))
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
      )
    }

    Row(
      modifier = Modifier.align(Alignment.CenterEnd),
      verticalAlignment = Alignment.CenterVertically
    ) {
      TextButton(
        onClick = onEdit,
        modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 32.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
      ) {
        Text("Edit", fontSize = 11.sp, maxLines = 1)
      }
      TextButton(
        onClick = onDelete,
        modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 32.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
      ) {
        Text("Delete", fontSize = 11.sp, maxLines = 1, color = MaterialTheme.colorScheme.error)
      }
    }
  }
}

@Composable
private fun EditMaterialDialog(
  material: MaterialEntity,
  onDismiss: () -> Unit,
  onSave: (name: String, newSwatchBitmap: Bitmap?, removeSwatch: Boolean) -> Unit
) {
  var name by remember { mutableStateOf(material.name) }
  var newSwatchBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var removeSwatch by remember { mutableStateOf(false) }
  var pendingCropUri by remember { mutableStateOf<Uri?>(null) }

  val swatchPicker = rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
      if (uri != null) pendingCropUri = uri
  }

  val hasVisibleSwatch = newSwatchBitmap != null || (!removeSwatch && !material.swatchImagePath.isNullOrBlank())

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Edit Material") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Material Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          when {
            newSwatchBitmap != null -> {
              androidx.compose.foundation.Image(
                bitmap = newSwatchBitmap!!.asImageBitmap(),
                contentDescription = "New swatch",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(44.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
              )
            }
            !removeSwatch && !material.swatchImagePath.isNullOrBlank() -> {
              AsyncImage(
                model = File(material.swatchImagePath),
                contentDescription = material.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(44.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
              )
            }
          }

          OutlinedButton(
            onClick = {
              swatchPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            modifier = Modifier.weight(1f)
          ) {
            Text(if (hasVisibleSwatch) "Change Swatch" else "Add Swatch", fontSize = 12.sp)
          }

          if (hasVisibleSwatch) {
            TextButton(
              onClick = {
                newSwatchBitmap = null
                removeSwatch = true
              },
              modifier = Modifier.defaultMinSize(minWidth = 1.dp),
              contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
              Text("Delete", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        enabled = name.isNotBlank(),
        onClick = { onSave(name.trim(), newSwatchBitmap, removeSwatch) }
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )

  pendingCropUri?.let { uri ->
    SquareImageCropDialog(
      sourceUri = uri,
      outputSizePx = 256,
      onDismiss = { pendingCropUri = null },
      onCropped = { bmp ->
        newSwatchBitmap = bmp
        removeSwatch = false
        pendingCropUri = null
      }
    )
  }
}

@Composable
private fun RgbSliderGroup(
  r: Float,
  g: Float,
  b: Float,
  onChange: (Float, Float, Float) -> Unit
) {
  Column {
    Text("R: ${r.toInt()}", style = MaterialTheme.typography.labelSmall)
    Slider(value = r, onValueChange = { onChange(it, g, b) }, valueRange = 0f..255f)
    Text("G: ${g.toInt()}", style = MaterialTheme.typography.labelSmall)
    Slider(value = g, onValueChange = { onChange(r, it, b) }, valueRange = 0f..255f)
    Text("B: ${b.toInt()}", style = MaterialTheme.typography.labelSmall)
    Slider(value = b, onValueChange = { onChange(r, g, it) }, valueRange = 0f..255f)
  }
}

@Composable
private fun <T> SimpleDropdown(
  label: String,
  selectedText: String,
  options: List<T>,
  optionLabel: (T) -> String,
  onSelect: (T) -> Unit
) {
  var expanded by remember { mutableStateOf(false) }
  Box(modifier = Modifier.fillMaxWidth()) {
    OutlinedTextField(
      value = selectedText,
      onValueChange = {},
      readOnly = true,
      label = { Text(label) },
      trailingIcon = {
        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
      },
      modifier = Modifier
        .fillMaxWidth()
        .clickable { expanded = true },
      enabled = false,
      colors = OutlinedTextFieldDefaults.colors(
        disabledTextColor = MaterialTheme.colorScheme.onSurface,
        disabledBorderColor = MaterialTheme.colorScheme.outline,
        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
      )
    )
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      options.forEach { option ->
        DropdownMenuItem(
          text = { Text(optionLabel(option)) },
          onClick = {
            expanded = false
            onSelect(option)
          }
        )
      }
    }
  }
}

@Composable
fun ConfirmActionDialog(
    message: String,
    onAccept: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Confirm Action") },
        text = { Text(message) },
        confirmButton = {
            Button(onClick = onAccept) { Text("Accept") }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    )
}

@Composable
private fun RgbSliderRow(
  label: String,
  value: Float,
  onValueChange: (Float) -> Unit
) {
  var textValue by remember { mutableStateOf(value.toInt().toString()) }

  LaunchedEffect(value.toInt()) {
    val intStr = value.toInt().toString()
    if (textValue.toIntOrNull() != value.toInt()) {
      textValue = intStr
    }
  }

  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = "$label: ${value.toInt()}",
        style = MaterialTheme.typography.labelMedium
      )
      OutlinedTextField(
        value = textValue,
        onValueChange = { input ->
          val digitsOnly = input.filter(Char::isDigit).take(3)
          textValue = digitsOnly
          digitsOnly.toIntOrNull()?.let { parsed ->
            val clamped = parsed.coerceIn(0, 255)
            onValueChange(clamped.toFloat())
          }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = MaterialTheme.typography.bodySmall,
        modifier = Modifier
          .width(72.dp)
          .height(46.dp)
      )
    }
    Slider(
      value = value,
      onValueChange = { onValueChange(it) },
      valueRange = 0f..255f
    )
  }
}

@Composable
fun CreateFolderDialog(
  onDismiss: () -> Unit,
  onConfirm: (name: String, colorRgb: Int?) -> Unit
) {
  var name by remember { mutableStateOf("") }
  var selectedColorRgb by remember { mutableStateOf<Int?>(null) }
  var showColorPicker by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("New Folder") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Folder Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text("Folder Colour:", style = MaterialTheme.typography.bodyMedium)
          Box(
            modifier = Modifier
              .size(30.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(
                selectedColorRgb?.let { Color(it) }
                  ?: MaterialTheme.colorScheme.surfaceVariant
              )
              .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
              .clickable { showColorPicker = true }
          )
          OutlinedButton(
            onClick = { showColorPicker = true },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
          ) {
            Text(if (selectedColorRgb == null) "Pick Colour" else "Change", fontSize = 12.sp)
          }
          if (selectedColorRgb != null) {
            TextButton(
              onClick = { selectedColorRgb = null },
              modifier = Modifier.defaultMinSize(minWidth = 1.dp),
              contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
              Text("Reset", fontSize = 12.sp)
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        enabled = name.isNotBlank(),
        onClick = { onConfirm(name.trim(), selectedColorRgb) }
      ) { Text("Create") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )

  if (showColorPicker) {
    HsvColorPickerDialog(
      initialColorRgb = selectedColorRgb ?: AndroidColor.rgb(43, 65, 98),
      onDismiss = { showColorPicker = false },
      onSelect = { picked ->
        selectedColorRgb = picked
        showColorPicker = false
      }
    )
  }
}

@Composable
fun FullImageViewerDialog(
  imagePath: String,
  title: String,
  onDismiss: () -> Unit
) {
  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = title,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    },
    text = {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 240.dp, max = 460.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(Color.Black)
          .pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
              scale = (scale * zoom).coerceIn(1f, 4f)
              offset = if (scale > 1f) offset + pan else Offset.Zero
            }
          },
        contentAlignment = Alignment.Center
      ) {
        AsyncImage(
          model = File(imagePath),
          contentDescription = title,
          contentScale = ContentScale.Fit,
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
              translationX = offset.x
              translationY = offset.y
            }
        )
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    }
  )
}