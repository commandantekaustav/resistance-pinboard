package com.example

import com.example.data.model.ComplianceItem
import com.example.data.model.CompliancePillar
import com.example.data.model.ComplianceStatus
import com.example.data.model.CurrencyCode
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntry
import com.example.data.model.Project
import com.example.domain.StartupOpsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupOpsEngineTest {

    private val dayMs = 86_400_000L

    @Test
    fun indianLakhAndCroreCompactFormattingIsAccurate() {
        assertEquals("₹850", StartupOpsEngine.formatInrCompact(850.0))
        assertEquals("₹42,500", StartupOpsEngine.formatInrCompact(42_500.0))
        assertEquals("₹4.80L", StartupOpsEngine.formatInrCompact(4_80_000.0))
        assertEquals("₹1.25Cr", StartupOpsEngine.formatInrCompact(1_25_00_000.0))
        assertEquals("$250", StartupOpsEngine.formatCurrencyAmount(250.0, CurrencyCode.USD))
    }

    @Test
    fun dualCurrencyRunwayCloudCreditsTdsAndMsmeAlertsComputeCorrectly() {
        val now = 1_760_000_000_000L
        val project = Project(
            id = "atisa_core",
            name = "Atisa Core",
            cashReserveInr = 6_00_000.0, // ₹6.00L bank balance
            usdToInrRate = 85.0
        )

        val ledger = listOf(
            // $400/mo LLM API = ₹34,000/mo (AI Compute)
            LedgerEntry(
                id = "l1",
                title = "Gemini & OpenAI APIs",
                category = LedgerCategory.LLM_API.name,
                amount = 400.0,
                currency = CurrencyCode.USD.name,
                recurringMonthly = true
            ),
            // ₹26,000/mo GPU training = ₹26,000/mo (AI Compute) -> Total AI = ₹60,000
            LedgerEntry(
                id = "l2",
                title = "A100 Spot Node",
                category = LedgerCategory.GPU_COMPUTE.name,
                amount = 26_000.0,
                currency = CurrencyCode.INR.name,
                recurringMonthly = true
            ),
            // ₹40,000/mo CA + Dev Retainer with 10% Sec 194J TDS, unpaid MSME invoice 38 days old
            LedgerEntry(
                id = "l3",
                title = "CA & Legal Retainer",
                category = LedgerCategory.CONTRACTOR_LEGAL.name,
                amount = 40_000.0,
                currency = CurrencyCode.INR.name,
                recurringMonthly = true,
                tdsApplicable = true,
                tdsRatePercent = 10.0,
                msmeVendor = true,
                paid = false,
                vendorInvoiceMs = now - 38 * dayMs
            ),
            // ₹25,000/mo pilot SaaS MRR inflow -> Gross burn ₹1,00,000 - ₹25,000 = ₹75,000 net burn
            LedgerEntry(
                id = "l4",
                title = "Early Enterprise Pilot MRR",
                category = LedgerCategory.REVENUE_GRANT.name,
                amount = 25_000.0,
                currency = CurrencyCode.INR.name,
                recurringMonthly = true
            ),
            // $1,000 Google Cloud Startup Credits (₹85,000 remaining), expiring in 20 days
            LedgerEntry(
                id = "l5",
                title = "Google for Startups Cloud",
                category = LedgerCategory.CLOUD_CREDIT.name,
                amount = 2_000.0,
                creditRemaining = 1_000.0,
                currency = CurrencyCode.USD.name,
                recurringMonthly = false,
                expiryDateMs = now + 20 * dayMs
            )
        )

        val compliance = listOf(
            ComplianceItem(id = "c1", title = "DPDP Notice", pillar = CompliancePillar.DPDP_AI.name, status = ComplianceStatus.COMPLIANT.name),
            ComplianceItem(id = "c2", title = "INC-20A", pillar = CompliancePillar.MCA_ROC.name, status = ComplianceStatus.PENDING.name, dueDateMs = now + 10 * dayMs)
        )

        val summary = StartupOpsEngine.compute(project, ledger, compliance, nowMs = now)

        assertEquals(1_00_000.0, summary.monthlyGrossBurnInr, 0.01)
        assertEquals(25_000.0, summary.monthlyInflowInr, 0.01)
        assertEquals(75_000.0, summary.monthlyNetBurnInr, 0.01)
        assertEquals(60, summary.aiComputeSharePct) // 60k / 100k = 60%
        assertNotNull(summary.runwayMonths)
        assertEquals(8.0, summary.runwayMonths!!, 0.01) // 6,00,000 / 75,000 = 8.0 months
        assertEquals(85_000.0, summary.totalCloudCreditsRemainingInr, 0.01)
        assertTrue(summary.effectiveRunwayWithCreditsMonths!! > 9.0)
        assertEquals(1, summary.expiringSoonCredits.size)

        // TDS 10% of ₹40,000 = ₹4,000
        assertEquals(4_000.0, summary.estimatedTdsPayableInr, 0.01)

        // MSME Sec 43B(h): 45 - 38 = 7 days remaining
        assertEquals(1, summary.msmeAlerts.size)
        assertEquals(7, summary.msmeAlerts.first().daysRemainingTo45)

        // Compliance: 1/2 = 50%
        assertEquals(50, summary.complianceScorePct)
        assertEquals(1, summary.urgentComplianceItems.size)
    }

    @Test
    fun profitableWorkspaceReturnsNullDepletionRunwayAndFullSeedPackCoversAllPillars() {
        val project = Project(id = "p2", cashReserveInr = 5_00_000.0)
        val ledger = listOf(
            LedgerEntry(id = "in1", title = "Customer MRR", category = LedgerCategory.REVENUE_GRANT.name, amount = 90_000.0, currency = CurrencyCode.INR.name, recurringMonthly = true),
            LedgerEntry(id = "out1", title = "Infra", category = LedgerCategory.SAAS_INFRA.name, amount = 20_000.0, currency = CurrencyCode.INR.name, recurringMonthly = true)
        )
        val summary = StartupOpsEngine.compute(project, ledger, emptyList())
        assertEquals(0.0, summary.monthlyNetBurnInr, 0.01)
        assertNull(summary.runwayMonths)

        val templates = StartupOpsEngine.defaultIndiaAiComplianceTemplates()
        assertEquals(12, templates.size)
        val pillarsCovered = templates.map { it.pillar }.toSet()
        assertEquals(CompliancePillar.entries.toSet(), pillarsCovered)
    }

    @Test
    fun emptyWorkspaceWithZeroReserveAndZeroBurnReturnsZeroRunwayFraction() {
        val project = Project(id = "p3", cashReserveInr = 0.0)
        val summary = StartupOpsEngine.compute(project, emptyList(), emptyList())
        assertEquals(0.0, summary.cashReserveInr, 0.01)
        assertEquals(0.0, summary.monthlyNetBurnInr, 0.01)
        assertNull(summary.runwayMonths)
        assertEquals(0f, summary.runwayHorizonFraction, 0.001f)
    }

    @Test
    fun zeroReserveWithPositiveBurnReturnsZeroRunwayFraction() {
        val project = Project(id = "p3b", cashReserveInr = 0.0)
        val ledger = listOf(
            LedgerEntry(
                id = "burn1",
                title = "LLM API Burn",
                category = LedgerCategory.LLM_API.name,
                amount = 50_000.0,
                currency = CurrencyCode.INR.name,
                recurringMonthly = true
            )
        )
        val summary = StartupOpsEngine.compute(project, ledger, emptyList())
        assertEquals(0.0, summary.cashReserveInr, 0.01)
        assertEquals(50_000.0, summary.monthlyNetBurnInr, 0.01)
        assertNotNull(summary.runwayMonths)
        assertEquals(0.0, summary.runwayMonths!!, 0.01)
        assertEquals(0f, summary.runwayHorizonFraction, 0.001f)
    }

    @Test
    fun positiveReserveWithZeroBurnReturnsFullRunwayFraction() {
        val project = Project(id = "p4", cashReserveInr = 2_00_000.0)
        val summary = StartupOpsEngine.compute(project, emptyList(), emptyList())
        assertNull(summary.runwayMonths)
        assertEquals(1f, summary.runwayHorizonFraction, 0.001f)
    }
}
