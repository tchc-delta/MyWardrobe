package com.mywardrobe.app.ui

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
  
  var showNewFolderDialog by remember { mutableStateOf(false) }
  var folderToRename by remember { mutableStateOf<FolderEntity?>(null) }
  var folderToMove by remember { mutableStateOf<FolderEntity?>(null) }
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
      TopAppBar(
        title = { Text("MyWardrobe", fontWeight = FontWeight.Bold) },
        actions = {
          IconButton(onClick = { showFilterSheet = !showFilterSheet }) {
            Icon(Icons.Default.FilterList, contentDescription = "Filter & Sort")
          }
          IconButton(onClick = { showTaxonomyDialog = true }) {
            Icon(Icons.Default.Category, contentDescription = "Categories & Materials")
          }
          IconButton(onClick = { showNewFolderDialog = true }) {
            Icon(Icons.Default.CreateNewFolder, contentDescription = "New Folder")
          }
        }
      )
    },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = { showAddItemDialog = true },
        icon = { Icon(Icons.Default.Add, contentDescription = null) },
        text = { Text("Add Clothing") }
      )
    }
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .padding(horizontal = 12.dp)
    ) {
      OutlinedTextField(
        value = state.filter.searchQuery,
        onValueChange = { q -> viewModel.updateFilter { it.copy(searchQuery = q) } },
        placeholder = { Text("Search clothes or notes...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 6.dp)
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          modifier = Modifier
            .weight(1f)
            .horizontalScroll(rememberScrollState()),
          verticalAlignment = Alignment.CenterVertically
        ) {
          TextButton(onClick = { viewModel.navigateToFolder(null) }) {
            Text("All Wardrobe")
          }
          state.breadcrumbs.forEach { folder ->
            Text("/", color = MaterialTheme.colorScheme.outline)
            TextButton(onClick = { viewModel.navigateToFolder(folder.id) }) {
              Text(folder.name)
            }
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
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp)
            .verticalScroll(rememberScrollState())
        ) {
          FilterSortPanel(
            state = state,
            onUpdateFilter = viewModel::updateFilter
          )
        }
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
            FolderCard(
              folder = folder,
              onOpen = { viewModel.navigateToFolder(folder.id) },
              onTogglePin = { viewModel.togglePinFolder(folder) },
              onRename = { folderToRename = folder },
              onMove = { folderToMove = folder },
              onDelete = { viewModel.deleteFolder(folder) }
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
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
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
            val sub = subTypeMap[item.subtypeId]
            val typeName = typeMap[sub?.typeId]?.name ?: "Unknown"
            val subName = sub?.name ?: "Unknown"
            val material = materialMap[item.materialId]
            val folderName = item.folderId?.let { folderMap[it]?.name } ?: "All Wardrobe"
            
            ClothingItemCard(
              item = item,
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
              onMove = { itemToMove = item },
              onDelete = { viewModel.deleteClothingItem(item) }
            )
          }
        }
      }
    }
  }
  
  if (showNewFolderDialog) {
    FolderNameDialog(
      title = "New Folder",
      initialName = "",
      onDismiss = { showNewFolderDialog = false },
      onConfirm = { name ->
        viewModel.createFolder(name)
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
      isAllowed = { true },
      onDismiss = { itemToMove = null },
      onSelect = { destId ->
        viewModel.moveClothingItem(item, destId)
        itemToMove = null
      }
    )
  }
  
    if (showAddItemDialog || itemToEdit != null) {
    AddEditClothingDialog(
      existingItem = itemToEdit,
      defaultFolderId = state.filter.currentFolderId,
      types = state.types,
      subTypes = state.subTypes,
      materials = state.materials,
      folders = state.allFolders,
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
      onAddSubType = viewModel::addSubType,
      onAddMaterial = viewModel::addMaterial,
      onDismiss = { showTaxonomyDialog = false }
    )
  }
}

@Composable
private fun FolderCard(
  folder: FolderEntity,
  onOpen: () -> Unit,
  onTogglePin: () -> Unit,
  onRename: () -> Unit,
  onMove: () -> Unit,
  onDelete: () -> Unit
) {
  var menuExpanded by remember { mutableStateOf(false) }
  
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onOpen),
    colors = CardDefaults.cardColors(
      containerColor = if (folder.isPinned)
        MaterialTheme.colorScheme.secondaryContainer
      else
        MaterialTheme.colorScheme.surfaceVariant
    )
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(Icons.Default.Folder, contentDescription = null)
      Spacer(Modifier.width(10.dp))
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
            onClick = { menuExpanded = false; onTogglePin() }
          )
          DropdownMenuItem(
            text = { Text("Rename") },
            onClick = { menuExpanded = false; onRename() }
          )
          DropdownMenuItem(
            text = { Text("Move to...") },
            onClick = { menuExpanded = false; onMove() }
          )
          DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            onClick = { menuExpanded = false; onDelete() }
          )
        }
      }
    }
  }
}

@Composable
private fun ClothingItemCard(
  item: ClothingItemEntity,
  categoryLabel: String,
  materialName: String,
  swatchPath: String?,
  folderLabel: String?,
  onOpenUrl: (String) -> Unit,
  onEdit: () -> Unit,
  onMove: () -> Unit,
  onDelete: () -> Unit
) {
  val r = AndroidColor.red(item.colorRgb)
  val g = AndroidColor.green(item.colorRgb)
  val b = AndroidColor.blue(item.colorRgb)
  val composeColor = Color(r, g, b)
  
  Card(modifier = Modifier.fillMaxWidth()) {
    Column {
      Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(8.dp)
        .background(composeColor)
      )
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(categoryLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(composeColor)
                .border(1.dp, Color.Gray, CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text("RGB($r, $g, $b)", style = MaterialTheme.typography.labelMedium)
          }
          
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (!swatchPath.isNullOrBlank()) {
              AsyncImage(
                model = File(swatchPath),
                contentDescription = materialName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(22.dp)
                  .clip(RoundedCornerShape(4.dp))
              )
              Spacer(Modifier.width(6.dp))
            }
            Text(materialName, style = MaterialTheme.typography.labelMedium)
          }
        }
        
        if (item.notes.isNotBlank()) {
          Text(item.notes, style = MaterialTheme.typography.bodySmall)
        }
        
        if (item.storeUrl.startsWith("http://") || item.storeUrl.startsWith("https://")) {
          Text(
            text = "Open Online Store Link ↗",
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.clickable { onOpenUrl(item.storeUrl) }
          )
        }
        
        if (folderLabel != null) {
          Text("Folder: $folderLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
