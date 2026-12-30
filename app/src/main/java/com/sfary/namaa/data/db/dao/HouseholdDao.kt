package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.sfary.namaa.data.db.entity.ChoreEntity
import com.sfary.namaa.data.db.entity.ChoreLogEntity
import com.sfary.namaa.data.db.entity.ShoppingItemEntity
import com.sfary.namaa.data.db.entity.ShoppingListEntity
import kotlinx.coroutines.flow.Flow

data class ShoppingListRow(@Embedded val list: ShoppingListEntity, val remaining: Int, val total: Int)

@Dao
interface HouseholdDao {
    @Query(
        """
        SELECT l.*, (SELECT COUNT(*) FROM shopping_items i WHERE i.listId = l.id AND i.isChecked = 0) AS remaining,
               (SELECT COUNT(*) FROM shopping_items i WHERE i.listId = l.id) AS total
        FROM shopping_lists l ORDER BY l.sortOrder, l.id
        """,
    )
    fun observeLists(): Flow<List<ShoppingListRow>>
    @Query("SELECT * FROM shopping_lists WHERE id = :id") suspend fun list(id: Long): ShoppingListEntity?
    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM shopping_lists") suspend fun maxListOrder(): Int
    @Insert suspend fun insertList(l: ShoppingListEntity): Long
    @Update suspend fun updateList(l: ShoppingListEntity)
    @Query("DELETE FROM shopping_lists WHERE id = :id") suspend fun deleteList(id: Long)

    @Query("SELECT * FROM shopping_items WHERE listId = :listId ORDER BY isChecked, sortOrder, id") fun observeItems(listId: Long): Flow<List<ShoppingItemEntity>>
    @Query("SELECT * FROM shopping_items WHERE listId = :listId") suspend fun items(listId: Long): List<ShoppingItemEntity>
    @Query("SELECT * FROM shopping_items WHERE id = :id") suspend fun item(id: Long): ShoppingItemEntity?
    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM shopping_items WHERE listId = :listId") suspend fun maxItemOrder(listId: Long): Int
    @Insert suspend fun insertItem(i: ShoppingItemEntity): Long
    @Update suspend fun updateItem(i: ShoppingItemEntity)
    @Query("DELETE FROM shopping_items WHERE id = :id") suspend fun deleteItem(id: Long)
    @Query("DELETE FROM shopping_items WHERE listId = :listId AND isChecked = 1 AND isFavorite = 0") suspend fun deleteCheckedNonFavorites(listId: Long)
    @Query("UPDATE shopping_items SET isChecked = 0 WHERE listId = :listId AND isChecked = 1") suspend fun uncheckAll(listId: Long)
    /** Favorite item names from every list, for quick adding. */
    @Query("SELECT DISTINCT name FROM shopping_items WHERE isFavorite = 1 ORDER BY name COLLATE NOCASE LIMIT 30") fun observeFavoriteNames(): Flow<List<String>>

    @Query("SELECT * FROM chores ORDER BY isActive DESC, nextDue, title COLLATE NOCASE") fun observeChores(): Flow<List<ChoreEntity>>
    @Query("SELECT * FROM chores WHERE isActive = 1") suspend fun activeChores(): List<ChoreEntity>
    @Query("SELECT * FROM chores WHERE id = :id") suspend fun chore(id: Long): ChoreEntity?
    @Insert suspend fun insertChore(c: ChoreEntity): Long
    @Update suspend fun updateChore(c: ChoreEntity)
    @Query("DELETE FROM chores WHERE id = :id") suspend fun deleteChore(id: Long)
    @Insert suspend fun insertLog(l: ChoreLogEntity): Long
    @Query("SELECT * FROM chore_logs WHERE choreId = :choreId ORDER BY doneOn DESC, id DESC LIMIT :limit") fun observeLogs(choreId: Long, limit: Int = 20): Flow<List<ChoreLogEntity>>
}
