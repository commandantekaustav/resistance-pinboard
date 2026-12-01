package com.example.domain

import com.example.data.model.ComplianceItem
import com.example.data.model.CompliancePillar
import com.example.data.model.ComplianceStatus
import com.example.data.model.CurrencyCode
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntry
import com.example.data.model.Project
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class MsmePayableAlert(
    val entry: LedgerEntry,
    val daysElapsed: Int,
    val daysRemainingTo45: Int,
    val amountInr: Double
)

data class ComplianceSeedTemplate(
    val title: String,
    val pillar: CompliancePillar,
    val mandatoryStage: String,
    val daysUntilDue: Int,
    val notes: String
)

data class StartupOpsSummary(
    val cashReserveInr: Double = 0.0,
    val usdToInrRate: Double = 84.5,
    val monthlyGrossBurnInr: Double = 0.0,
    val monthlyInflowInr: Double = 0.0,
    val monthlyNetBurnInr: Double = 0.0,
    val oneOffOutflowInr: Double = 0.0,
    val aiComputeBurnInr: Double = 0.0,
    val aiComputeSharePct: Int = 0,
    val runwayMonths: Double? = null,
    val effectiveRunwayWithCreditsMonths: Double? = null,
    val totalCloudCreditsRemainingInr: Double = 0.0,
    val creditPools: List<LedgerEntry> = emptyList(),
    val expiringSoonCredits: List<LedgerEntry> = emptyList(),
    val estimatedTdsPayableInr: Double = 0.0,
    val msmeAlerts: List<MsmePayableAlert> = emptyList(),
    val compliantCount: Int = 0,
    val totalComplianceCount: Int = 0,
    val complianceScorePct: Int = 0,
    val urgentComplianceItems: List<ComplianceItem> = emptyList()
) {
    /**
     * Normalized [0f..1f] survival horizon across a 12-month bootstrapped benchmark.
     */
    val runwayHorizonFraction: Float
        get() = when {
            runwayMonths == null -> when {
                cashReserveInr > 0.0 -> 1f
                monthlyNetBurnInr == 0.0 && cashReserveInr == 0.0 -> 0f
                else -> 0.5f
            }
            else -> (runwayMonths.toFloat() / 12f).coerceIn(0.02f, 1f)
        }
}

object StartupOpsEngine {
    private const val DAY_MS = 86_400_000L

    fun toInr(amount: Double, currency: CurrencyCode, usdToInrRate: Double): Double {
        val safeRate = if (usdToInrRate > 1.0) usdToInrRate else 84.5
        return when (currency) {
            CurrencyCode.INR -> amount
            CurrencyCode.USD -> amount * safeRate
        }
    }

