package com.risk.analyzer.rules.rules

import com.risk.analyzer.model.*
import com.risk.analyzer.rules.engine.AbstractRiskRule

/**
 * 规则 FINANCIAL-001: 金额更新无事务保护
 */
class AmountUpdateWithoutTransactionRule : AbstractRiskRule() {
    override val id = "FINANCIAL-001"
    override val name = "金额更新无事务保护"
    override val severity = Severity.CRITICAL

    override fun evaluate(context: RuleContext): RuleResult {
        val amountUpdates = context.financialOperations
            .filter { it.type == FinancialType.AMOUNT && it.databaseOperation == DatabaseOperationType.UPDATE }

        val transactionInfo = context.transactionInfo
        val violations = amountUpdates.filter {
            transactionInfo == null || !transactionInfo.isTransactional
        }

        return if (violations.isNotEmpty()) {
            createViolationResult(
                description = "发现 ${violations.size} 处金额更新操作未在事务中执行",
                suggestion = "建议在方法上添加 @Transactional 注解，确保金额更新的原子性",
                lineNumber = violations.first().lineNumber
            )
        } else {
            createPassResult()
        }
    }
}

/**
 * 规则 FINANCIAL-002: BigDecimal 精度问题
 */
class BigDecimalPrecisionRule : AbstractRiskRule() {
    override val id = "FINANCIAL-002"
    override val name = "BigDecimal 精度风险"
    override val severity = Severity.HIGH

    override fun evaluate(context: RuleContext): RuleResult {
        val codeSnippet = context.codeSnippet ?: return createPassResult()

        // 检查危险的 BigDecimal 操作
        val dangerousPatterns = listOf(
            Regex("""new\s+BigDecimal\s*\(\s*["']?\d+\.?\d*["']?\s*\)"""),
            Regex("""\.setScale\s*\([^)]*\)"""),
            Regex("""BigDecimal\.valueOf\s*\(""")
        )

        val warnings = mutableListOf<String>()

        dangerousPatterns.forEach { pattern ->
            if (pattern.containsMatchIn(codeSnippet)) {
                // 检查是否指定了 RoundingMode
                if (!codeSnippet.contains("RoundingMode")) {
                    warnings.add("BigDecimal 操作缺少明确的舍入模式")
                }
            }
        }

        // 检查精度问题
        context.financialOperations.filter { it.isAmountField }.forEach { op ->
            if (op.precision == null && op.scale == null) {
                warnings.add("金额字段 ${op.name} 未指定精度")
            }
        }

        return if (warnings.isNotEmpty()) {
            createViolationResult(
                description = warnings.joinToString("; "),
                suggestion = "建议使用 String 构造函数创建 BigDecimal，并明确指定精度和舍入模式"
            )
        } else {
            createPassResult()
        }
    }
}
