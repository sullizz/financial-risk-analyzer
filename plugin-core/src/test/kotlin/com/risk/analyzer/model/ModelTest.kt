package com.risk.analyzer.model

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import java.time.LocalDateTime

/**
 * 数据模型单元测试
 */
class ModelTest {

    @Test
    fun `test RiskLevel enum values`() {
        assertEquals(4, RiskLevel.entries.size)
        assertTrue(RiskLevel.entries.contains(RiskLevel.CRITICAL))
        assertTrue(RiskLevel.entries.contains(RiskLevel.HIGH))
        assertTrue(RiskLevel.entries.contains(RiskLevel.MEDIUM))
        assertTrue(RiskLevel.entries.contains(RiskLevel.LOW))
    }

    @Test
    fun `test Severity enum values`() {
        assertEquals(4, Severity.entries.size)
        assertEquals(Severity.CRITICAL, Severity.valueOf("CRITICAL"))
    }

    @Test
    fun `test FinancialType enum values`() {
        assertEquals(4, FinancialType.entries.size)
        assertTrue(FinancialType.entries.contains(FinancialType.AMOUNT))
        assertTrue(FinancialType.entries.contains(FinancialType.ACCOUNT))
        assertTrue(FinancialType.entries.contains(FinancialType.INVENTORY))
        assertTrue(FinancialType.entries.contains(FinancialType.RESOURCE))
    }

    @Test
    fun `test CheckCategory enum values`() {
        assertEquals(6, CheckCategory.entries.size)
        assertTrue(CheckCategory.entries.contains(CheckCategory.UPSTREAM))
        assertTrue(CheckCategory.entries.contains(CheckCategory.INTERNAL))
        assertTrue(CheckCategory.entries.contains(CheckCategory.UPSTREAM_DOWNSTREAM))
        assertTrue(CheckCategory.entries.contains(CheckCategory.BYPASS))
        assertTrue(CheckCategory.entries.contains(CheckCategory.CONSISTENCY))
        assertTrue(CheckCategory.entries.contains(CheckCategory.CORRECTNESS))
    }

    @Test
    fun `test FileChange data class`() {
        val fileChange = FileChange(
            filePath = "/path/to/File.java",
            changeType = ChangeType.MODIFIED,
            oldContent = "old",
            newContent = "new",
            diffContent = "diff"
        )

        assertEquals("/path/to/File.java", fileChange.filePath)
        assertEquals(ChangeType.MODIFIED, fileChange.changeType)
        assertEquals("old", fileChange.oldContent)
        assertEquals("new", fileChange.newContent)
        assertTrue(fileChange.methodChanges.isEmpty())
    }

    @Test
    fun `test MethodChange data class`() {
        val methodChange = MethodChange(
            methodName = "updateAmount",
            className = "PaymentService",
            signature = "void updateAmount(Long id, BigDecimal amount)",
            startLine = 10,
            endLine = 20,
            changeType = ChangeType.MODIFIED
        )

        assertEquals("updateAmount", methodChange.methodName)
        assertEquals("PaymentService", methodChange.className)
        assertEquals(10, methodChange.startLine)
        assertEquals(20, methodChange.endLine)
    }

    @Test
    fun `test FinancialOperation data class`() {
        val op = FinancialOperation(
            type = FinancialType.AMOUNT,
            name = "balance",
            className = "Account",
            filePath = "/Account.java",
            lineNumber = 15,
            description = "金额字段",
            codeSnippet = "private BigDecimal balance;",
            databaseOperation = DatabaseOperationType.UPDATE,
            isAmountField = true,
            precision = 19,
            scale = 2
        )

        assertEquals(FinancialType.AMOUNT, op.type)
        assertEquals("balance", op.name)
        assertTrue(op.isAmountField)
        assertEquals(19, op.precision)
        assertEquals(2, op.scale)
    }

