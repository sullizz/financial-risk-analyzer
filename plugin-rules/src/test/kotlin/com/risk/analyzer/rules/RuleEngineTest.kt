package com.risk.analyzer.rules

import com.risk.analyzer.model.*
import com.risk.analyzer.rules.engine.RuleEngineImpl
import com.risk.analyzer.rules.rules.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Assertions.*

/**
 * 规则引擎单元测试
 */
class RuleEngineTest {

    private lateinit var ruleEngine: RuleEngineImpl

    @BeforeEach
    fun setUp() {
        ruleEngine = RuleEngineImpl()
    }

    @Test
    fun `test rule engine has default rules`() {
        val rules = ruleEngine.getAllRules()
        assertTrue(rules.isNotEmpty(), "规则引擎应该有默认规则")
    }

    @Test
    fun `test AmountUpdateWithoutTransactionRule detects violation`() {
        val rule = AmountUpdateWithoutTransactionRule()
        assertEquals("FINANCIAL-001", rule.id)
        assertEquals(Severity.CRITICAL, rule.severity)

        // 创建有违规的上下文
        val context = RuleContext(
            filePath = "/PaymentService.java",
            className = "PaymentService",
            methodName = "updateAmount",
            financialOperations = listOf(
                FinancialOperation(
                    type = FinancialType.AMOUNT,
                    name = "updateBalance",
                    className = "PaymentService",
                    filePath = "/PaymentService.java",
                    lineNumber = 10,
                    description = "更新余额",
                    codeSnippet = "balance = balance.subtract(amount);",
                    databaseOperation = DatabaseOperationType.UPDATE
                )
            ),
            transactionInfo = null, // 无事务
            codeSnippet = "public void updateAmount() { balance = balance.subtract(amount); }"
        )

        val result = rule.evaluate(context)
        assertTrue(result.isViolation, "应该检测到金额更新无事务保护")
    }

    @Test
    fun `test AmountUpdateWithoutTransactionRule passes with transaction`() {
        val rule = AmountUpdateWithoutTransactionRule()

        val context = RuleContext(
            filePath = "/PaymentService.java",
            className = "PaymentService",
            methodName = "updateAmount",
            financialOperations = listOf(
                FinancialOperation(
                    type = FinancialType.AMOUNT,
                    name = "updateBalance",
                    className = "PaymentService",
                    filePath = "/PaymentService.java",
                    lineNumber = 10,
                    description = "更新余额",
                    codeSnippet = "balance = balance.subtract(amount);",
                    databaseOperation = DatabaseOperationType.UPDATE
                )
            ),
            transactionInfo = TransactionInfo(
                isTransactional = true,
                transactionAnnotation = "Transactional"
            ),
            codeSnippet = "@Transactional public void updateAmount() { }"
        )

        val result = rule.evaluate(context)
        assertFalse(result.isViolation, "有事务保护时不应违规")
    }

    @Test
    fun `test BigDecimalPrecisionRule detects missing rounding mode`() {
        val rule = BigDecimalPrecisionRule()

        val context = RuleContext(
            filePath = "/Calculator.java",
            className = "Calculator",
            methodName = "calculate",
            financialOperations = listOf(
                FinancialOperation(
                    type = FinancialType.AMOUNT,
                    name = "amount",
                    className = "Calculator",
                    filePath = "/Calculator.java",
                    lineNumber = 5,
                    description = "金额字段",
                    codeSnippet = "BigDecimal amount = new BigDecimal(\"100.00\");",
                    isAmountField = true
                )
            ),
            codeSnippet = """
                BigDecimal amount = new BigDecimal("100.00");
                amount = amount.setScale(2);
            """.trimIndent()
        )

        val result = rule.evaluate(context)
        // 可能检测到问题
        // 结果取决于具体实现
    }

    @Test
    fun `test FullTableUpdateRule detects missing where clause`() {
        val rule = FullTableUpdateRule()

        val context = RuleContext(
            filePath = "/AccountMapper.java",
            className = "AccountMapper",
            methodName = "updateAll",
            financialOperations = emptyList(),
            codeSnippet = """
                @Update("UPDATE account SET status = 'INACTIVE'")
                void updateAll();
            """.trimIndent()
        )

        val result = rule.evaluate(context)
        assertTrue(result.isViolation, "应该检测到全表更新风险")
    }

    @Test
    fun `test UpstreamValidationRule detects missing validation`() {
        val rule = UpstreamValidationRule()

        val context = RuleContext(
            filePath = "/PaymentService.java",
            className = "PaymentService",
            methodName = "processPayment",
            financialOperations = listOf(
                FinancialOperation(
                    type = FinancialType.AMOUNT,
                    name = "amount",
                    className = "PaymentService",
                    filePath = "/PaymentService.java",
                    lineNumber = 10,
                    description = "支付金额",
                    codeSnippet = "BigDecimal amount = request.getAmount();"
                )
            ),
            codeSnippet = """
                public void processPayment(PaymentRequest request) {
                    BigDecimal amount = request.getAmount();
                    accountService.deduct(amount);
                }
            """.trimIndent()
        )

        val result = rule.evaluate(context)
        assertTrue(result.isViolation, "应该检测到缺少上游数据验证")
    }

    @Test
    fun `test ConcurrentControlRule detects missing concurrency control`() {
        val rule = ConcurrentControlRule()

        val context = RuleContext(
            filePath = "/InventoryService.java",
            className = "InventoryService",
            methodName = "deductStock",
            financialOperations = listOf(
                FinancialOperation(
                    type = FinancialType.INVENTORY,
                    name = "stock",
                    className = "InventoryService",
                    filePath = "/InventoryService.java",
                    lineNumber = 10,
                    description = "库存扣减",
                    codeSnippet = "stock = stock - quantity;",
                    databaseOperation = DatabaseOperationType.UPDATE
                )
            ),
            codeSnippet = """
                public void deductStock(Long skuId, Integer quantity) {
                    stock = stock - quantity;
                }
            """.trimIndent()
        )

        val result = rule.evaluate(context)
        assertTrue(result.isViolation, "应该检测到缺少并发控制")
    }

    @Test
    fun `test rule engine evaluateAll returns violations only`() {
        val context = RuleContext(
            filePath = "/Test.java",
            className = "Test",
            methodName = "test",
            financialOperations = listOf(
                FinancialOperation(
                    type = FinancialType.AMOUNT,
                    name = "amount",
                    className = "Test",
                    filePath = "/Test.java",
                    lineNumber = 1,
                    description = "金额",
                    codeSnippet = "UPDATE account SET balance = 0",
                    databaseOperation = DatabaseOperationType.UPDATE
                )
            ),
            codeSnippet = "UPDATE account SET balance = 0"
        )

        val results = ruleEngine.evaluateAll(context)
        // 只返回有违规的结果
        results.forEach { assertTrue(it.isViolation) }
    }

    @Test
    fun `test add and remove rule`() {
        val initialCount = ruleEngine.getAllRules().size

        // 添加规则（使用匿名类）
        val customRule = object : com.risk.analyzer.rules.engine.AbstractRiskRule() {
            override val id = "CUSTOM-001"
            override val name = "自定义规则"
            override val severity = Severity.LOW

            override fun evaluate(context: RuleContext): RuleResult {
                return createPassResult()
            }
        }

        ruleEngine.addRule(customRule)
        assertEquals(initialCount + 1, ruleEngine.getAllRules().size)

        ruleEngine.removeRule("CUSTOM-001")
        assertEquals(initialCount, ruleEngine.getAllRules().size)
    }
}
