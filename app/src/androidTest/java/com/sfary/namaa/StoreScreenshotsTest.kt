package com.sfary.namaa

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sfary.namaa.adhkar.AdhkarContent
import com.sfary.namaa.adhkar.AdhkarSessionKind
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.db.entity.ChoreEntity
import com.sfary.namaa.data.db.entity.DhikrGoalEntity
import com.sfary.namaa.data.db.entity.DhikrPeriod
import com.sfary.namaa.data.db.entity.FamilyMemberEntity
import com.sfary.namaa.data.db.entity.GoalCategory
import com.sfary.namaa.data.db.entity.GoalEntity
import com.sfary.namaa.data.db.entity.MedicationEntity
import com.sfary.namaa.data.db.entity.OccasionEntity
import com.sfary.namaa.data.db.entity.OccasionType
import com.sfary.namaa.data.db.entity.Relation
import com.sfary.namaa.data.db.entity.SubscriptionEntity
import com.sfary.namaa.data.db.entity.TaskEntity
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.TransactionInput
import com.sfary.namaa.data.repo.text
import com.sfary.namaa.data.settings.DashboardCard
import com.sfary.namaa.domain.home.ChoreFreq
import com.sfary.namaa.domain.subscriptions.Cycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Captures the Google Play screenshots from the real app with sample data. It runs only when CI
 * passes `-e storeLocale ar|en` (store-screenshots workflow, on a freshly cleared app); in the
 * normal test run it is skipped. The sample data exists only in this test, never in the app.
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshotsTest {
    private val locale: String? = InstrumentationRegistry.getArguments().getString("storeLocale")
    private val app get() = ApplicationProvider.getApplicationContext<NamaaApp>()

    private val screens = listOf(
        "01-home" to "namaa://home",
        "02-dhikr-counter" to "namaa://adhkar/counter",
        "03-morning-adhkar" to "namaa://adhkar/session/MORNING",
        "04-finance" to "namaa://finance",
        "05-medications" to "namaa://medications",
        "06-subscriptions" to "namaa://subscriptions",
        "07-family" to "namaa://family",
        "08-household" to "namaa://household",
    )

    @Test fun captureStoreScreenshots() {
        assumeTrue("Runs only for store screenshots", locale == "ar" || locale == "en")
        val ar = locale == "ar"
        // The language is set beforehand by the script; stop rather than capture the wrong language.
        val actual = app.resources.configuration.locales[0].language
        check(actual == locale) { "App runs in '$actual', expected '$locale'" }
        runBlocking { seed(ar) }
        val dir = File(app.filesDir, "store/$locale").apply { deleteRecursively(); mkdirs() }
        screens.forEach { (name, link) ->
            ActivityScenario.launch<MainActivity>(Intent(Intent.ACTION_VIEW, Uri.parse(link), app, MainActivity::class.java)).use { sc ->
                Thread.sleep(SETTLE_MS) // database check, first frame and list animations
                sc.onActivity { a -> check(a.resources.configuration.locales[0].language == locale) { "Screen shown in ${a.resources.configuration.locales[0]}, expected $locale" } }
                val bmp: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
                FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    private fun t(ar: Boolean, arabic: String, english: String) = if (ar) arabic else english

    private suspend fun seed(ar: Boolean) {
        val c = app.container
        val today = c.time.today()
        val cur = if (ar) "SAR" else "USD"
        c.settingsRepository.update {
            it.copy(
                primaryCurrency = cur, currencyInitialized = true,
                dashboardCards = listOf(DashboardCard.FINANCE, DashboardCard.ADHKAR, DashboardCard.MEDICATIONS, DashboardCard.TASKS, DashboardCard.FAMILY,
                    DashboardCard.SUBSCRIPTIONS, DashboardCard.HOUSEHOLD, DashboardCard.GOALS, DashboardCard.APPOINTMENTS, DashboardCard.BILLS,
                    DashboardCard.PROJECTS, DashboardCard.DOCUMENTS, DashboardCard.HABITS),
                notifyAdhkar = false, notifyMedications = false, notifyFamily = false, notifyHome = false, notifyFinance = false, notifyTasks = false,
            )
        }

        // Finance
        val fin = c.financeRepository
        val cats = fin.observeCategories().first().associateBy { it.systemKey }
        val bank = fin.saveAccount(AccountEntity(name = t(ar, "الحساب الجاري", "Current account"), type = AccountType.BANK, currency = cur, openingBalanceMinor = 1_245_000, createdAt = 0, updatedAt = 0))
        fin.saveAccount(AccountEntity(name = t(ar, "المحفظة", "Wallet"), type = AccountType.CASH, currency = cur, openingBalanceMinor = 85_000, createdAt = 0, updatedAt = 0))
        fin.saveAccount(AccountEntity(name = t(ar, "حساب التوفير", "Savings"), type = AccountType.SAVINGS, currency = cur, openingBalanceMinor = 3_000_000, createdAt = 0, updatedAt = 0))
        val monthDay = today.withDayOfMonth(1)
        fun tx(type: TxType, amount: Long, key: String, desc: String, daysAfterStart: Long) = TransactionInput(type = type, amountMinor = amount, accountId = bank,
            date = minOf(today, monthDay.plusDays(daysAfterStart)), categoryId = cats[key]?.id, description = desc)
        fin.saveTransaction(tx(TxType.INCOME, 1_500_000, "salary", t(ar, "الراتب", "Salary"), 0))
        fin.saveTransaction(tx(TxType.EXPENSE, 64_000, "food", t(ar, "مقاضي البيت", "Groceries"), 2))
        fin.saveTransaction(tx(TxType.EXPENSE, 22_000, "transportation", t(ar, "وقود", "Fuel"), 3))
        fin.saveTransaction(tx(TxType.EXPENSE, 35_000, "bills", t(ar, "فاتورة الكهرباء", "Electricity bill"), 5))
        fin.saveTransaction(tx(TxType.EXPENSE, 18_000, "entertainment", t(ar, "عشاء عائلي", "Family dinner"), 6))

        // Tasks and a goal
        val p = c.planningRepository
        p.saveTask(TaskEntity(title = t(ar, "تجديد رخصة القيادة", "Renew the driving licence"), dueDate = today, createdAt = 0, updatedAt = 0))
        p.saveTask(TaskEntity(title = t(ar, "الاتصال بالبنك", "Call the bank"), dueDate = today, createdAt = 0, updatedAt = 0))
        p.saveTask(TaskEntity(title = t(ar, "حجز موعد الأسنان", "Book the dentist"), dueDate = today, isDone = true, createdAt = 0, updatedAt = 0))
        p.saveGoal(GoalEntity(title = t(ar, "ادخار لشراء سيارة", "Save for a car"), category = GoalCategory.FINANCIAL, startDate = today.minusMonths(3), manualProgress = 45, createdAt = 0, updatedAt = 0))

        // Adhkar: morning list partly done, a daily goal and a counter round in progress
        val adhkar = c.adhkarRepository
        AdhkarContent.morning.takeWhile { it.key != "m_tahlil100" }.forEach { item -> repeat(item.repeat) { adhkar.tapItem(AdhkarSessionKind.MORNING, item.key) } }
        val dhikrs = adhkar.observeDhikrs().first()
        val istighfar = dhikrs.first { it.dhikr.builtInKey == "astaghfirullah_azim" }.dhikr.id
        adhkar.saveGoal(DhikrGoalEntity(dhikrId = istighfar, period = DhikrPeriod.DAILY, target = 100, createdAt = 0))
        adhkar.setTarget(100)
        adhkar.selectDhikr(istighfar); repeat(70) { adhkar.tap() }
        adhkar.selectDhikr(dhikrs.first { it.dhikr.builtInKey == "subhan_bihamdihi_azim" }.dhikr.id); repeat(33) { adhkar.tap() }

        // Medications
        val med = c.medicationRepository
        val vitamin = med.save(MedicationEntity(name = t(ar, "فيتامين د", "Vitamin D"), dose = t(ar, "حبة واحدة", "1 tablet"), timesOfDay = "480,1200", startDate = today.minusDays(10),
            stockUnits = 24, unitLabel = t(ar, "حبة", "tablets"), createdAt = 0, updatedAt = 0))
        med.save(MedicationEntity(name = t(ar, "دواء الضغط", "Blood pressure"), dose = t(ar, "حبة واحدة", "1 tablet"), timesOfDay = "540", startDate = today.minusDays(30),
            forWhom = t(ar, "الوالد", "Dad"), stockUnits = 4, unitLabel = t(ar, "حبة", "tablets"), createdAt = 0, updatedAt = 0))
        med.markTaken(vitamin, today.atTime(8, 0))

        // Subscriptions
        val subs = c.subscriptionRepository
        fun sub(name: String, amount: Long, cycle: Cycle, inDays: Long, account: Long? = null) = SubscriptionEntity(name = name, amountMinor = amount, currency = cur, cycle = cycle,
            anchorDate = today.plusDays(inDays), nextRenewal = today.plusDays(inDays), accountId = account, createdAt = 0, updatedAt = 0)
        subs.save(sub(t(ar, "خدمة البث", "Streaming"), 3_999, Cycle.MONTHLY, 3))
        subs.save(sub(t(ar, "التخزين السحابي", "Cloud storage"), 1_199, Cycle.MONTHLY, 12))
        subs.save(sub(t(ar, "الإنترنت المنزلي", "Home internet"), 29_900, Cycle.MONTHLY, 20, bank))
        subs.save(sub(t(ar, "برنامج المحاسبة", "Accounting app"), 49_900, Cycle.YEARLY, 75))

        // Family and occasions
        val fam = c.familyRepository
        val sara = fam.saveMember(FamilyMemberEntity(name = t(ar, "سارة", "Sara"), relation = Relation.DAUGHTER, birthDate = today.plusDays(5).minusYears(7), createdAt = 0, updatedAt = 0))
        val ahmed = fam.saveMember(FamilyMemberEntity(name = t(ar, "أحمد", "Ahmed"), relation = Relation.SON, birthDate = today.plusDays(41).minusYears(11), createdAt = 0, updatedAt = 0))
        fam.saveMember(FamilyMemberEntity(name = t(ar, "الوالدة", "Mum"), relation = Relation.MOTHER, createdAt = 0, updatedAt = 0))
        fam.saveOccasion(OccasionEntity(title = t(ar, "ذكرى الزواج", "Wedding anniversary"), type = OccasionType.ANNIVERSARY, date = today.plusDays(12).minusYears(10), createdAt = 0, updatedAt = 0))
        fam.addGift(t(ar, "دراجة", "Bicycle"), sara, null, 45_000, cur)

        // Home and shopping
        val home = c.householdRepository
        val list = home.createList(t(ar, "قائمة التسوّق", "Shopping list"))
        val milk = home.addItem(list, t(ar, "حليب", "Milk"), t(ar, "2 لتر", "2 L"), 1_200, cur)
        home.addItem(list, t(ar, "خبز", "Bread"), "", 500, cur)
        home.addItem(list, t(ar, "تمر", "Dates"), t(ar, "1 كجم", "1 kg"), 3_500, cur)
        val rice = home.addItem(list, t(ar, "أرز", "Rice"), t(ar, "5 كجم", "5 kg"), 4_800, cur)
        home.setFavorite(milk, true); home.setChecked(rice, true)
        home.saveChore(ChoreEntity(title = t(ar, "إخراج النفايات", "Take out the bins"), freq = ChoreFreq.WEEKLY, anchorDate = today, nextDue = today, assignees = "$ahmed,$sara", createdAt = 0, updatedAt = 0))
        home.saveChore(ChoreEntity(title = t(ar, "سقي النباتات", "Water the plants"), freq = ChoreFreq.DAILY, anchorDate = today.plusDays(1), nextDue = today.plusDays(1), assignees = "$sara", createdAt = 0, updatedAt = 0))
    }

    private companion object { const val SETTLE_MS = 3_500L }
}
