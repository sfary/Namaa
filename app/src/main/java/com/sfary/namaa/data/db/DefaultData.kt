package com.sfary.namaa.data.db

import com.sfary.namaa.data.db.entity.CategoryKind
import com.sfary.namaa.data.db.entity.CostType

/** Seeded categories. Display names are resolved from string resources by [key]. */
object DefaultData {
    data class SeedCategory(val key: String, val kind: CategoryKind, val costType: CostType?, val iconKey: String)

    val categories = listOf(
        SeedCategory("salary", CategoryKind.INCOME, null, "work"),
        SeedCategory("additional_income", CategoryKind.INCOME, null, "add"),
        SeedCategory("bonus", CategoryKind.INCOME, null, "star"),
        SeedCategory("business", CategoryKind.INCOME, null, "store"),
        SeedCategory("other_income", CategoryKind.INCOME, null, "payments"),
        SeedCategory("debt_received", CategoryKind.INCOME, null, "handshake"),
        SeedCategory("food", CategoryKind.EXPENSE, CostType.VARIABLE, "restaurant"),
        SeedCategory("transportation", CategoryKind.EXPENSE, CostType.VARIABLE, "car"),
        SeedCategory("housing", CategoryKind.EXPENSE, CostType.FIXED, "home"),
        SeedCategory("bills", CategoryKind.EXPENSE, CostType.FIXED, "receipt"),
        SeedCategory("education", CategoryKind.EXPENSE, CostType.VARIABLE, "school"),
        SeedCategory("healthcare", CategoryKind.EXPENSE, CostType.VARIABLE, "health"),
        SeedCategory("shopping", CategoryKind.EXPENSE, CostType.VARIABLE, "shopping"),
        SeedCategory("entertainment", CategoryKind.EXPENSE, CostType.VARIABLE, "movie"),
        SeedCategory("debt_payment", CategoryKind.EXPENSE, CostType.FIXED, "handshake"),
        SeedCategory("maintenance", CategoryKind.EXPENSE, CostType.VARIABLE, "build"),
        SeedCategory("other_expense", CategoryKind.EXPENSE, CostType.VARIABLE, "category"),
    )
}