    @Test
    fun `test TransactionInfo data class`() {
        val txInfo = TransactionInfo(
            isTransactional = true,
            transactionAnnotation = "Transactional",
            propagation = "REQUIRED",
            isolation = "READ_COMMITTED",
            readOnly = false,
            timeout = 30,
            rollbackFor = listOf("Exception"),
            methodNames = listOf("updateAmount")
        )

        assertTrue(txInfo.isTransactional)
        assertEquals("REQUIRED", txInfo.propagation)
        assertEquals(30, txInfo.timeout)
    }

    @Test
    fun `test RiskItem data class`() {
        val risk = RiskItem(
            id = "risk-1",
            ruleId = "FINANCIAL-001",
            name = "金额更新无事务保护",
            description = "测试风险描述",
            severity = Severity.CRITICAL,
            riskLevel = RiskLevel.CRITICAL,
            filePath = "/test.java",
            className = "Test",
            methodName = "test",
            lineNumber = 10,
            suggestion = "添加事务注解"
        )

        assertEquals("risk-1", risk.id)
        assertEquals("FINANCIAL-001", risk.ruleId)
        assertEquals(Severity.CRITICAL, risk.severity)
    }

    @Test
    fun `test CheckSuggestion data class`() {
        val suggestion = CheckSuggestion(
            category = CheckCategory.INTERNAL,
            title = "事务一致性核对",
            description = "验证金额更新操作的原子性",
            implementation = "添加数据库事务",
            sqlTemplate = "SELECT * FROM account",
            checkpoints = listOf("检查1", "检查2"),
            relatedRiskIds = listOf("risk-1")
        )

        assertEquals(CheckCategory.INTERNAL, suggestion.category)
        assertEquals(2, suggestion.checkpoints.size)
    }

    @Test
    fun `test AnalysisReport and Summary`() {
        val summary = AnalysisSummary(
            totalFilesChanged = 5,
            totalMethodsChanged = 10,
            totalRisks = 3,
            criticalCount = 1,
            highCount = 1,
            mediumCount = 1,
            lowCount = 0,
            financialOperationCount = 5,
            databaseOperationCount = 3
        )

        assertEquals(5, summary.totalFilesChanged)
        assertEquals(3, summary.totalRisks)

        val distribution = summary.getRiskDistribution()
        assertEquals(1, distribution[Severity.CRITICAL])
        assertEquals(1, distribution[Severity.HIGH])
        assertEquals(1, distribution[Severity.MEDIUM])
        assertEquals(0, distribution[Severity.LOW])

        val report = AnalysisReport(
            id = "report-1",
            generatedAt = LocalDateTime.now(),
            projectName = "TestProject",
            baseBranch = "main",
            targetBranch = "feature",
            fileChanges = emptyList(),
            riskItems = emptyList(),
            checkSuggestions = emptyList(),
            summary = summary
        )

        assertEquals("report-1", report.id)
        assertEquals("TestProject", report.projectName)
    }

    @Test
    fun `test RuleContext data class`() {
        val context = RuleContext(
            filePath = "/test.java",
            className = "Test",
            methodName = "updateAmount",
            financialOperations = emptyList(),
            transactionInfo = null,
            databaseOperations = emptyList(),
            codeSnippet = "code",
            methodChanges = emptyList()
        )

        assertEquals("/test.java", context.filePath)
        assertEquals("Test", context.className)
        assertEquals("updateAmount", context.methodName)
    }

    @Test
    fun `test RuleResult data class`() {
        val result = RuleResult(
            ruleId = "FINANCIAL-001",
            ruleName = "金额更新无事务保护",
            isViolation = true,
            severity = Severity.CRITICAL,
            description = "描述",
            suggestion = "建议",
            lineNumber = 10
        )

        assertTrue(result.isViolation)
        assertEquals("FINANCIAL-001", result.ruleId)
        assertEquals(Severity.CRITICAL, result.severity)
    }
}