    fun compute(
        project: Project?,
        ledger: List<LedgerEntry>,
        compliance: List<ComplianceItem>,
        nowMs: Long = System.currentTimeMillis()
    ): StartupOpsSummary {
        val rate = (project?.usdToInrRate ?: 84.5).takeIf { it > 1.0 } ?: 84.5
        val cashReserveInr = (project?.cashReserveInr ?: 0.0).coerceAtLeast(0.0)

        var monthlyGrossBurnInr = 0.0
        var monthlyInflowInr = 0.0
        var oneOffOutflowInr = 0.0
        var aiComputeBurnInr = 0.0
        var totalCreditsRemainingInr = 0.0
        var estimatedTdsInr = 0.0

        val creditPools = mutableListOf<LedgerEntry>()
        val expiringSoonCredits = mutableListOf<LedgerEntry>()
        val msmeAlerts = mutableListOf<MsmePayableAlert>()

        ledger.forEach { entry ->
            val cat = entry.ledgerCategory
            val cur = entry.currencyCode
            val amountInr = toInr(entry.amount.coerceAtLeast(0.0), cur, rate)

            if (cat.isCreditPool) {
                creditPools.add(entry)
                val remInr = toInr(entry.creditRemaining.coerceAtLeast(0.0), cur, rate)
                totalCreditsRemainingInr += remInr
                if (remInr > 0.0 && entry.expiryDateMs > 0L && (entry.expiryDateMs - nowMs) <= 45L * DAY_MS) {
                    expiringSoonCredits.add(entry)
                }
            } else if (cat.isInflow) {
                if (entry.recurringMonthly) {
                    monthlyInflowInr += amountInr
                }
            } else {
                if (entry.recurringMonthly) {
                    monthlyGrossBurnInr += amountInr
                    if (cat.isAiCompute) {
                        aiComputeBurnInr += amountInr
                    }
                } else {
                    oneOffOutflowInr += amountInr
                }

                if (entry.tdsApplicable && entry.tdsRatePercent > 0.0) {
                    estimatedTdsInr += amountInr * (entry.tdsRatePercent.coerceIn(0.0, 30.0) / 100.0)
                }

                // India Income Tax Sec 43B(h): MSME vendor invoices must be cleared within 45 days
                if (entry.msmeVendor && !entry.paid) {
                    val invoiceMs = if (entry.vendorInvoiceMs > 0L) {
                        entry.vendorInvoiceMs
                    } else {
                        entry.createdAt?.toDate()?.time ?: nowMs
                    }
                    val elapsedDays = ((nowMs - invoiceMs) / DAY_MS).toInt().coerceAtLeast(0)
                    msmeAlerts.add(
                        MsmePayableAlert(
                            entry = entry,
                            daysElapsed = elapsedDays,
                            daysRemainingTo45 = 45 - elapsedDays,
                            amountInr = amountInr
                        )
                    )
                }
            }
        }

        val monthlyNetBurnInr = (monthlyGrossBurnInr - monthlyInflowInr).coerceAtLeast(0.0)
        val aiSharePct = if (monthlyGrossBurnInr > 0.0) {
            ((aiComputeBurnInr / monthlyGrossBurnInr) * 100.0).roundToInt().coerceIn(0, 100)
        } else 0

        val runwayMonths: Double? = if (monthlyNetBurnInr > 0.0) {
            cashReserveInr / monthlyNetBurnInr
        } else {
            null
        }

        // Credits offset AI/cloud burn up to the monthly AI/Infra burn portion
        val effectiveRunwayWithCredits: Double? = if (monthlyNetBurnInr > 0.0) {
            (cashReserveInr + totalCreditsRemainingInr) / monthlyNetBurnInr
        } else {
            null
        }

        val compliantCount = compliance.count { it.complianceStatus == ComplianceStatus.COMPLIANT }
        val totalComp = compliance.size
        val compPct = if (totalComp == 0) 0 else ((compliantCount * 100) / totalComp)
        val urgentComp = compliance
            .filter { it.complianceStatus != ComplianceStatus.COMPLIANT }
            .sortedWith(
                compareBy<ComplianceItem> { if (it.dueDateMs > 0L) it.dueDateMs else Long.MAX_VALUE }
                    .thenBy { it.mandatoryStage != "Day-1" }
            )
            .take(3)

        return StartupOpsSummary(
            cashReserveInr = cashReserveInr,
            usdToInrRate = rate,
            monthlyGrossBurnInr = monthlyGrossBurnInr,
            monthlyInflowInr = monthlyInflowInr,
            monthlyNetBurnInr = monthlyNetBurnInr,
            oneOffOutflowInr = oneOffOutflowInr,
            aiComputeBurnInr = aiComputeBurnInr,
            aiComputeSharePct = aiSharePct,
            runwayMonths = runwayMonths,
            effectiveRunwayWithCreditsMonths = effectiveRunwayWithCredits,
            totalCloudCreditsRemainingInr = totalCreditsRemainingInr,
            creditPools = creditPools.sortedBy { if (it.expiryDateMs > 0L) it.expiryDateMs else Long.MAX_VALUE },
            expiringSoonCredits = expiringSoonCredits.sortedBy { it.expiryDateMs },
            estimatedTdsPayableInr = estimatedTdsInr,
            msmeAlerts = msmeAlerts.sortedBy { it.daysRemainingTo45 },
            compliantCount = compliantCount,
            totalComplianceCount = totalComp,
            complianceScorePct = compPct,
            urgentComplianceItems = urgentComp
        )
    }

    /**
     * Formats INR using authentic Indian Lakh / Crore compact notation (e.g. ₹4.80L, ₹1.25Cr, ₹42,500).
     */
    fun formatInrCompact(amountInr: Double): String {
        val sign = if (amountInr < 0) "-" else ""
        val v = abs(amountInr)
        return when {
            v >= 1_00_00_000.0 -> String.format(Locale.US, "%s₹%.2fCr", sign, v / 1_00_00_000.0)
            v >= 1_00_000.0 -> String.format(Locale.US, "%s₹%.2fL", sign, v / 1_00_000.0)
            v >= 1_000.0 -> "$sign₹${formatIndianInteger(v.roundToInt().toLong())}"
            else -> String.format(Locale.US, "%s₹%.0f", sign, v)
        }
    }

    fun formatCurrencyAmount(amount: Double, currency: CurrencyCode): String {
        return when (currency) {
            CurrencyCode.INR -> formatInrCompact(amount)
            CurrencyCode.USD -> {
                val sign = if (amount < 0) "-" else ""
                val v = abs(amount)
                if (v >= 1000.0) String.format(Locale.US, "%s$%,.0f", sign, v)
                else String.format(Locale.US, "%s$%.2f", sign, v).removeSuffix(".00")
            }
        }
    }

    fun formatIndianInteger(number: Long): String {
        val s = abs(number).toString()
        if (s.length <= 3) return if (number < 0) "-$s" else s
        val lastThree = s.takeLast(3)
        val rest = s.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        val formatted = "$groupedRest,$lastThree"
        return if (number < 0) "-$formatted" else formatted
    }

