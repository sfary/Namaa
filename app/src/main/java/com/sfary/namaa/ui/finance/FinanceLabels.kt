package com.sfary.namaa.ui.finance

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.db.entity.BudgetPeriod
import com.sfary.namaa.data.db.entity.CategoryEntity
import com.sfary.namaa.data.db.entity.CostType
import com.sfary.namaa.data.db.entity.DebtDirection
import com.sfary.namaa.data.db.entity.Frequency
import com.sfary.namaa.data.db.entity.PaymentMethod
import com.sfary.namaa.data.db.entity.TxType

/** Resource ids of seeded categories, by system key. */
val CATEGORY_NAMES = mapOf(
    "salary" to R.string.cat_salary, "additional_income" to R.string.cat_additional_income, "bonus" to R.string.cat_bonus,
    "business" to R.string.cat_business, "other_income" to R.string.cat_other_income, "debt_received" to R.string.cat_debt_received,
    "food" to R.string.cat_food, "transportation" to R.string.cat_transportation, "housing" to R.string.cat_housing,
    "bills" to R.string.cat_bills, "education" to R.string.cat_education, "healthcare" to R.string.cat_healthcare,
    "shopping" to R.string.cat_shopping, "entertainment" to R.string.cat_entertainment, "debt_payment" to R.string.cat_debt_payment,
    "maintenance" to R.string.cat_maintenance, "other_expense" to R.string.cat_other_expense,
)

/** A user-given name wins; seeded categories are otherwise shown in the current language. */
@Composable
fun categoryName(key: String?, name: String?): String = when {
    !name.isNullOrBlank() -> name
    key != null && CATEGORY_NAMES.containsKey(key) -> stringResource(CATEGORY_NAMES.getValue(key))
    else -> stringResource(R.string.fin_uncategorized)
}

@Composable
fun categoryName(c: CategoryEntity?): String = categoryName(c?.systemKey, c?.name)

@Composable
fun accountTypeLabel(t: AccountType) = stringResource(
    when (t) {
        AccountType.CASH -> R.string.acct_cash; AccountType.BANK -> R.string.acct_bank; AccountType.SAVINGS -> R.string.acct_savings
        AccountType.EWALLET -> R.string.acct_ewallet; AccountType.CUSTOM -> R.string.acct_custom
    },
)

@Composable
fun txTypeLabel(t: TxType) = stringResource(
    when (t) { TxType.INCOME -> R.string.fin_income; TxType.EXPENSE -> R.string.fin_expense; TxType.TRANSFER -> R.string.fin_transfer },
)

@Composable
fun paymentMethodLabel(p: PaymentMethod) = stringResource(
    when (p) {
        PaymentMethod.CASH -> R.string.pm_cash; PaymentMethod.CARD -> R.string.pm_card; PaymentMethod.BANK_TRANSFER -> R.string.pm_bank_transfer
        PaymentMethod.EWALLET -> R.string.pm_ewallet; PaymentMethod.CHEQUE -> R.string.pm_cheque; PaymentMethod.OTHER -> R.string.pm_other
    },
)

@Composable
fun frequencyLabel(f: Frequency) = stringResource(
    when (f) { Frequency.DAILY -> R.string.freq_daily; Frequency.WEEKLY -> R.string.freq_weekly; Frequency.MONTHLY -> R.string.freq_monthly; Frequency.YEARLY -> R.string.freq_yearly },
)

@Composable
fun budgetPeriodLabel(p: BudgetPeriod) = stringResource(if (p == BudgetPeriod.MONTHLY) R.string.period_monthly else R.string.period_annual)

@Composable
fun costTypeLabel(c: CostType) = stringResource(if (c == CostType.FIXED) R.string.cost_fixed else R.string.cost_variable)

@Composable
fun debtDirectionLabel(d: DebtDirection) = stringResource(if (d == DebtDirection.OWED_TO_ME) R.string.fin_owed_to_me else R.string.fin_i_owe)
