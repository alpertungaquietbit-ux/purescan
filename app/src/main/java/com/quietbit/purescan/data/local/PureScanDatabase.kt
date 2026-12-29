package com.quietbit.purescan.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface PureScanDao {

    @Transaction
    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    fun observeAllDocumentsWithTags(): Flow<List<DocumentWithTags>>

    @Transaction
    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    suspend fun getAllDocumentsSnapshot(): List<DocumentWithTags>

    @Transaction
    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getDocumentWithTagsById(id: Long): DocumentWithTags?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(entity: DocumentEntity): Long

    @Update
    suspend fun updateDocument(entity: DocumentEntity)

    @Query("UPDATE documents SET title = :newTitle, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameDocument(id: Long, newTitle: String, updatedAt: Long)

    @Query("UPDATE documents SET folderId = :folderId, updatedAt = :updatedAt WHERE id = :documentId")
    suspend fun moveDocumentToFolder(documentId: Long, folderId: Long?, updatedAt: Long)

    @Query("UPDATE documents SET publicUri = :publicUri, publicPath = :publicPath WHERE id = :id")
    suspend fun updateDocumentPublicExport(id: Long, publicUri: String?, publicPath: String?)

    @Query("SELECT name FROM folders WHERE id = :id LIMIT 1")
    suspend fun getFolderNameById(id: Long): String?

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteDocumentById(id: Long)

    @Query(
        """
        SELECT f.id, f.name, f.createdAt, COUNT(d.id) AS documentCount
        FROM folders f
        LEFT JOIN documents d ON d.folderId = f.id
        GROUP BY f.id
        ORDER BY f.name COLLATE NOCASE ASC
        """
    )
    fun observeFoldersWithCount(): Flow<List<FolderWithCountTuple>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Query("UPDATE folders SET name = :newName WHERE id = :id")
    suspend fun renameFolder(id: Long, newName: String)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolderById(id: Long)

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    suspend fun getTagByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Query("DELETE FROM document_tags WHERE documentId = :documentId")
    suspend fun clearTagsForDocument(documentId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDocumentTagCrossRef(ref: DocumentTagCrossRef)
}

@Database(
    entities = [
        DocumentEntity::class,
        FolderEntity::class,
        TagEntity::class,
        DocumentTagCrossRef::class
    ],
    version = 2,
    exportSchema = true
)
abstract class PureScanDatabase : RoomDatabase() {
    abstract fun pureScanDao(): PureScanDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN publicUri TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE documents ADD COLUMN publicPath TEXT DEFAULT NULL")
            }
        }
    }
}