    /**
     * Curated 12-item statutory & technical compliance pack for an early-stage
     * bootstrapped AI startup operating from India.
     */
    fun defaultIndiaAiComplianceTemplates(): List<ComplianceSeedTemplate> = listOf(
        // Pillar 1: India DPDP Act 2023 & AI Governance
        ComplianceSeedTemplate(
            title = "DPDP Sec 6 Granular Consent & Multilingual Privacy Notice",
            pillar = CompliancePillar.DPDP_AI,
            mandatoryStage = "Pre-Launch",
            daysUntilDue = 14,
            notes = "Separate product telemetry consent from AI training/prompt logging; publish Grievance Officer contact."
        ),
        ComplianceSeedTemplate(
            title = "LLM Prompt & Crash Log PII Scrubbing Pipeline",
            pillar = CompliancePillar.DPDP_AI,
            mandatoryStage = "Day-1",
            daysUntilDue = 7,
            notes = "Redact Aadhaar, PAN, phone, and email before dispatching prompts to external LLM APIs or storing eval traces."
        ),
        ComplianceSeedTemplate(
            title = "User Right-to-Erasure & CERT-In 6h/72h Breach Playbook",
            pillar = CompliancePillar.DPDP_AI,
            mandatoryStage = "Pre-Launch",
            daysUntilDue = 21,
            notes = "Ensure account deletion purges vector/fine-tune records; document CERT-In & DPBI incident reporting steps."
        ),
        ComplianceSeedTemplate(
            title = "Open-Weights Model & Dataset Commercial License Audit",
            pillar = CompliancePillar.DPDP_AI,
            mandatoryStage = "Day-1",
            daysUntilDue = 10,
            notes = "Verify Apache-2.0 / MIT / Llama / Gemma attribution & commercial usage thresholds across Atisa services."
        ),
        // Pillar 2: MCA & ROC Corporate
        ComplianceSeedTemplate(
            title = "MCA Form INC-20A (Commencement of Business)",
            pillar = CompliancePillar.MCA_ROC,
            mandatoryStage = "Within 180d",
            daysUntilDue = 45,
            notes = "Mandatory within 180 days of Pvt Ltd incorporation after initial founder share capital deposit."
        ),
        ComplianceSeedTemplate(
            title = "First Statutory Auditor Appointment (Form ADT-1)",
            pillar = CompliancePillar.MCA_ROC,
            mandatoryStage = "Day-1",
            daysUntilDue = 30,
            notes = "Appoint CA firm within 30 days of incorporation (board) / 15 days of AGM."
        ),
        ComplianceSeedTemplate(
            title = "Annual Director KYC (DIR-3 KYC) & ROC AOC-4 / MGT-7",
            pillar = CompliancePillar.MCA_ROC,
            mandatoryStage = "Annual",
            daysUntilDue = 90,
            notes = "Complete DIR-3 KYC before Sept 30 to prevent DIN deactivation; file AOC-4 & MGT-7 post-AGM."
        ),
        // Pillar 3: DPIIT Startup India & IP Protection
        ComplianceSeedTemplate(
            title = "DPIIT Startup India Recognition & Sec 80-IAC Tax Holiday",
            pillar = CompliancePillar.DPIIT_IP,
            mandatoryStage = "Day-1",
            daysUntilDue = 21,
            notes = "Unlocks 80% patent/trademark fee rebate, self-certification, SISFS grant eligibility, and tax holiday."
        ),
        ComplianceSeedTemplate(
            title = "Founder, Intern & Contractor IP Assignment + NDA",
            pillar = CompliancePillar.DPIIT_IP,
            mandatoryStage = "Day-1",
            daysUntilDue = 7,
            notes = "Ensure 100% of code, prompts, weights, and datasets vest cleanly in Atisa prior to customer or VC due diligence."
        ),
        // Pillar 4: GST, Export LUT & TDS
        ComplianceSeedTemplate(
            title = "GST Registration & Annual LUT for Zero-Rated AI SaaS Export",
            pillar = CompliancePillar.GST_TDS,
            mandatoryStage = "Pre-Revenue",
            daysUntilDue = 14,
            notes = "Mandatory from Day-1 for cross-border SaaS/API exports; file LUT under SAC 998433 to export at 0% IGST."
        ),
        ComplianceSeedTemplate(
            title = "TAN Registration & Monthly TDS Deposit (Due 7th of Month)",
            pillar = CompliancePillar.GST_TDS,
            mandatoryStage = "Monthly",
            daysUntilDue = 10,
            notes = "Deduct 10% Sec 194J on dev/CA/legal retainers & 1-2% Sec 194C on contractors; file quarterly Form 26Q."
        ),
        ComplianceSeedTemplate(
            title = "MSME Vendor Udyam Check & 45-Day Payment Guard (Sec 43B(h))",
            pillar = CompliancePillar.GST_TDS,
            mandatoryStage = "Monthly",
            daysUntilDue = 15,
            notes = "Tag Udyam-registered suppliers in Atisa Ledger and clear invoices within 45 days to protect tax deductibility."
        )
    )
}
