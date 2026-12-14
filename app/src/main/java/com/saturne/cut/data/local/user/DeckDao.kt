package com.saturne.cut.data.local.user

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DeckDao {

    @Query("SELECT * FROM decks ORDER BY created_at ASC, id ASC")
    fun observeDecks(): Flow<List<DeckEntity>>

    @Query("SELECT * FROM decks ORDER BY created_at ASC, id ASC")
    suspend fun allDecks(): List<DeckEntity>

    @Query("SELECT * FROM decks WHERE id = :id")
    suspend fun byId(id: Long): DeckEntity?

    @Query("SELECT COUNT(*) FROM decks")
    suspend fun count(): Int

    @Insert
    suspend fun insert(deck: DeckEntity): Long

    @Update
    suspend fun update(deck: DeckEntity)

    @Query("SELECT COUNT(*) FROM decks WHERE is_active = 1")
    suspend fun activeCount(): Int

    @Query("UPDATE decks SET is_active = (id = :id)")
    suspend fun setActive(id: Long)

    /** Changement de compte : les decks du compte précédent disparaissent (ils sont recréés vides à l'ouverture). */
    @Query("DELETE FROM decks")
    suspend fun deleteAll()
}
