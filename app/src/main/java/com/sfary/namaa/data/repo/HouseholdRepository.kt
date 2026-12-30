package com.sfary.namaa.data.repo

import androidx.room.withTransaction
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.dao.ShoppingListRow
import com.sfary.namaa.data.db.entity.ChoreEntity
import com.sfary.namaa.data.db.entity.ChoreLogEntity
import com.sfary.namaa.data.db.entity.FamilyMemberEntity
import com.sfary.namaa.data.db.entity.ShoppingItemEntity
import com.sfary.namaa.data.db.entity.ShoppingListEntity
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.domain.home.Chores
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.MoneyParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/** A chore with whose turn it is. */
data class ChoreView(val chore: ChoreEntity, val assignee: FamilyMemberEntity?, val assignees: List<FamilyMemberEntity>)

class HouseholdRepository(
    private val dbProvider: () -> NamaaDatabase,
    private val finance: FinanceRepository,
    private val time: TimeProvider,
    private val onChanged: () -> Unit = {},
) {
    private val db get() = dbProvider()
    private val dao get() = db.householdDao()

    // ---------------- Shopping ----------------
    fun observeLists(): Flow<List<ShoppingListRow>> = dao.observeLists()
    fun observeItems(listId: Long) = dao.observeItems(listId)
    fun observeFavoriteNames() = dao.observeFavoriteNames()

    suspend fun createList(name: String): Long {
        if (name.isBlank()) throw ValidationException(R.string.error_required)
        return dao.insertList(ShoppingListEntity(name = name.trim(), sortOrder = dao.maxListOrder() + 1, createdAt = time.nowMillis()))
    }

    suspend fun renameList(id: Long, name: String) {
        if (name.isBlank()) throw ValidationException(R.string.error_required)
        dao.list(id)?.let { dao.updateList(it.copy(name = name.trim())) }
    }

    suspend fun deleteList(id: Long) = dao.deleteList(id)

    suspend fun addItem(listId: Long, name: String, quantity: String = "", priceMinor: Long? = null, currency: String? = null): Long {
        if (name.isBlank()) throw ValidationException(R.string.error_required)
        if (priceMinor != null && (priceMinor <= 0 || priceMinor > MoneyParser.MAX_MINOR || currency == null || !CurrencyRules.isKnown(currency))) throw ValidationException(R.string.fin_error_amount)
        dao.list(listId) ?: throw ValidationException(R.string.error_generic)
        return dao.insertItem(ShoppingItemEntity(listId = listId, name = name.trim(), quantity = quantity.trim(), priceMinor = priceMinor,
            currency = if (priceMinor == null) null else currency, sortOrder = dao.maxItemOrder(listId) + 1, createdAt = time.nowMillis()))
    }

    suspend fun setChecked(itemId: Long, checked: Boolean) { dao.item(itemId)?.let { dao.updateItem(it.copy(isChecked = checked)) } }
    suspend fun setFavorite(itemId: Long, favorite: Boolean) { dao.item(itemId)?.let { dao.updateItem(it.copy(isFavorite = favorite)) } }
    suspend fun deleteItem(itemId: Long) = dao.deleteItem(itemId)

    /** Removes bought items; favorites stay in the list, unticked, ready for next time. */
    suspend fun clearBought(listId: Long) = db.withTransaction { dao.deleteCheckedNonFavorites(listId); dao.uncheckAll(listId) }

    /**
     * Records what was paid for the ticked items as one expense in [accountId] (its currency),
     * then clears the bought items. Returns the transaction id.
     */
    suspend fun recordPurchase(listId: Long, accountId: Long, amountMinor: Long, categoryId: Long?, date: LocalDate = time.today()): Long {
        val list = dao.list(listId) ?: throw ValidationException(R.string.error_generic)
        val tx = db.withTransaction {
            val id = finance.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = amountMinor, accountId = accountId, date = date, categoryId = categoryId, description = list.name))
            clearBought(listId)
            id
        }
        return tx
    }

    // ---------------- Chores ----------------
    fun observeChores(): Flow<List<ChoreView>> = combine(dao.observeChores(), db.familyDao().observeMembers()) { chores, members ->
        val byId = members.associateBy { it.id }
        chores.map { c ->
            val people = Chores.idsFromText(c.assignees).mapNotNull(byId::get)
            ChoreView(c, Chores.assignee(people, c.rotationIndex), people)
        }
    }

    fun observeLogs(choreId: Long) = dao.observeLogs(choreId)
    suspend fun chore(id: Long) = dao.chore(id)

    suspend fun saveChore(c: ChoreEntity): Long {
        if (c.title.isBlank()) throw ValidationException(R.string.error_required)
        if (c.interval !in 1..365) throw ValidationException(R.string.med_error_units)
        val now = time.nowMillis()
        val clean = c.copy(title = c.title.trim(), notes = c.notes.trim(), assignees = Chores.idsToText(Chores.idsFromText(c.assignees)))
        val id = if (c.id == 0L) dao.insertChore(clean.copy(anchorDate = clean.nextDue, createdAt = now, updatedAt = now))
        else {
            val old = dao.chore(c.id) ?: throw ValidationException(R.string.error_generic)
            val anchor = if (old.nextDue != clean.nextDue || old.freq != clean.freq || old.interval != clean.interval) clean.nextDue else old.anchorDate
            dao.updateChore(clean.copy(anchorDate = anchor, createdAt = old.createdAt, updatedAt = now)); c.id
        }
        onChanged()
        return id
    }

    suspend fun deleteChore(id: Long) { dao.deleteChore(id); onChanged() }

    /** Marks the chore done today by whoever's turn it is, passes the turn on and sets the next date. */
    suspend fun markDone(id: Long, doneOn: LocalDate = time.today()): LocalDate {
        val next = db.withTransaction {
            val c = dao.chore(id) ?: throw ValidationException(R.string.error_generic)
            val ids = Chores.idsFromText(c.assignees)
            val who = Chores.assignee(ids, c.rotationIndex)?.takeIf { db.familyDao().member(it) != null }
            dao.insertLog(ChoreLogEntity(choreId = c.id, doneOn = doneOn, memberId = who, createdAt = time.nowMillis()))
            val next = Chores.nextDue(c.anchorDate, c.freq, c.interval, c.nextDue, doneOn)
            dao.updateChore(c.copy(nextDue = next, rotationIndex = Chores.nextInRotation(c.rotationIndex, ids.size) ?: 0, updatedAt = time.nowMillis()))
            next
        }
        onChanged()
        return next
    }
}
