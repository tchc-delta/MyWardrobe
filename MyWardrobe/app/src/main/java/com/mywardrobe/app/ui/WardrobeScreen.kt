package com.mywardrobe.app.ui

import android.widget.Toast
import com.mywardrobe.app.updater.AppUpdater
import com.mywardrobe.app.updater.ReleaseInfo
import com.mywardrobe.app.updater.UpdateCheckResult
import kotlinx.coroutines.launch
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mywardrobe.app.data.ClothingItemEntity
import com.mywardrobe.app.data.FolderEntity
import com.mywardrobe.app.viewmodel.WardrobeViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WardrobeScreen(viewModel: WardrobeViewModel) {
  val state by viewModel.uiState.collectAsState()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var singleDeletePrompt by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

  var isSelectionMode by remember { mutableStateOf(false) }
  var selectedFolderIds by remember { mutableStateOf(setOf<Long>()) }
  var selectedItemIds by remember { mutableStateOf(setOf<Long>()) }
  val selectedCount = selectedFolderIds.size + selectedItemIds.size
  var showBatchMoveDialog by remember { mutableStateOf(false) }
  var batchConfirmPrompt by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

  var availableRelease by remember { mutableStateOf<ReleaseInfo?>(null) }


  var showNewFolderDialog by remember { mutableStateOf(false) }
  var folderToRename by remember { mutableStateOf<FolderEntity?>(null) }
  var folderToMove by remember { mutableStateOf<FolderEntity?>(null) }
  var folderToRecolor by remember { mutableStateOf<FolderEntity?>(null) }
  var fullImagePreview by remember { mutableStateOf<Pair<String, String>?>(null) } // (title, path)
  var itemToMove by remember { mutableStateOf<ClothingItemEntity?>(null) }
  var showAddItemDialog by remember { mutableStateOf(false) }
  var itemToEdit by remember { mutableStateOf<ClothingItemEntity?>(null) }
  var showTaxonomyDialog by remember { mutableStateOf(false) }
  var showFilterSheet by remember { mutableStateOf(false) }

  val typeMap = remember(state.types) { state.types.associateBy { it.id } }
  val subTypeMap = remember(state.subTypes) { state.subTypes.associateBy { it.id } }
  val materialMap = remember(state.materials) { state.materials.associateBy { it.id } }
  val folderMap = remember(state.allFolders) { state.allFolders.associateBy { it.id } }

  Scaffold(
          topBar = {
            if (isSelectionMode) {
              TopAppBar(
                title = { Text("$selectedCount selected", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                  IconButton(onClick = {
                    isSelectionMode = false
                    selectedFolderIds = emptySet()
                    selectedItemIds = emptySet()
                  }) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel Selection")
                  }
                },
                actions = {
                  TextButton(
                    onClick = { showBatchMoveDialog = true },
                    enabled = selectedCount > 0
                  ) { Text("Move to") }
                  TextButton(
                    onClick = {
                      batchConfirmPrompt =
                          "The $selectedCount items will now be deleted" to {
                            viewModel.deleteSelectedElements(selectedFolderIds, selectedItemIds)
                            isSelectionMode = false
                            selectedFolderIds = emptySet()
                            selectedItemIds = emptySet()
                          }
                    },
                    enabled = selectedCount > 0
                  ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
              )
            } else {
              TopAppBar(
                title = { Text("MyWardrobe", fontWeight = FontWeight.Bold) },
                actions = {
                  IconButton(onClick = { isSelectionMode = true }) {
                    Icon(Icons.Default.CheckBox, contentDescription = "Multi-Select")
                  }
                  IconButton(onClick = { showFilterSheet = !showFilterSheet }) {
                    Icon(Icons.Default.FilterList, contentDescription = "Filter & Sort")
                  }
                  IconButton(onClick = { showTaxonomyDialog = true }) {
                    Icon(Icons.Default.Category, contentDescription = "Categories & Materials")
                  }
                  IconButton(onClick = { showNewFolderDialog = true }) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = "New Folder")
                  }
                  IconButton(onClick = {
                    scope.launch {
                      when (val res = AppUpdater.checkForUpdate(context)) {
                        is UpdateCheckResult.UpdateAvailable -> availableRelease = res.release
                        is UpdateCheckResult.UpToDate ->
                          Toast.makeText(context, "Up to date (v${res.currentVersion})", Toast.LENGTH_SHORT).show()
                        is UpdateCheckResult.Error ->
                          Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                      }
                    }
                  }) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = "Check for Updates")
                  }
                }
              )
            }
          },
          floatingActionButton = {
            if (!isSelectionMode) {
              ExtendedFloatingActionButton(
                onClick = {
                  itemToEdit = null
                  showAddItemDialog = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add Clothing") }
              )
            }
          }
  ) { padding ->
    Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp)) {
      OutlinedTextField(
              value = state.filter.searchQuery,
              onValueChange = { q -> viewModel.updateFilter { it.copy(searchQuery = q) } },
              placeholder = { Text("Search clothes or notes...") },
              leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
      )
      Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
        ) {
          TextButton(onClick = { viewModel.navigateToFolder(null) }) { Text("All Wardrobe") }
          state.breadcrumbs.forEach { folder ->
            Text("/", color = MaterialTheme.colorScheme.outline)
            TextButton(onClick = { viewModel.navigateToFolder(folder.id) }) { Text(folder.name) }
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(
                  checked = state.filter.includeSubfolders,
                  onCheckedChange = { checked ->
                    viewModel.updateFilter { it.copy(includeSubfolders = checked) }
                  }
          )
          Text("Sub-folders", style = MaterialTheme.typography.labelSmall)
        }
      }

      if (showFilterSheet) {
        Box(
                modifier =
                        Modifier.fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState())
        ) { FilterSortPanel(state = state, onUpdateFilter = viewModel::updateFilter) }
      }

      LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(bottom = 88.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (state.visibleFolders.isNotEmpty()) {
          item {
            Text(
                    "Folders",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp)
            )
          }
          items(state.visibleFolders, key = { "folder_${it.id}" }) { folder ->
            val isSelected = folder.id in selectedFolderIds
            FolderCard(
              folder = folder,
              isSelectionMode = isSelectionMode,
              isSelected = isSelected,
              onToggleSelect = {
                selectedFolderIds = if (isSelected) selectedFolderIds - folder.id
                else selectedFolderIds + folder.id
              },
              onOpen = { viewModel.navigateToFolder(folder.id) },
              onTogglePin = { viewModel.togglePinFolder(folder) },
              onRename = { folderToRename = folder },
              onChangeColor = { folderToRecolor = folder },
              onMove = { folderToMove = folder },
              onDelete = {
                singleDeletePrompt = "Folder ${folder.name} will be deleted" to {
                  viewModel.deleteFolder(folder)
                }
              }
            )
          }
        }

        item {
          Text(
                  "Clothing Items (${state.visibleItems.size})",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(top = 12.dp)
          )
        }

        if (state.visibleItems.isEmpty()) {
          item {
            Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
            ) {
              Text(
                      "No clothing items here yet. Tap '+ Add Clothing' to get started.",
                      color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        } else {
          items(state.visibleItems, key = { "item_${it.id}" }) { item ->
            val isSelected = item.id in selectedItemIds
            val sub = subTypeMap[item.subtypeId]
            val typeName = typeMap[sub?.typeId]?.name ?: "Unknown"
            val subName = sub?.name ?: "Unknown"
            val material = materialMap[item.materialId]
            val folderName = item.folderId?.let { folderMap[it]?.name } ?: "root"

            ClothingItemCard(
              item = item,
              isSelectionMode = isSelectionMode,
              isSelected = isSelected,
              onToggleSelect = {
                selectedItemIds = if (isSelected) selectedItemIds - item.id
                else selectedItemIds + item.id
              },
              categoryLabel = "$typeName › $subName",
              materialName = material?.name ?: "Unknown",
              swatchPath = material?.swatchImagePath,
              folderLabel = if (state.filter.includeSubfolders) folderName else null,
              onOpenUrl = { url ->
                runCatching {
                  context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
              },
              onEdit = { itemToEdit = item },
              onClickImage = {
                val fullPath = item.fullImagePath?.takeIf { it.isNotBlank() } ?: item.imagePath
                if (!fullPath.isNullOrBlank()) {
                  fullImagePreview = item.name to fullPath
                }
              },
              onMove = { itemToMove = item },
              onDelete = {
                singleDeletePrompt = "Clothing ${item.name} will be deleted" to {
                  viewModel.deleteClothingItem(item)
                }
              }
            )
          }
        }
      }
    }
  }

  if (showNewFolderDialog) {
    CreateFolderDialog(
      onDismiss = { showNewFolderDialog = false },
      onConfirm = { name, colorRgb ->
        viewModel.createFolder(name, colorRgb)
        showNewFolderDialog = false
      }
    )
  }

  folderToRename?.let { folder ->
    FolderNameDialog(
            title = "Rename Folder",
            initialName = folder.name,
            onDismiss = { folderToRename = null },
            onConfirm = { newName ->
              viewModel.renameFolder(folder, newName)
              folderToRename = null
            }
    )
  }

  folderToMove?.let { folder ->
    MoveToFolderDialog(
      title = "Move Folder \"${folder.name}\"",
      allFolders = state.allFolders,
      allItems = state.allItems,
      isAllowed = { destId -> viewModel.canMoveFolderTo(folder.id, destId) },
      onDismiss = { folderToMove = null },
      onSelect = { destId ->
        viewModel.moveFolder(folder, destId)
        folderToMove = null
      }
    )
  }

  itemToMove?.let { item ->
    MoveToFolderDialog(
      title = "Move \"${item.name}\"",
      allFolders = state.allFolders,
      allItems = state.allItems,
      isAllowed = { true },
      onDismiss = { itemToMove = null },
      onSelect = { destId ->
        viewModel.moveClothingItem(item, destId)
        itemToMove = null
      }
    )
  }

  if (showBatchMoveDialog) {
    MoveToFolderDialog(
      title = "Move $selectedCount items",
      allFolders = state.allFolders,
      allItems = state.allItems,
      isAllowed = { destId -> viewModel.canMoveSelectedFoldersTo(selectedFolderIds, destId) },
      onDismiss = { showBatchMoveDialog = false },
      onSelect = { destId ->
        showBatchMoveDialog = false
        val destName = destId?.let { folderMap[it]?.name } ?: "root"
        batchConfirmPrompt = "The $selectedCount items will now move to $destName" to {
          viewModel.moveSelectedElements(selectedFolderIds, selectedItemIds, destId)
          isSelectionMode = false
          selectedFolderIds = emptySet()
          selectedItemIds = emptySet()
        }
      }
    )
  }

  singleDeletePrompt?.let { (msg, onConfirm) ->
    ConfirmActionDialog(
      message = msg,
      onAccept = {
        onConfirm()
        singleDeletePrompt = null
      },
      onCancel = { singleDeletePrompt = null }
    )
  }

  batchConfirmPrompt?.let { (msg, onConfirm) ->
    ConfirmActionDialog(
      message = msg,
      onAccept = {
        onConfirm()
        batchConfirmPrompt = null
      },
      onCancel = { batchConfirmPrompt = null }
    )
  }

  if (showAddItemDialog || itemToEdit != null) {
    AddEditClothingDialog(
      existingItem = itemToEdit,
      defaultFolderId = state.filter.currentFolderId,
      folders = state.allFolders,
      types = state.types,
      subTypes = state.subTypes,
      materials = state.materials,
      onSaveClothingImages = viewModel::saveClothingImages,
      onDismiss = {
        showAddItemDialog = false
        itemToEdit = null
      },
      onSave = { item ->
        viewModel.saveClothingItem(item)
        showAddItemDialog = false
        itemToEdit = null
      }
    )
  }

  if (showTaxonomyDialog) {
    ManageCategoriesDialog(
      types = state.types,
      subTypes = state.subTypes,
      materials = state.materials,
      onAddType = viewModel::addType,
      onUpdateType = viewModel::updateType,
      onDeleteType = viewModel::deleteType,
      onAddSubType = viewModel::addSubType,
      onUpdateSubType = viewModel::updateSubType,
      onDeleteSubType = viewModel::deleteSubType,
      onAddMaterial = viewModel::addMaterialWithBitmap,
      onUpdateMaterial = viewModel::updateMaterial,
      onDeleteMaterial = viewModel::deleteMaterial,
      onDismiss = { showTaxonomyDialog = false }
    )
  }

  availableRelease?.let { release ->
    AlertDialog(
      onDismissRequest = { availableRelease = null },
      title = { Text("Update Available (v${release.versionName})") },
      text = {
        Text(
          release.releaseNotes.ifBlank {
            "A newer version of MyWardrobe is available on GitHub."
          }
        )
      },
      confirmButton = {
        Button(onClick = {
          AppUpdater.downloadAndInstallApk(context, release)
          availableRelease = null
        }) { Text("Download & Install") }
      },
      dismissButton = {
        TextButton(onClick = { availableRelease = null }) { Text("Later") }
      }
    )
  }

  folderToRecolor?.let { folder ->
    HsvColorPickerDialog(
      initialColorRgb = folder.colorRgb ?: AndroidColor.rgb(43, 65, 98),
      onDismiss = { folderToRecolor = null },
      onSelect = { pickedRgb ->
        viewModel.updateFolderColor(folder, pickedRgb)
        folderToRecolor = null
      }
    )
  }

  fullImagePreview?.let { (title, path) ->
    FullImageViewerDialog(
      imagePath = path,
      title = title,
      onDismiss = { fullImagePreview = null }
    )
  }
}

