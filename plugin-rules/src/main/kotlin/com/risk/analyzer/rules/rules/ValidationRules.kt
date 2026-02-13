package com.risk.analyzer.rules.rules

import com.risk.analyzer.model.*
import com.risk.analyzer.rules.engine.AbstractRiskRule

/**
 * 规则 VALIDATION-001: 上游数据缺少验证
 */
class UpstreamValidationRule : AbstractRiskRule() {
    override val id = "VALIDATION-001"
    override val name = "上游数据缺少验证"
    override val severity = Severity.HIGH

    override fun evaluate(context: RuleContext): RuleResult {
        val financialOps = context.financialOperations
        if (financialOps.isEmpty()) {
            return createPassResult()
        }

        val codeSnippet = context.codeSnippet ?: return createPassResult()
        val codeLower = codeSnippet.lowercase()

        // 检查是否有参数校验
        val hasValidation = codeLower.contains("validate") ||
                           codeLower.contains("check") ||
                           codeLower.contains("verify") ||
                           codeLower.contains("require") ||
                           codeLower.contains("assert") ||
                           codeLower.contains("precondition") ||
                           codeLower.contains("if ") ||
                           codeLower.contains("@notnull") ||
                           codeLower.contains("@notblank") ||
                           codeLower.contains("@valid")

        if (!hasValidation) {
            return createViolationResult(
                description = "金融操作前缺少对上游数据的验证",
                suggestion = "建议添加参数校验：非空检查、范围检查、格式检查等"
            )
        }

        return createPassResult()
    }
}

/**
 * 规则 CONCURRENT-001: 并发控制风险
 */
class ConcurrentControlRule : AbstractRiskRule() {
    override val id = "CONCURRENT-001"
    override val name = "并发控制风险"
    override val severity = Severity.HIGH

    override fun evaluate(context: RuleContext): RuleResult {
        val financialOps = context.financialOperations
        if (financialOps.isEmpty()) {
            return createPassResult()
        }

        val codeSnippet = context.codeSnippet ?: return createPassResult()
        val codeLower = codeSnippet.lowercase()

        // 检查是否涉及状态变更
        val hasStateChange = financialOps.any {
            it.databaseOperation == DatabaseOperationType.UPDATE ||
            it.databaseOperation == DatabaseOperationType.INSERT ||
            it.databaseOperation == DatabaseOperationType.DELETE
        }

        if (!hasStateChange) {
            return createPassResult()
        }

        // 检查是否有并发控制机制
        val hasConcurrencyControl = codeLower.contains("synchronized") ||
                                    codeLower.contains("lock") ||
                                    codeLower.contains("version") ||
                                    codeLower.contains("@transactional") ||
                                    codeLower.contains("redis") ||
                                    codeLower.contains("distributedlock") ||
                                    codeLower.contains("concurrent")

        if (!hasConcurrencyControl && context.transactionInfo?.isTransactional != true) {
            return createViolationResult(
                description = "金融状态变更操作缺少并发控制机制",
                suggestion = "建议使用数据库事务、分布式锁或乐观锁机制保护并发操作"
            )
        }

        return createPassResult()
    }
}

/**
 * 规则 NULL-001: 空值检查风险
 */
class NullCheckRule : AbstractRiskRule() {
    override val id = "NULL-001"
    override val name = "空值检查缺失"
    override val severity = Severity.MEDIUM

    override fun evaluate(context: RuleContext): RuleResult {
        val financialOps = context.financialOperations
        if (financialOps.isEmpty()) {
            return createPassResult()
        }

        val codeSnippet = context.codeSnippet ?: return createPassResult()

        // 检查是否有空值检查
        val hasNullCheck = codeSnippet.contains("!= null") ||
                          codeSnippet.contains("== null") ||
                          codeSnippet.contains("Objects.requireNonNull") ||
                          codeSnippet.contains("Optional.of") ||
                          codeSnippet.contains("ifPresent") ||
                          codeSnippet.contains("orElse") ||
                          codeSnippet.contains("@NotNull") ||
                          codeSnippet.contains("@NonNull")

        // 检查是否有方法调用（可能需要空值检查）
        val hasMethodCall = codeSnippet.contains("().")

        if (!hasNullCheck && hasMethodCall) {
            return createViolationResult(
                description = "金融操作代码可能存在空指针风险",
                suggestion = "建议对上游返回的数据添加空值检查"
            )
        }

        return createPassResult()
    }
}

/**
 * 规则 EXCEPTION-001: 异常处理风险
 */
class ExceptionHandlingRule : AbstractRiskRule() {
    override val id = "EXCEPTION-001"
    override val name = "异常处理缺失"
    override val severity = Severity.MEDIUM

    override fun evaluate(context: RuleContext): RuleResult {
        val financialOps = context.financialOperations
        if (financialOps.isEmpty()) {
            return createPassResult()
        }

        val codeSnippet = context.codeSnippet ?: return createPassResult()

        // 检查是否有 try-catch
        val hasTryCatch = codeSnippet.contains("try ") ||
                         codeSnippet.contains("catch ") ||
                         codeSnippet.contains("throws ")

        // 检查是否是关键操作
        val isCriticalOperation = financialOps.any {
            it.type == FinancialType.AMOUNT || it.type == FinancialType.ACCOUNT
        }

        if (!hasTryCatch && isCriticalOperation) {
            return createViolationResult(
                description = "关键金融操作缺少异常处理机制",
                suggestion = "建议添加 try-catch 块处理可能的异常，并考虑重试或补偿机制"
            )
        }

        return createPassResult()
    }
}
