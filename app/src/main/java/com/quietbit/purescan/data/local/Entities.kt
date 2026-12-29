package com.quietbit.purescan.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.quietbit.purescan.domain.model.Folder
import com.quietbit.purescan.domain.model.ScannedDocument
import com.quietbit.purescan.domain.model.Tag

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val createdAt: Long
)

@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["folderId"]), Index(value = ["title"]), Index(value = ["updatedAt"])]
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val filePath: String,
    val thumbnailPath: String?,
    val pageCount: Int,
    val sizeBytes: Long,
    val folderId: Long?,
    val isEncrypted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val publicUri: String? = null,
    val publicPath: String? = null
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String
)

@Entity(
    tableName = "document_tags",
    primaryKeys = ["documentId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["documentId"]), Index(value = ["tagId"])]
)
data class DocumentTagCrossRef(
    val documentId: Long,
    val tagId: Long
)

data class DocumentWithTags(
    @Embedded val document: DocumentEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = DocumentTagCrossRef::class,
            parentColumn = "documentId",
            entityColumn = "tagId"
        )
    )
    val tags: List<TagEntity>
) {
    fun toDomain(): ScannedDocument = ScannedDocument(
        id = document.id,
        title = document.title,
        filePath = document.filePath,
        thumbnailPath = document.thumbnailPath,
        pageCount = document.pageCount,
        sizeBytes = document.sizeBytes,
        folderId = document.folderId,
        isEncrypted = document.isEncrypted,
        createdAt = document.createdAt,
        updatedAt = document.updatedAt,
        publicUri = document.publicUri,
        publicPath = document.publicPath,
        tags = tags.map { Tag(id = it.id, name = it.name) }
    )
}

data class FolderWithCountTuple(
    val id: Long,
    val name: String,
    val createdAt: Long,
    @ColumnInfo(name = "documentCount")
    val documentCount: Int
) {
    fun toDomain(): Folder = Folder(
        id = id,
        name = name,
        createdAt = createdAt,
        documentCount = documentCount
    )
}

fun ScannedDocument.toEntity(): DocumentEntity = DocumentEntity(
    id = id,
    title = title,
    filePath = filePath,
    thumbnailPath = thumbnailPath,
    pageCount = pageCount,
    sizeBytes = sizeBytes,
    folderId = folderId,
    isEncrypted = isEncrypted,
    createdAt = createdAt,
    updatedAt = updatedAt,
    publicUri = publicUri,
    publicPath = publicPath
)
