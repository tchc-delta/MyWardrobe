package com.mywardrobe.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "folders",
  indices = [Index(value = ["parent_id"])]
)
data class FolderEntity(
  @PrimaryKey(autoGenerate = true)
  @ColumnInfo(name = "folder_id") val id: Long = 0,
  val name: String,
  @ColumnInfo(name = "parent_id") val parentId: Long? = null,
  @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
  @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
  @ColumnInfo(name = "color_rgb")
  val colorRgb: Int? = null
)

@Entity(tableName = "clothing_types")
data class ClothingTypeEntity(
  @PrimaryKey(autoGenerate = true)
  @ColumnInfo(name = "type_id") val id: Long = 0,
  val name: String,
  @ColumnInfo(name = "is_custom") val isCustom: Boolean = false
)

@Entity(
  tableName = "clothing_subtypes",
  foreignKeys = [
    ForeignKey(
      entity = ClothingTypeEntity::class,
      parentColumns = ["type_id"],
      childColumns = ["type_id"],
      onDelete = ForeignKey.CASCADE
    )
  ],
  indices = [Index(value = ["type_id"])]
)
data class ClothingSubTypeEntity(
  @PrimaryKey(autoGenerate = true)
  @ColumnInfo(name = "subtype_id") val id: Long = 0,
  @ColumnInfo(name = "type_id") val typeId: Long,
  val name: String,
  @ColumnInfo(name = "is_custom") val isCustom: Boolean = false
)

@Entity(tableName = "materials")
data class MaterialEntity(
  @PrimaryKey(autoGenerate = true)
  @ColumnInfo(name = "material_id") val id: Long = 0,
  val name: String,
  @ColumnInfo(name = "swatch_image_path") val swatchImagePath: String? = null,
  @ColumnInfo(name = "is_custom") val isCustom: Boolean = false
)

@Entity(
  tableName = "clothing_items",
  foreignKeys = [
    ForeignKey(
      entity = FolderEntity::class,
      parentColumns = ["folder_id"],
      childColumns = ["folder_id"],
      onDelete = ForeignKey.SET_NULL
    ),
    ForeignKey(
      entity = ClothingSubTypeEntity::class,
      parentColumns = ["subtype_id"],
      childColumns = ["subtype_id"],
      onDelete = ForeignKey.RESTRICT
    ),
    ForeignKey(
      entity = MaterialEntity::class,
      parentColumns = ["material_id"],
      childColumns = ["material_id"],
      onDelete = ForeignKey.RESTRICT
    )
  ],
  indices = [
    Index(value = ["folder_id"]),
    Index(value = ["subtype_id"]),
    Index(value = ["material_id"])
  ]
)
data class ClothingItemEntity(
  @PrimaryKey(autoGenerate = true)
  @ColumnInfo(name = "item_id") val id: Long = 0,
  val name: String,
  @ColumnInfo(name = "folder_id") val folderId: Long? = null,
  @ColumnInfo(name = "subtype_id") val subtypeId: Long,
  @ColumnInfo(name = "material_id") val materialId: Long,
  @ColumnInfo(name = "color_rgb") val colorRgb: Int, // Packed 0xFFRRGGBB
  val notes: String = "",
  @ColumnInfo(name = "store_url") val storeUrl: String = "",
  @ColumnInfo(name = "image_path")
  val imagePath: String? = null,
  @ColumnInfo(name = "full_image_path")
  val fullImagePath: String? = null
)
