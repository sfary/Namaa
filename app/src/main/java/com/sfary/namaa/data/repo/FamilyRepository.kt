package com.sfary.namaa.data.repo

import androidx.room.withTransaction
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.entity.FamilyMemberEntity
import com.sfary.namaa.data.db.entity.GiftIdeaEntity
import com.sfary.namaa.data.db.entity.OccasionEntity
import com.sfary.namaa.data.db.entity.OccasionType
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.domain.family.Occasions
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.MoneyParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

enum class UpcomingKind { BIRTHDAY, ANNIVERSARY, OCCASION }

/** The next date of a birthday or occasion. [years] is the age or anniversary number when the original year is known. */
data class UpcomingOccasion(
    val kind: UpcomingKind,
    val sourceId: Long,
    val title: String,
    val memberName: String?,
    val date: LocalDate,
    val next: LocalDate,
    val years: Int?,
    val daysUntil: Long,
    val remindDaysBefore: Int,
)

class FamilyRepository(
    private val dbProvider: () -> NamaaDatabase,
    private val links: LinkRepository,
    private val time: TimeProvider,
    private val onChanged: () -> Unit = {},
) {
    private val db get() = dbProvider()
    private val dao get() = db.familyDao()

    // ---------------- Members ----------------
    fun observeMembers(): Flow<List<FamilyMemberEntity>> = dao.observeMembers()
    suspend fun member(id: Long) = dao.member(id)

    suspend fun saveMember(m: FamilyMemberEntity): Long {
        if (m.name.isBlank()) throw ValidationException(R.string.error_required)
        if (m.birthDate != null && m.birthDate.isAfter(time.today())) throw ValidationException(R.string.fam_error_birth)
        val now = time.nowMillis()
        val clean = m.copy(name = m.name.trim(), notes = m.notes.trim())
        val id = if (m.id == 0L) dao.insertMember(clean.copy(createdAt = now, updatedAt = now))
        else { dao.updateMember(clean.copy(createdAt = dao.member(m.id)?.createdAt ?: now, updatedAt = now)); m.id }
        onChanged()
        return id
    }

    /** Their gift ideas go with them; their occasions and linked documents are kept, unlinked. */
    suspend fun deleteMember(id: Long) {
        db.withTransaction { links.removeAllFor(OwnerType.MEMBER, id); dao.deleteMember(id) }
        onChanged()
    }

    // ---------------- Occasions ----------------
    fun observeOccasions(): Flow<List<OccasionEntity>> = dao.observeOccasions()
    suspend fun occasion(id: Long) = dao.occasion(id)

    suspend fun saveOccasion(o: OccasionEntity): Long {
        if (o.title.isBlank()) throw ValidationException(R.string.error_required)
        if (o.remindDaysBefore !in 0..60) throw ValidationException(R.string.sub_error_remind_days)
        if (o.budgetMinor != null && (o.budgetMinor <= 0 || o.budgetMinor > MoneyParser.MAX_MINOR || o.currency == null || !CurrencyRules.isKnown(o.currency))) {
            throw ValidationException(R.string.fin_error_amount)
        }
        if (o.memberId != null && dao.member(o.memberId) == null) throw ValidationException(R.string.error_generic)
        val now = time.nowMillis()
        val clean = o.copy(title = o.title.trim(), notes = o.notes.trim(), currency = if (o.budgetMinor == null) null else o.currency)
        val id = if (o.id == 0L) dao.insertOccasion(clean.copy(createdAt = now, updatedAt = now))
        else { dao.updateOccasion(clean.copy(createdAt = dao.occasion(o.id)?.createdAt ?: now, updatedAt = now)); o.id }
        onChanged()
        return id
    }

    suspend fun deleteOccasion(id: Long) { dao.deleteOccasion(id); onChanged() }

    // ---------------- Gift ideas ----------------
    fun observeGifts(memberId: Long? = null, occasionId: Long? = null) = dao.observeGifts(memberId, occasionId)

    suspend fun addGift(title: String, memberId: Long?, occasionId: Long?, priceMinor: Long? = null, currency: String? = null): Long {
        if (title.isBlank()) throw ValidationException(R.string.error_required)
        if (memberId == null && occasionId == null) throw ValidationException(R.string.error_generic)
        if (priceMinor != null && (priceMinor <= 0 || currency == null || !CurrencyRules.isKnown(currency))) throw ValidationException(R.string.fin_error_amount)
        return dao.insertGift(GiftIdeaEntity(memberId = memberId, occasionId = occasionId, title = title.trim(), priceMinor = priceMinor,
            currency = if (priceMinor == null) null else currency, createdAt = time.nowMillis()))
    }

    suspend fun setBought(id: Long, bought: Boolean) { dao.gift(id)?.let { dao.updateGift(it.copy(isBought = bought)) } }
    suspend fun deleteGift(id: Long) = dao.deleteGift(id)

    // ---------------- Upcoming ----------------
    /** Birthdays and occasions happening within [days] days from today, soonest first. */
    fun observeUpcoming(days: Long = 60): Flow<List<UpcomingOccasion>> =
        combine(dao.observeMembers(), dao.observeOccasions()) { members, occasions -> upcoming(members, occasions, time.today(), days) }

    suspend fun upcoming(today: LocalDate, days: Long): List<UpcomingOccasion> = upcoming(dao.members(), dao.occasions(), today, days)

    companion object {
        /** Birthdays are reminded this many days before, and on the day. */
        const val BIRTHDAY_REMIND_DAYS = 3

        fun upcoming(members: List<FamilyMemberEntity>, occasions: List<OccasionEntity>, today: LocalDate, days: Long): List<UpcomingOccasion> {
            val names = members.associate { it.id to it.name }
            val birthdays = members.mapNotNull { m ->
                val birth = m.birthDate ?: return@mapNotNull null
                val next = Occasions.next(birth, today) ?: return@mapNotNull null
                UpcomingOccasion(UpcomingKind.BIRTHDAY, m.id, m.name, m.name, birth, next, Occasions.years(birth, next), Occasions.daysUntil(today, next), BIRTHDAY_REMIND_DAYS)
            }
            val others = occasions.mapNotNull { o ->
                val next = Occasions.next(o.date, today, o.yearly) ?: return@mapNotNull null
                val kind = if (o.type == OccasionType.ANNIVERSARY) UpcomingKind.ANNIVERSARY else UpcomingKind.OCCASION
                UpcomingOccasion(kind, o.id, o.title, o.memberId?.let(names::get), o.date, next, if (o.yearly) Occasions.years(o.date, next) else null,
                    Occasions.daysUntil(today, next), o.remindDaysBefore)
            }
            return (birthdays + others).filter { it.daysUntil <= days }.sortedWith(compareBy({ it.next }, { it.title }))
        }
    }
}
