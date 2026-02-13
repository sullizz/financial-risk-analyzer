package com.risk.analyzer.ui

import com.risk.analyzer.model.*
import com.risk.analyzer.ui.exporter.MarkdownExporter
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDateTime

/**
 * UI 导出功能单元测试
 */
class ExporterTest {

    @TempDir
    lateinit var tempDir: File

    private fun createTestReport(): AnalysisReport {
        val summary = AnalysisSummary(
            totalFilesChanged = 3,
            totalMethodsChanged = 5,
            totalRisks = 4,
            criticalCount = 1,
            highCount = 1,
            mediumCount = 1,
            lowCount = 1,
            financialOperationCount = 3,
            databaseOperationCount = 2
        )

        val risks = listOf(
            RiskItem(
                id = "risk-1",
                ruleId = "FINANCIAL-001",
                name = "金额更新无事务保护",
                description = "发现金额更新操作未在事务中执行",
                severity = Severity.CRITICAL,
                riskLevel = RiskLevel.CRITICAL,
                filePath = "/PaymentService.java",
                className = "PaymentService",
                methodName = "updateAmount",
                lineNumber = 25,
                suggestion = "添加 @Transactional 注解"
            ),
            RiskItem(
                id = "risk-2",
                ruleId = "INVENTORY-001",
                name = "库存扣减风险",
                description = "库存扣减缺少乐观锁保护",
                severity = Severity.HIGH,
                riskLevel = RiskLevel.HIGH,
                filePath = "/InventoryService.java",
                className = "InventoryService",
                methodName = "deductStock",
                lineNumber = 30,
                suggestion = "使用乐观锁或数据库条件更新"
            ),
            RiskItem(
                id = "risk-3",
                ruleId = "VALIDATION-001",
                name = "上游数据缺少验证",
                description = "上游数据未进行验证",
                severity = Severity.MEDIUM,
                riskLevel = RiskLevel.MEDIUM,
                filePath = "/PaymentService.java",
                className = "PaymentService",
                methodName = "processPayment",
                lineNumber = 15
            ),
            RiskItem(
                id = "risk-4",
                ruleId = "NULL-001",
                name = "空值检查缺失",
                description = "可能存在空指针风险",
                severity = Severity.LOW,
                riskLevel = RiskLevel.LOW,
                filePath = "/Util.java",
                className = "Util",
                lineNumber = 10
            )
        )

        val suggestions = listOf(
            CheckSuggestion(
                category = CheckCategory.INTERNAL,
                title = "事务一致性核对",
                description = "验证金额更新操作的原子性",
                implementation = "添加数据库事务并验证回滚机制",
                checkpoints = listOf("验证事务配置", "测试回滚")
            ),
            CheckSuggestion(
                category = CheckCategory.UPSTREAM,
                title = "上游数据验证",
                description = "验证上游系统传递的数据",
                implementation = "对输入数据进行校验",
                checkpoints = listOf("验证格式", "验证范围")
            )
        )

        val fileChanges = listOf(
            FileChange(
                filePath = "/PaymentService.java",
                changeType = ChangeType.MODIFIED,
                methodChanges = listOf(
                    MethodChange(
                        methodName = "updateAmount",
                        className = "PaymentService",
                        signature = "void updateAmount(BigDecimal amount)",
                        startLine = 20,
                        endLine = 30,
                        changeType = ChangeType.MODIFIED
                    )
                )
            ),
            FileChange(
                filePath = "/InventoryService.java",
                changeType = ChangeType.MODIFIED
            ),
            FileChange(
                filePath = "/Util.java",
                changeType = ChangeType.ADDED
            )
        )

        return AnalysisReport(
            id = "test-report-1",
            generatedAt = LocalDateTime.of(2025, 1, 15, 10, 30, 0),
            projectName = "TestProject",
            baseBranch = "main",
            targetBranch = "feature",
            fileChanges = fileChanges,
            riskItems = risks,
            checkSuggestions = suggestions,
            summary = summary
        )
    }

    @Test
    fun `test MarkdownExporter creates valid markdown`() {
        val report = createTestReport()
        val exporter = MarkdownExporter()
        val outputFile = File(tempDir, "test-report.md")

        exporter.export(report, outputFile)

        assertTrue(outputFile.exists(), "Markdown 文件应该被创建")
        val content = outputFile.readText()

        // 验证基本结构
        assertTrue(content.contains("# 资损风险分析报告"), "应包含标题")
        assertTrue(content.contains("生成时间"), "应包含生成时间")
        assertTrue(content.contains("TestProject"), "应包含项目名称")
        assertTrue(content.contains("main"), "应包含基准分支")
        assertTrue(content.contains("feature"), "应包含目标分支")

        // 验证摘要
        assertTrue(content.contains("分析摘要"), "应包含分析摘要")
        assertTrue(content.contains("变更文件"), "应包含变更文件数")
        assertTrue(content.contains("总风险数"), "应包含总风险数")

        // 验证风险列表
        assertTrue(content.contains("风险列表"), "应包含风险列表")
        assertTrue(content.contains("FINANCIAL-001"), "应包含规则 ID")
        assertTrue(content.contains("金额更新无事务保护"), "应包含风险名称")
        assertTrue(content.contains("CRITICAL"), "应包含严重程度")

        // 验证核对建议
        assertTrue(content.contains("核对建议"), "应包含核对建议")
        assertTrue(content.contains("事务一致性核对"), "应包含建议标题")
    }

