package com.kitabikeeda.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    @Query("SELECT * FROM library_books ORDER BY COALESCE(lastReadAt, addedAt) DESC")
    fun observeAll(): Flow<List<LibraryBookEntity>>

    @Query("SELECT * FROM library_books WHERE id = :bookId LIMIT 1")
    fun observeById(bookId: String): Flow<LibraryBookEntity?>

    @Query("SELECT * FROM library_books WHERE id = :bookId LIMIT 1")
    suspend fun getById(bookId: String): LibraryBookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LibraryBookEntity)

    @Query("DELETE FROM library_books WHERE id = :bookId")
    suspend fun deleteById(bookId: String)

    @Query(
        "UPDATE library_books SET shelfStatus = :status WHERE id = :bookId"
    )
    suspend fun updateShelfStatus(bookId: String, status: String)

    @Query(
        "UPDATE library_books SET collectionsJson = :collectionsJson WHERE id = :bookId"
    )
    suspend fun updateCollections(bookId: String, collectionsJson: String)

    @Query(
        """
        UPDATE library_books 
        SET currentChapterIndex = :chapterIndex,
            totalChapters = :totalChapters,
            chapterScrollRatio = :scrollRatio,
            overallProgress = :overallProgress,
            lastReadAt = :lastReadAt
        WHERE id = :bookId
        """
    )
    suspend fun updateProgress(
        bookId: String,
        chapterIndex: Int,
        totalChapters: Int,
        scrollRatio: Float,
        overallProgress: Float,
        lastReadAt: Long,
    )

    @Query(
        """
        UPDATE library_books
        SET localFilePath = :localPath,
            localFormat = :format
        WHERE id = :bookId
        """
    )
    suspend fun updateLocalFile(bookId: String, localPath: String?, format: String?)

    @Query("UPDATE library_books SET localFilePath = NULL, localFormat = NULL")
    suspend fun clearAllLocalFiles()
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY createdAt DESC")
    fun observeForBook(bookId: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    suspend fun deleteById(bookmarkId: Long)
}

@Dao
interface SourceDao {
    @Query("SELECT * FROM sources ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<SourceConfigEntity>>

    @Query("SELECT * FROM sources ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<SourceConfigEntity>

    @Query("SELECT * FROM sources WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SourceConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SourceConfigEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entities: List<SourceConfigEntity>)

    @Query("UPDATE sources SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM sources WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustom(id: String)
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY name ASC")
    fun observeAll(): Flow<List<CollectionEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: CollectionEntity)

    @Query("DELETE FROM collections WHERE name = :name")
    suspend fun delete(name: String)
}
