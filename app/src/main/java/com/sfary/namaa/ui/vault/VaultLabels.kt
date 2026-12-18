package com.sfary.namaa.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.AssetType
import com.sfary.namaa.data.db.entity.DocumentCategory
import com.sfary.namaa.data.db.entity.Level
import com.sfary.namaa.data.db.entity.ProjectStatus
import com.sfary.namaa.data.db.entity.RiskStatus

@Composable fun projectStatusLabel(s: ProjectStatus) = stringResource(
    when (s) { ProjectStatus.PLANNING -> R.string.pstatus_planning; ProjectStatus.ACTIVE -> R.string.pstatus_active; ProjectStatus.ON_HOLD -> R.string.pstatus_on_hold
        ProjectStatus.COMPLETED -> R.string.pstatus_completed; ProjectStatus.CANCELLED -> R.string.pstatus_cancelled },
)
@Composable fun levelLabel(l: Level) = stringResource(when (l) { Level.LOW -> R.string.level_low; Level.MEDIUM -> R.string.level_medium; Level.HIGH -> R.string.level_high })
@Composable fun riskStatusLabel(s: RiskStatus) = stringResource(when (s) { RiskStatus.OPEN -> R.string.rstatus_open; RiskStatus.MITIGATED -> R.string.rstatus_mitigated; RiskStatus.CLOSED -> R.string.rstatus_closed })
@Composable fun documentCategoryLabel(c: DocumentCategory, custom: String? = null) = if (c == DocumentCategory.OTHER && !custom.isNullOrBlank()) custom else stringResource(
    when (c) { DocumentCategory.PERSONAL_ID -> R.string.dcat_personal_id; DocumentCategory.CONTRACT -> R.string.dcat_contract; DocumentCategory.INVOICE -> R.string.dcat_invoice
        DocumentCategory.RECEIPT -> R.string.dcat_receipt; DocumentCategory.VEHICLE -> R.string.dcat_vehicle; DocumentCategory.WARRANTY -> R.string.dcat_warranty
        DocumentCategory.INSURANCE -> R.string.dcat_insurance; DocumentCategory.CERTIFICATE -> R.string.dcat_certificate; DocumentCategory.OTHER -> R.string.dcat_other },
)
@Composable fun assetTypeLabel(t: AssetType) = stringResource(
    when (t) { AssetType.CAR -> R.string.atype_car; AssetType.ELECTRONICS -> R.string.atype_electronics; AssetType.HOUSEHOLD -> R.string.atype_household
        AssetType.FURNITURE -> R.string.atype_furniture; AssetType.REAL_ESTATE -> R.string.atype_real_estate; AssetType.OTHER -> R.string.atype_other },
)
