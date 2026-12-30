package com.sfary.namaa.data.db.entity

/** Enums are stored by name (TEXT), so reordering constants never corrupts data. */
enum class OwnerType { NOTE, TRANSACTION, GOAL, TASK, PROJECT, DOCUMENT, ASSET, EVENT, DEBT, HABIT, MAINTENANCE, ACCOUNT, MEMBER }

enum class NoteKind { NOTE, JOURNAL }

enum class AccountType { CASH, BANK, SAVINGS, EWALLET, CUSTOM }
enum class TxType { INCOME, EXPENSE, TRANSFER }
enum class CategoryKind { INCOME, EXPENSE }
enum class CostType { FIXED, VARIABLE }
enum class PaymentMethod { CASH, CARD, BANK_TRANSFER, EWALLET, CHEQUE, OTHER }
enum class Frequency { DAILY, WEEKLY, MONTHLY, YEARLY }
enum class BudgetPeriod { MONTHLY, ANNUAL }
enum class DebtDirection { OWED_TO_ME, I_OWE }

enum class Priority { LOW, MEDIUM, HIGH, URGENT }
enum class GoalCategory { PERSONAL, FINANCIAL, PROFESSIONAL, EDUCATIONAL, FAMILY, HEALTH, CUSTOM }
enum class GoalStatus { NOT_STARTED, ACTIVE, ON_HOLD, COMPLETED, CANCELLED }
enum class GoalProgressMode { MANUAL, TARGET_VALUE, FINANCIAL, MILESTONES, TASKS }
enum class RepeatFreq { NONE, DAILY, WEEKLY, MONTHLY, YEARLY }
enum class HabitFrequency { DAILY, WEEKLY, MONTHLY }

enum class EventKind { APPOINTMENT, EVENT }

enum class ProjectStatus { PLANNING, ACTIVE, ON_HOLD, COMPLETED, CANCELLED }
enum class ProjectProgressMode { AUTO, MANUAL }
enum class Level { LOW, MEDIUM, HIGH }
enum class RiskStatus { OPEN, MITIGATED, CLOSED }

enum class DocumentCategory { PERSONAL_ID, CONTRACT, INVOICE, RECEIPT, VEHICLE, WARRANTY, INSURANCE, CERTIFICATE, OTHER }
enum class AssetType { CAR, ELECTRONICS, HOUSEHOLD, FURNITURE, REAL_ESTATE, OTHER }

enum class ReviewPeriod { DAILY, WEEKLY, MONTHLY, ANNUAL }