    @Test
    fun `test MarkdownExporter groups risks by severity`() {
        val report = createTestReport()
        val exporter = MarkdownExporter()
        val outputFile = File(tempDir, "grouped-report.md")

        exporter.export(report, outputFile)

        val content = outputFile.readText()

        // 验证按严重程度分组
        assertTrue(content.contains("CRITICAL"), "应包含 CRITICAL 分组")
        assertTrue(content.contains("HIGH"), "应包含 HIGH 分组")
        assertTrue(content.contains("MEDIUM"), "应包含 MEDIUM 分组")
        assertTrue(content.contains("LOW"), "应包含 LOW 分组")
    }

    @Test
    fun `test MarkdownExporter includes check suggestions`() {
        val report = createTestReport()
        val exporter = MarkdownExporter()
        val outputFile = File(tempDir, "suggestions-report.md")

        exporter.export(report, outputFile)

        val content = outputFile.readText()

        assertTrue(content.contains("上游核对") || content.contains("UPSTREAM"), "应包含上游核对类别")
        assertTrue(content.contains("内部核对") || content.contains("INTERNAL"), "应包含内部核对类别")
        assertTrue(content.contains("验证"), "应包含检查点")
    }

    @Test
    fun `test MarkdownExporter handles empty risks`() {
        val emptyReport = AnalysisReport(
            id = "empty-report",
            generatedAt = LocalDateTime.now(),
            projectName = "EmptyProject",
            baseBranch = "main",
            targetBranch = "feature",
            fileChanges = emptyList(),
            riskItems = emptyList(),
            checkSuggestions = emptyList(),
            summary = AnalysisSummary(
                totalFilesChanged = 0,
                totalMethodsChanged = 0,
                totalRisks = 0,
                criticalCount = 0,
                highCount = 0,
                mediumCount = 0,
                lowCount = 0,
                financialOperationCount = 0,
                databaseOperationCount = 0
            )
        )

        val exporter = MarkdownExporter()
        val outputFile = File(tempDir, "empty-report.md")

        exporter.export(emptyReport, outputFile)

        assertTrue(outputFile.exists(), "即使没有风险也应创建文件")
        val content = outputFile.readText()
        assertTrue(content.contains("资损风险分析报告"), "应包含标题")
        assertTrue(content.contains("总风险数 | 0"), "应显示 0 风险")
    }

    @Test
    fun `test AnalysisSummary getRiskDistribution`() {
        val summary = AnalysisSummary(
            totalFilesChanged = 0,
            totalMethodsChanged = 0,
            totalRisks = 10,
            criticalCount = 2,
            highCount = 3,
            mediumCount = 4,
            lowCount = 1,
            financialOperationCount = 0,
            databaseOperationCount = 0
        )

        val distribution = summary.getRiskDistribution()

        assertEquals(2, distribution[Severity.CRITICAL])
        assertEquals(3, distribution[Severity.HIGH])
        assertEquals(4, distribution[Severity.MEDIUM])
        assertEquals(1, distribution[Severity.LOW])
    }

    @Test
    fun `test MarkdownExporter includes file changes`() {
        val report = createTestReport()
        val exporter = MarkdownExporter()
        val outputFile = File(tempDir, "files-report.md")

        exporter.export(report, outputFile)

        val content = outputFile.readText()

        assertTrue(content.contains("变更文件"), "应包含变更文件列表")
        assertTrue(content.contains("PaymentService.java"), "应包含文件名")
        assertTrue(content.contains("MODIFIED") || content.contains("修改"), "应包含变更类型")
    }

    @Test
    fun `test MarkdownExporter formats code snippets`() {
        val reportWithCode = AnalysisReport(
            id = "code-report",
            generatedAt = LocalDateTime.now(),
            projectName = "CodeProject",
            baseBranch = "main",
            targetBranch = "feature",
            fileChanges = emptyList(),
            riskItems = listOf(
                RiskItem(
                    id = "code-risk",
                    ruleId = "TEST-001",
                    name = "测试风险",
                    description = "测试描述",
                    severity = Severity.HIGH,
                    riskLevel = RiskLevel.HIGH,
                    filePath = "/Test.java",
                    codeSnippet = "public void test() { }"
                )
            ),
            checkSuggestions = emptyList(),
            summary = AnalysisSummary(
                totalFilesChanged = 0,
                totalMethodsChanged = 0,
                totalRisks = 1,
                criticalCount = 0,
                highCount = 1,
                mediumCount = 0,
                lowCount = 0,
                financialOperationCount = 0,
                databaseOperationCount = 0
            )
        )

        val exporter = MarkdownExporter()
        val outputFile = File(tempDir, "code-report.md")

        exporter.export(reportWithCode, outputFile)

        val content = outputFile.readText()
        assertTrue(content.contains("```") || content.contains("代码"), "应包含代码片段标记或说明")
    }
}
