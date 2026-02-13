package com.risk.analyzer.llm

import com.risk.analyzer.llm.prompt.FinancialRiskPromptBuilder
import com.risk.analyzer.model.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

/**
 * LLM 模块单元测试
 */
class PromptBuilderTest {

    private val promptBuilder = FinancialRiskPromptBuilder()

    @Test
    fun `test buildSystemPrompt contains required sections`() {
        val systemPrompt = promptBuilder.buildSystemPrompt()

        assertTrue(systemPrompt.contains("金融系统架构师"), "系统提示应包含角色定义")
        assertTrue(systemPrompt.contains("金额计算风险"), "系统提示应包含金额风险维度")
        assertTrue(systemPrompt.contains("数据一致性风险"), "系统提示应包含一致性风险维度")
        assertTrue(systemPrompt.contains("并发控制风险"), "系统提示应包含并发风险维度")
        assertTrue(systemPrompt.contains("JSON"), "系统提示应要求 JSON 格式输出")
    }

    @Test
    fun `test buildUserPrompt with file changes`() {
        val fileChanges = listOf(
            FileChange(
                filePath = "/PaymentService.java",
                changeType = ChangeType.MODIFIED,
                newContent = "public void updateAmount(BigDecimal amount) { this.amount = amount; }"
            )
        )

        val operations = listOf(
            FinancialOperation(
                type = FinancialType.AMOUNT,
                name = "amount",
                className = "PaymentService",
                filePath = "/PaymentService.java",
                lineNumber = 10,
                description = "金额字段",
                codeSnippet = "private BigDecimal amount;",
                databaseOperation = DatabaseOperationType.UPDATE,
                isAmountField = true
            )
        )

        val userPrompt = promptBuilder.buildUserPrompt(fileChanges, operations)

        assertTrue(userPrompt.contains("PaymentService.java"), "用户提示应包含文件路径")
        assertTrue(userPrompt.contains("AMOUNT"), "用户提示应包含操作类型")
        assertTrue(userPrompt.contains("变更文件列表"), "用户提示应包含变更文件列表")
        assertTrue(userPrompt.contains("金融操作"), "用户提示应包含金融操作信息")
    }

    @Test
    fun `test buildUserPrompt with empty changes`() {
        val userPrompt = promptBuilder.buildUserPrompt(emptyList(), emptyList())

        assertTrue(userPrompt.contains("代码变更分析请求"), "即使没有变更也应生成提示")
    }

    @Test
    fun `test buildSingleFilePrompt`() {
        val content = """
            package com.test;

            public class PaymentService {
                private BigDecimal balance;

                public void updateBalance(BigDecimal amount) {
                    this.balance = amount;
                }
            }
        """.trimIndent()

        val operations = listOf(
            FinancialOperation(
                type = FinancialType.AMOUNT,
                name = "balance",
                className = "PaymentService",
                filePath = "/PaymentService.java",
                lineNumber = 4,
                description = "余额字段",
                codeSnippet = "private BigDecimal balance;",
                isAmountField = true
            )
        )

        val prompt = promptBuilder.buildSingleFilePrompt("/PaymentService.java", content, operations)

        assertTrue(prompt.contains("/PaymentService.java"), "提示应包含文件路径")
        assertTrue(prompt.contains("PaymentService"), "提示应包含类名")
        assertTrue(prompt.contains("balance"), "提示应包含金融操作")
    }

    @Test
    fun `test buildSqlAnalysisPrompt`() {
        val sqlStatements = listOf(
            "UPDATE account SET balance = balance - ? WHERE id = ?",
            "SELECT * FROM account WHERE id = ?"
        )

        val prompt = promptBuilder.buildSqlAnalysisPrompt(sqlStatements, "AccountMapper")

        assertTrue(prompt.contains("SQL"), "提示应包含 SQL 关键字")
        assertTrue(prompt.contains("AccountMapper"), "提示应包含 Mapper 信息")
        assertTrue(prompt.contains("UPDATE"), "提示应包含 UPDATE 语句")
        assertTrue(prompt.contains("SELECT"), "提示应包含 SELECT 语句")
    }

    @Test
    fun `test buildUserPrompt truncates large files`() {
        val largeContent = "x".repeat(1000) + "\n" + "y".repeat(1000)
        val fileChanges = listOf(
            FileChange(
                filePath = "/LargeFile.java",
                changeType = ChangeType.MODIFIED,
                newContent = largeContent
            )
        )

        val userPrompt = promptBuilder.buildUserPrompt(fileChanges, emptyList())

        // 应该截断大文件
        assertTrue(userPrompt.length < largeContent.length + 1000, "大文件应该被截断")
    }

    @Test
    fun `test buildUserPrompt groups operations by type`() {
        val operations = listOf(
            FinancialOperation(
                type = FinancialType.AMOUNT,
                name = "amount1",
                className = "Test",
                filePath = "/Test.java",
                lineNumber = 1,
                description = "金额1",
                codeSnippet = "code1"
            ),
            FinancialOperation(
                type = FinancialType.AMOUNT,
                name = "amount2",
                className = "Test",
                filePath = "/Test.java",
                lineNumber = 2,
                description = "金额2",
                codeSnippet = "code2"
            ),
            FinancialOperation(
                type = FinancialType.ACCOUNT,
                name = "accountId",
                className = "Test",
                filePath = "/Test.java",
                lineNumber = 3,
                description = "账户",
                codeSnippet = "code3"
            )
        )

        val userPrompt = promptBuilder.buildUserPrompt(emptyList(), operations)

        assertTrue(userPrompt.contains("AMOUNT"), "提示应包含 AMOUNT 类型分组")
        assertTrue(userPrompt.contains("ACCOUNT"), "提示应包含 ACCOUNT 类型分组")
    }
}
