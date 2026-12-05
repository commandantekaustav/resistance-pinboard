package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ComplianceItem
import com.example.data.model.CompliancePillar
import com.example.data.model.ComplianceStatus
import com.example.data.model.CurrencyCode
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntry
import com.example.data.model.Project
import com.example.domain.StartupOpsEngine
import com.example.domain.StartupOpsSummary
import com.example.ui.theme.AtisaHairlineCard
import com.example.ui.theme.asTabularMono
import com.example.ui.theme.horizonSemanticColor
import com.example.viewmodel.RoleCapabilities
import java.util.Locale

private enum class OpsSection(val label: String) {
    RUNWAY("Runway"),
    CREDITS("Credits"),
    COMPLIANCE("India & AI")
}

@Composable
fun OpsVaultScreen(
    project: Project?,
    ledger: List<LedgerEntry>,
    compliance: List<ComplianceItem>,
    opsSummary: StartupOpsSummary,
    capabilities: RoleCapabilities,
    formatDeadline: (Long) -> String,
    onUpdateTreasury: (Double, Double) -> Unit,
    onAddLedgerEntry: (
        title: String,
        category: LedgerCategory,
        amount: Double,
        currency: CurrencyCode,
        recurringMonthly: Boolean,
        creditRemaining: Double,
        daysUntilExpiry: Int,
        tdsApplicable: Boolean,
        tdsRatePercent: Double,
        gstIncluded: Boolean,
        msmeVendor: Boolean,
        paid: Boolean,
        notes: String
    ) -> Unit,
    onMarkLedgerPaid: (LedgerEntry, Boolean) -> Unit,
    onUpdateCreditRemaining: (LedgerEntry, Double) -> Unit,
    onDeleteLedgerEntry: (LedgerEntry) -> Unit,
    onSeedCompliancePack: () -> Unit,
    onAddComplianceItem: (
        title: String,
        pillar: CompliancePillar,
        mandatoryStage: String,
        daysUntilDue: Int,
        evidenceUrl: String,
        notes: String
    ) -> Unit,
    onCycleComplianceStatus: (ComplianceItem) -> Unit,
    onDeleteComplianceItem: (ComplianceItem) -> Unit
) {
    if (project == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "Select or create an Atisa workspace to manage runway, cloud credits, and India AI compliance.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    var section by remember { mutableStateOf(OpsSection.RUNWAY) }
    var showTreasuryDialog by remember { mutableStateOf(false) }
    var addEntryInitialCategory by remember { mutableStateOf<LedgerCategory?>(null) }
    var editingCreditPool by remember { mutableStateOf<LedgerEntry?>(null) }
    var showAddComplianceDialog by remember { mutableStateOf(false) }
    var selectedPillar by remember { mutableStateOf<CompliancePillar?>(null) }

    val nonCreditLedger = remember(ledger) { ledger.filterNot { it.ledgerCategory.isCreditPool } }
    val filteredCompliance = remember(compliance, selectedPillar) {
        if (selectedPillar == null) compliance
        else compliance.filter { it.compliancePillar == selectedPillar }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "ATISA // STARTUP OPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Runway, Credits & Compliance",
                                style = MaterialTheme.typography.headlineMedium
                            )
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        OpsSection.entries.forEachIndexed { idx, tab ->
                            SegmentedButton(
                                selected = section == tab,
                                onClick = { section = tab },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = OpsSection.entries.size),
                                modifier = Modifier.testTag("ops_tab_${tab.name.lowercase()}")
                            ) {
                                Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            when (section) {
                OpsSection.RUNWAY -> {
                    item {
                        RunwayHeroCard(
                            summary = opsSummary,
                            canManageOps = capabilities.canManageOps,
                            onEditTreasury = { showTreasuryDialog = true },
                            onAddExpense = { addEntryInitialCategory = LedgerCategory.LLM_API }
                        )
                    }

                    if (opsSummary.msmeAlerts.isNotEmpty() || opsSummary.estimatedTdsPayableInr > 0.0) {
                        item {
                            IndiaStatutoryFinanceGuardCard(
                                summary = opsSummary,
                                canManageOps = capabilities.canManageOps,
                                onMarkPaid = { entry -> onMarkLedgerPaid(entry, true) }
                            )
                        }
                    }

                    if (nonCreditLedger.isEmpty()) {
                        item {
                            AtisaHairlineCard(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("No burn or revenue entries logged", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Log LLM API spends ($/₹), GPU instances, SaaS infra, or CA/contractor retainers to compute live bootstrapped runway and TDS obligations.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            Text(
                                text = "BURN & INFLOW LEDGER (${nonCreditLedger.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(nonCreditLedger, key = { "ledger_${it.id}" }) { entry ->
                            LedgerEntryRowCard(
                                entry = entry,
                                usdToInrRate = opsSummary.usdToInrRate,
                                canManageOps = capabilities.canManageOps,
                                onTogglePaid = { onMarkLedgerPaid(entry, !entry.paid) },
                                onDelete = { onDeleteLedgerEntry(entry) }
                            )
                        }
                    }
                }

                OpsSection.CREDITS -> {
                    item {
                        CloudCreditsHeaderCard(
                            summary = opsSummary,
                            canManageOps = capabilities.canManageOps,
                            onAddCreditPool = { addEntryInitialCategory = LedgerCategory.CLOUD_CREDIT }
                        )
                    }

                    if (opsSummary.creditPools.isEmpty()) {
                        item {
                            AtisaHairlineCard(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Track non-dilutive AI & cloud credits", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Add Google for Startups Cloud, AWS Activate, Microsoft Founders Hub, NVIDIA Inception, or Startup India Seed Fund grants so credits never expire unused.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(opsSummary.creditPools, key = { "credit_${it.id}" }) { pool ->
                            CreditPoolCard(
                                pool = pool,
                                usdToInrRate = opsSummary.usdToInrRate,
                                deadlineLabel = formatDeadline(pool.expiryDateMs),
                                canManageOps = capabilities.canManageOps,
                                onUpdateRemaining = { editingCreditPool = pool },
                                onDelete = { onDeleteLedgerEntry(pool) }
                            )
                        }
                    }
                }

                OpsSection.COMPLIANCE -> {
                    item {
                        ComplianceOverviewCard(
                            summary = opsSummary,
                            selectedPillar = selectedPillar,
                            canEdit = capabilities.canEditContent || capabilities.canManageOps,
                            onSelectPillar = { p -> selectedPillar = if (selectedPillar == p) null else p },
                            onAddCompliance = { showAddComplianceDialog = true },
                            onSeedDefaults = onSeedCompliancePack
                        )
                    }

                    if (filteredCompliance.isNotEmpty()) {
                        items(filteredCompliance, key = { "comp_${it.id}" }) { item ->
                            ComplianceItemRowCard(
                                item = item,
                                deadlineLabel = formatDeadline(item.dueDateMs),
                                canEdit = capabilities.canEditContent || capabilities.canManageOps,
                                canDelete = capabilities.canManageOps,
                                onCycleStatus = { onCycleComplianceStatus(item) },
                                onDelete = { onDeleteComplianceItem(item) }
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }

    if (showTreasuryDialog) {
        TreasuryConfigDialog(
            initialCashInr = opsSummary.cashReserveInr,
            initialUsdRate = opsSummary.usdToInrRate,
            onDismiss = { showTreasuryDialog = false },
            onSave = onUpdateTreasury
        )
    }

    addEntryInitialCategory?.let { initialCat ->
        AddLedgerEntryDialog(
            initialCategory = initialCat,
            onDismiss = { addEntryInitialCategory = null },
            onAdd = onAddLedgerEntry
        )
    }

    editingCreditPool?.let { pool ->
        UpdateCreditRemainingDialog(
            pool = pool,
            onDismiss = { editingCreditPool = null },
            onSave = { remaining -> onUpdateCreditRemaining(pool, remaining) }
        )
    }

    if (showAddComplianceDialog) {
        AddComplianceItemDialog(
            onDismiss = { showAddComplianceDialog = false },
            onAdd = onAddComplianceItem
        )
    }
}

@Composable
private fun RunwayHeroCard(
    summary: StartupOpsSummary,
    canManageOps: Boolean,
    onEditTreasury: () -> Unit,
    onAddExpense: () -> Unit
) {
    val horizonColor = horizonSemanticColor(summary.runwayHorizonFraction)
    val runwayPrimary = summary.runwayMonths?.let {
        String.format(Locale.US, "%.1f months", it)
    } ?: if (summary.cashReserveInr > 0.0) "Self-sustaining" else "Set cash"

    val effectiveText = summary.effectiveRunwayWithCreditsMonths?.let {
        String.format(Locale.US, "%.1f mo incl. credits", it)
    } ?: "Zero net burn"

    AtisaHairlineCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "RUNWAY HORIZON",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = runwayPrimary,
                        style = MaterialTheme.typography.displaySmall.asTabularMono(FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$effectiveText · FX USD 1 = ₹${String.format(Locale.US, "%.1f", summary.usdToInrRate)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (canManageOps) {
                    IconButton(
                        onClick = onEditTreasury,
                        modifier = Modifier.testTag("edit_treasury_button")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Configure cash reserve and FX")
                    }
                }
            }

            // Spatial Runway Horizon Bar (12-month target benchmark)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val runwayFraction = summary.runwayHorizonFraction.coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (runwayFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(runwayFraction)
                                .fillMaxHeight()
                                .background(horizonColor)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("0m", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("12m benchmark", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OpsMetricCell(
                    label = "Reserve",
                    value = StartupOpsEngine.formatInrCompact(summary.cashReserveInr),
                    modifier = Modifier.weight(1f)
                )
                OpsMetricCell(
                    label = "Net Burn",
                    value = StartupOpsEngine.formatInrCompact(summary.monthlyNetBurnInr),
                    modifier = Modifier.weight(1f)
                )
                OpsMetricCell(
                    label = "AI Spend",
                    value = "${summary.aiComputeSharePct}%",
                    modifier = Modifier.weight(1f)
                )
            }

            if (canManageOps) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onAddExpense,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("add_ledger_entry_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Log Burn", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onEditTreasury,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                    ) {
                        Text("Set Cash", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun IndiaStatutoryFinanceGuardCard(
    summary: StartupOpsSummary,
    canManageOps: Boolean,
    onMarkPaid: (LedgerEntry) -> Unit
) {
    AtisaHairlineCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "INDIA TAX & MSME STATUTORY GUARD",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            if (summary.estimatedTdsPayableInr > 0.0) {
                Text(
                    text = "Est. TDS Withholding: ${StartupOpsEngine.formatInrCompact(summary.estimatedTdsPayableInr)} · Deposit by 7th of next month (Sec 194J/194C · Form 26Q)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            summary.msmeAlerts.forEach { alert ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MSME Sec 43B(h): ${alert.entry.title}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        val windowLabel = if (alert.daysRemainingTo45 >= 0) {
                            "${alert.daysRemainingTo45}d left of 45-day tax-deductible window"
                        } else {
                            "${-alert.daysRemainingTo45}d past 45-day MSME statutory limit"
                        }
                        Text(
                            text = "${StartupOpsEngine.formatInrCompact(alert.amountInr)} · $windowLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (canManageOps) {
                        FilledTonalButton(onClick = { onMarkPaid(alert.entry) }) {
                            Text("Mark Paid")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerEntryRowCard(
    entry: LedgerEntry,
    usdToInrRate: Double,
    canManageOps: Boolean,
    onTogglePaid: () -> Unit,
    onDelete: () -> Unit
) {
    val cat = entry.ledgerCategory
    val cur = entry.currencyCode
    val primaryAmount = StartupOpsEngine.formatCurrencyAmount(entry.amount, cur)
    val inrEquiv = if (cur == CurrencyCode.USD) {
        " ≈ ${StartupOpsEngine.formatInrCompact(StartupOpsEngine.toInr(entry.amount, cur, usdToInrRate))}"
    } else ""

    val metaBadges = buildList {
        add(cat.shortCode)
        add(if (entry.recurringMonthly) "MONTHLY" else "ONE-OFF")
        if (entry.tdsApplicable) add("TDS ${entry.tdsRatePercent.toInt()}%")
        if (entry.gstIncluded) add("GST 18%")
        if (entry.msmeVendor) add(if (entry.paid) "MSME · PAID" else "MSME · UNPAID")
    }.joinToString(" · ")

    AtisaHairlineCard(
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metaBadges,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (entry.notes.isNotBlank()) {
                    Text(
                        text = entry.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                val prefix = if (cat.isInflow) "+" else "-"
                Text(
                    text = "$prefix$primaryAmount$inrEquiv",
                    style = MaterialTheme.typography.titleSmall.asTabularMono(FontWeight.SemiBold),
                    color = if (cat.isInflow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                if (canManageOps) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (entry.msmeVendor) {
                            TextButton(
                                onClick = onTogglePaid,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Text(if (entry.paid) "Paid" else "Mark Paid", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete ${entry.title}",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudCreditsHeaderCard(
    summary: StartupOpsSummary,
    canManageOps: Boolean,
    onAddCreditPool: () -> Unit
) {
    AtisaHairlineCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "ACTIVE CLOUD & AI COMPUTE CREDITS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = StartupOpsEngine.formatInrCompact(summary.totalCloudCreditsRemainingInr),
                style = MaterialTheme.typography.displaySmall.asTabularMono(FontWeight.SemiBold)
            )
            Text(
                text = if (summary.expiringSoonCredits.isNotEmpty()) {
                    "${summary.expiringSoonCredits.size} credit pool(s) expiring within 45 days — prioritize GPU/eval runs."
                } else {
                    "Offsets OpenAI/Gemini/Anthropic/Cloud compute burn before touching bank runway."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (summary.expiringSoonCredits.isNotEmpty()) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            if (canManageOps) {
                Button(
                    onClick = onAddCreditPool,
                    modifier = Modifier.fillMaxWidth().testTag("add_credit_pool_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Track Credit / Grant Pool")
                }
            }
        }
    }
}

@Composable
private fun CreditPoolCard(
    pool: LedgerEntry,
    usdToInrRate: Double,
    deadlineLabel: String,
    canManageOps: Boolean,
    onUpdateRemaining: () -> Unit,
    onDelete: () -> Unit
) {
    val cur = pool.currencyCode
    val fraction = if (pool.amount > 0.0) {
        (pool.creditRemaining / pool.amount).toFloat().coerceIn(0f, 1f)
    } else 0f
    val barColor = horizonSemanticColor(fraction)
    val remFormatted = StartupOpsEngine.formatCurrencyAmount(pool.creditRemaining, cur)
    val totalFormatted = StartupOpsEngine.formatCurrencyAmount(pool.amount, cur)
    val inrNote = if (cur == CurrencyCode.USD) {
        " · ≈ ${StartupOpsEngine.formatInrCompact(StartupOpsEngine.toInr(pool.creditRemaining, cur, usdToInrRate))}"
    } else ""

    AtisaHairlineCard(
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(pool.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Expiry: $deadlineLabel$inrNote",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "$remFormatted / $totalFormatted",
                    style = MaterialTheme.typography.titleSmall.asTabularMono(FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .background(barColor)
                )
            }
            if (canManageOps) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onUpdateRemaining) {
                        Text("Update Balance")
                    }
                    TextButton(onClick = onDelete) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun ComplianceOverviewCard(
    summary: StartupOpsSummary,
    selectedPillar: CompliancePillar?,
    canEdit: Boolean,
    onSelectPillar: (CompliancePillar?) -> Unit,
    onAddCompliance: () -> Unit,
    onSeedDefaults: () -> Unit
) {
    val fraction = if (summary.totalComplianceCount > 0) {
        (summary.compliantCount.toFloat() / summary.totalComplianceCount.toFloat()).coerceIn(0f, 1f)
    } else 0f

    AtisaHairlineCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "INDIA STATUTORY & AI GOVERNANCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${summary.complianceScorePct}% Ready (${summary.compliantCount}/${summary.totalComplianceCount})",
                        style = MaterialTheme.typography.headlineSmall.asTabularMono(FontWeight.SemiBold)
                    )
                }
                if (canEdit) {
                    FilledTonalButton(
                        onClick = onAddCompliance,
                        modifier = Modifier.testTag("add_compliance_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedPillar == null,
                    onClick = { onSelectPillar(null) },
                    label = { Text("All Pillars") }
                )
                CompliancePillar.entries.forEach { pillar ->
                    FilterChip(
                        selected = selectedPillar == pillar,
                        onClick = { onSelectPillar(pillar) },
                        label = { Text(pillar.shortTag) }
                    )
                }
            }

            if (summary.totalComplianceCount == 0 && canEdit) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Bootstrap Atisa with the 12-point India AI Startup checklist (DPDP Act 2023 consent & PII scrubbing, MCA INC-20A/ADT-1/DIR-3, DPIIT 80-IAC & IP assignments, GST LUT SAC 998433 & TDS 194J).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onSeedDefaults,
                    modifier = Modifier.fillMaxWidth().testTag("seed_india_compliance_button")
                ) {
                    Text("Seed 12-Item India AI Compliance Pack")
                }
            }
        }
    }
}

@Composable
private fun ComplianceItemRowCard(
    item: ComplianceItem,
    deadlineLabel: String,
    canEdit: Boolean,
    canDelete: Boolean,
    onCycleStatus: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val status = item.complianceStatus
    val isCompliant = status == ComplianceStatus.COMPLIANT

    AtisaHairlineCard(
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onCycleStatus,
                    enabled = canEdit,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    val icon = when (status) {
                        ComplianceStatus.COMPLIANT -> Icons.Filled.CheckCircle
                        ComplianceStatus.IN_REVIEW -> Icons.Outlined.CheckCircleOutline
                        ComplianceStatus.PENDING -> Icons.Outlined.RadioButtonUnchecked
                    }
                    val tint = when (status) {
                        ComplianceStatus.COMPLIANT -> MaterialTheme.colorScheme.primary
                        ComplianceStatus.IN_REVIEW -> MaterialTheme.colorScheme.secondary
                        ComplianceStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Icon(icon, contentDescription = "Cycle compliance status", tint = tint)
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (isCompliant) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (isCompliant) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${item.compliancePillar.shortTag} · ${item.mandatoryStage.uppercase()} · ${status.label} · $deadlineLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (item.notes.isNotBlank()) {
                        Text(
                            text = item.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.evidenceUrl.startsWith("http")) {
                            TextButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.evidenceUrl)))
                                    }
                                },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("Evidence Link", style = MaterialTheme.typography.labelSmall)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        if (canDelete) {
                            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete compliance item",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OpsMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.asTabularMono(FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TreasuryConfigDialog(
    initialCashInr: Double,
    initialUsdRate: Double,
    onDismiss: () -> Unit,
    onSave: (Double, Double) -> Unit
) {
    var cashText by remember {
        mutableStateOf(if (initialCashInr > 0.0) initialCashInr.toLong().toString() else "")
    }
    var rateText by remember {
        mutableStateOf(String.format(Locale.US, "%.2f", initialUsdRate).removeSuffix(".00"))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Treasury & USD/INR Baseline", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = cashText,
                    onValueChange = { cashText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(14) },
                    label = { Text("Bank Cash Reserve (₹ INR)") },
                    placeholder = { Text("e.g. 600000 for ₹6.00L") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("treasury_cash_input")
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                    label = { Text("USD to INR Conversion Rate") },
                    placeholder = { Text("84.5") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cash = cashText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val rate = rateText.toDoubleOrNull()?.coerceIn(1.0, 500.0) ?: 84.5
                    onSave(cash, rate)
                    onDismiss()
                }
            ) {
                Text("Save Baseline")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddLedgerEntryDialog(
    initialCategory: LedgerCategory,
    onDismiss: () -> Unit,
    onAdd: (
        title: String,
        category: LedgerCategory,
        amount: Double,
        currency: CurrencyCode,
        recurringMonthly: Boolean,
        creditRemaining: Double,
        daysUntilExpiry: Int,
        tdsApplicable: Boolean,
        tdsRatePercent: Double,
        gstIncluded: Boolean,
        msmeVendor: Boolean,
        paid: Boolean,
        notes: String
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(initialCategory) }
    var currency by remember {
        mutableStateOf(
            if (initialCategory in setOf(LedgerCategory.LLM_API, LedgerCategory.GPU_COMPUTE, LedgerCategory.CLOUD_CREDIT)) {
                CurrencyCode.USD
            } else {
                CurrencyCode.INR
            }
        )
    }
    var amountText by remember { mutableStateOf("") }
    var creditRemainingText by remember { mutableStateOf("") }
    var expiryDaysText by remember { mutableStateOf("180") }
    var recurringMonthly by remember { mutableStateOf(!initialCategory.isCreditPool) }
    var tdsApplicable by remember { mutableStateOf(false) }
    var tdsRateText by remember { mutableStateOf("10") }
    var gstIncluded by remember { mutableStateOf(false) }
    var msmeVendor by remember { mutableStateOf(false) }
    var paid by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (category.isCreditPool) "Track Cloud / AI Credit Pool" else "Record Runway Entry",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Provider / Description") },
                    placeholder = {
                        Text(
                            if (category.isCreditPool) "e.g. Google for Startups Cloud Credits"
                            else "e.g. Gemini / OpenAI API Production"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LedgerCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortCode) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CurrencyCode.entries.forEach { cur ->
                        FilterChip(
                            selected = currency == cur,
                            onClick = { currency = cur },
                            label = { Text(cur.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) },
                    label = { Text(if (category.isCreditPool) "Total Grant Amount (${currency.symbol})" else "Amount (${currency.symbol})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (category.isCreditPool) {
                    OutlinedTextField(
                        value = creditRemainingText,
                        onValueChange = { creditRemainingText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) },
                        label = { Text("Remaining Balance (${currency.symbol}) — blank = full") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = expiryDaysText,
                        onValueChange = { expiryDaysText = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Expires in days") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recurring monthly", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = recurringMonthly, onCheckedChange = { recurringMonthly = it })
                    }

                    if (!category.isInflow) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("TDS applicable (Sec 194J / 194C)", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = tdsApplicable, onCheckedChange = { tdsApplicable = it })
                        }
                        if (tdsApplicable) {
                            OutlinedTextField(
                                value = tdsRateText,
                                onValueChange = { tdsRateText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(4) },
                                label = { Text("TDS % (10% tech/prof, 2% contractor)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Includes 18% GST (ITC / RCM)", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = gstIncluded, onCheckedChange = { gstIncluded = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Udyam MSME vendor (45d Sec 43B(h))", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = msmeVendor, onCheckedChange = { msmeVendor = it })
                        }
                        if (msmeVendor) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Invoice already paid", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = paid, onCheckedChange = { paid = it })
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Notes / SAC / Invoice ref (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val rem = creditRemainingText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: amt
                    val expDays = if (category.isCreditPool) (expiryDaysText.toIntOrNull() ?: 180) else 0
                    val tdsPct = if (tdsApplicable) (tdsRateText.toDoubleOrNull() ?: 10.0) else 0.0
                    onAdd(
                        title,
                        category,
                        amt,
                        currency,
                        if (category.isCreditPool) false else recurringMonthly,
                        rem,
                        expDays,
                        tdsApplicable,
                        tdsPct,
                        gstIncluded,
                        msmeVendor,
                        if (msmeVendor) paid else true,
                        notes
                    )
                    onDismiss()
                },
                enabled = title.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0.0
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun UpdateCreditRemainingDialog(
    pool: LedgerEntry,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var remText by remember(pool.id) { mutableStateOf(pool.creditRemaining.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update ${pool.title}", style = MaterialTheme.typography.headlineSmall) },
        text = {
            OutlinedTextField(
                value = remText,
                onValueChange = { remText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) },
                label = { Text("Remaining Credits (${pool.currencyCode.symbol})") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(remText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0)
                    onDismiss()
                }
            ) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddComplianceItemDialog(
    onDismiss: () -> Unit,
    onAdd: (
        title: String,
        pillar: CompliancePillar,
        mandatoryStage: String,
        daysUntilDue: Int,
        evidenceUrl: String,
        notes: String
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var pillar by remember { mutableStateOf(CompliancePillar.DPDP_AI) }
    var stage by remember { mutableStateOf("Pre-Launch") }
    var daysText by remember { mutableStateOf("14") }
    var evidenceUrl by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Compliance Checkpoint", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("Requirement / Filing") },
                    placeholder = { Text("e.g. File GSTR-3B / Renew LUT") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompliancePillar.entries.forEach { p ->
                        FilterChip(
                            selected = pillar == p,
                            onClick = { pillar = p },
                            label = { Text(p.shortTag) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = stage,
                        onValueChange = { stage = it.take(30) },
                        label = { Text("Cadence / Stage") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = daysText,
                        onValueChange = { daysText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Due (days)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                OutlinedTextField(
                    value = evidenceUrl,
                    onValueChange = { evidenceUrl = it.take(300) },
                    label = { Text("Evidence / Portal Link (optional)") },
                    placeholder = { Text("https://...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(400) },
                    label = { Text("Statutory notes / CA instructions") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val days = daysText.toIntOrNull()?.coerceIn(1, 365) ?: 14
                    onAdd(title, pillar, stage, days, evidenceUrl, notes)
                    onDismiss()
                },
                enabled = title.isNotBlank()
            ) {
                Text("Add Checkpoint")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