@Composable
private fun FolderCard(
  folder: FolderEntity,
  isSelectionMode: Boolean,
  isSelected: Boolean,
  onToggleSelect: () -> Unit,
  onOpen: () -> Unit,
  onTogglePin: () -> Unit,
  onRename: () -> Unit,
  onChangeColor: () -> Unit,
  onMove: () -> Unit,
  onDelete: () -> Unit
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val folderColor = folder.colorRgb?.let { Color(it) }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = if (isSelectionMode) onToggleSelect else onOpen)
  ) {
    Column {
      if (folderColor != null) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(5.dp)
            .background(folderColor)
        )
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (isSelectionMode) {
          Checkbox(checked = isSelected, onCheckedChange = { onToggleSelect() })
        }
        Icon(
          imageVector = Icons.Default.Folder,
          contentDescription = null,
          tint = folderColor ?: LocalContentColor.current
        )
        Text(
          text = folder.name,
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.weight(1f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        if (folder.isPinned) {
          Icon(
            Icons.Default.PushPin,
            contentDescription = "Pinned",
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary
          )
        }
        Box {
          IconButton(onClick = { menuExpanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Folder Actions")
          }
          DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(
              text = { Text(if (folder.isPinned) "Unpin" else "Pin") },
              onClick = {
                menuExpanded = false
                onTogglePin()
              }
            )
            DropdownMenuItem(
              text = { Text("Rename") },
              onClick = {
                menuExpanded = false
                onRename()
              }
            )
            DropdownMenuItem(
              text = { Text("Change Colour") },
              onClick = {
                menuExpanded = false
                onChangeColor()
              }
            )
            DropdownMenuItem(
              text = { Text("Move to...") },
              onClick = {
                menuExpanded = false
                onMove()
              }
            )
            DropdownMenuItem(
              text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
              onClick = {
                menuExpanded = false
                onDelete()
              }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ClothingItemCard(
  item: ClothingItemEntity,
  isSelectionMode: Boolean,
  isSelected: Boolean,
  onToggleSelect: () -> Unit,
  categoryLabel: String,
  materialName: String,
  swatchPath: String?,
  folderLabel: String?,
  onOpenUrl: (String) -> Unit,
  onEdit: () -> Unit,
  onClickImage: () -> Unit,
  onMove: () -> Unit,
  onDelete: () -> Unit
) {
  val composeColor = Color(item.colorRgb)
  val r = AndroidColor.red(item.colorRgb)
  val g = AndroidColor.green(item.colorRgb)
  val b = AndroidColor.blue(item.colorRgb)
  val margin3px = with(LocalDensity.current) { 3f.toDp() }
  val hasClothingImage = !item.imagePath.isNullOrBlank()

  Card(
    modifier = Modifier
    .fillMaxWidth()
    .then(if (isSelectionMode) Modifier.clickable { onToggleSelect() } else Modifier)
  ) {
    Column {
      Box(
        modifier = Modifier
        .fillMaxWidth()
        .height(8.dp)
        .background(composeColor)
      )
      Box(modifier = Modifier.fillMaxWidth()) {
        if (hasClothingImage) {
          AsyncImage(
            model = File(item.imagePath!!),
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .align(Alignment.TopEnd)
              .padding(top = margin3px, end = margin3px)
              .size(64.dp)
              .clip(RoundedCornerShape(14.dp))
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
              .clickable { onClickImage() }
          )
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(end = if (hasClothingImage) 68.dp else 0.dp)
          ) {
            if (isSelectionMode) {
              Checkbox(checked = isSelected, onCheckedChange = { onToggleSelect() })
            }
            Text(
              text = item.name,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
          }

          Text(
            text = categoryLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = if (hasClothingImage) 68.dp else 0.dp)
          )

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(end = if (hasClothingImage) 68.dp else 0.dp)
          ) {
            AssistChip(
              onClick = {},
              label = { Text("RGB($r, $g, $b)", style = MaterialTheme.typography.labelSmall) },
              leadingIcon = {
                Box(
                  modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(composeColor)
                )
              }
            )

            AssistChip(
              onClick = {},
              label = { Text(materialName, style = MaterialTheme.typography.labelSmall) },
              leadingIcon = if (!swatchPath.isNullOrBlank()) {
                {
                  AsyncImage(
                    model = File(swatchPath),
                    contentDescription = materialName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                      .size(18.dp)
                      .clip(RoundedCornerShape(4.dp))
                  )
                }
              } else null
            )
          }

          if (item.notes.isNotBlank()) {
            Text(item.notes, style = MaterialTheme.typography.bodySmall)
          }

          if (item.storeUrl.startsWith("http://", ignoreCase = true) ||
            item.storeUrl.startsWith("https://", ignoreCase = true)
          ) {
            Text(
              text = "Open Online Store Link ↗",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.clickable { onOpenUrl(item.storeUrl) }
            )
          }

          folderLabel?.let {
            Text(
              text = "Folder: $it",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
          ) {
            TextButton(onClick = onMove) { Text("Move") }
            TextButton(onClick = onEdit) { Text("Edit") }
            TextButton(onClick = onDelete) {
              Text("Delete", color = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    }
  }
}
