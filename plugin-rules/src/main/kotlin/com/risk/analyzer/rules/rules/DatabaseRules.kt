package com.risk.analyzer.rules.rules

import com.risk.analyzer.model.*
import com.risk.analyzer.rules.engine.AbstractRiskRule

/**
 * 规则 DATABASE-001: 全表更新风险
 */
class FullTableUpdateRule : AbstractRiskRule() {
    override val id = "DATABASE-001"
    override val name = "全表更新/删除风险"
    override val severity = Severity.CRITICAL

    override fun evaluate(context: RuleContext): RuleResult {
        val codeSnippet = context.codeSnippet ?: return createPassResult()
        val codeLower = codeSnippet.lowercase()

        // 检查 UPDATE/DELETE 语句
        val hasUpdate = codeLower.contains("update ") || codeLower.contains("@update")
        val hasDelete = codeLower.contains("delete ") || codeLower.contains("@delete")

        if (!hasUpdate && !hasDelete) {
            return createPassResult()
        }

        // 检查是否有 WHERE 条件
        val hasWhere = codeLower.contains("where ") ||
                      codeLower.contains("<where>") ||
                      codeLower.contains("if test") ||
                      codeLower.contains("@param")

        if (!hasWhere) {
            return createViolationResult(
                description = "检测到可能的 ${if (hasUpdate) "UPDATE" else "DELETE"} 全表操作，缺少 WHERE 条件限制",
                suggestion = "请添加 WHERE 条件限制更新/删除范围，或使用 LIMIT 子句限制影响行数"
            )
        }

        return createPassResult()
    }
}

/**
 * 规则 INVENTORY-001: 库存扣减缺少校验
 */
class InventoryDeductionRule : AbstractRiskRule() {
    override val id = "INVENTORY-001"
    override val name = "库存扣减风险"
    override val severity = Severity.HIGH

    override fun evaluate(context: RuleContext): RuleResult {
        val inventoryOps = context.financialOperations.filter { it.type == FinancialType.INVENTORY }
        if (inventoryOps.isEmpty()) {
            return createPassResult()
        }

        val codeSnippet = context.codeSnippet ?: return createPassResult()
        val codeLower = codeSnippet.lowercase()

        // 检查库存扣减操作
        val hasDeduction = codeLower.contains("-") ||
                          codeLower.contains("subtract") ||
                          codeLower.contains("deduct") ||
                          codeLower.contains("decrease")

        if (!hasDeduction) {
            return createPassResult()
        }

        // 检查是否有库存校验
        val hasValidation = codeLower.contains("if ") ||
                           codeLower.contains("check") ||
                           codeLower.contains("validate") ||
                           codeLower.contains("available") ||
                           codeLower.contains(">=") ||
                           codeLower.contains("<=")

        // 检查是否有乐观锁
        val hasOptimisticLock = codeLower.contains("version") ||
                                codeLower.contains("cas") ||
                                codeLower.contains("compareandset")

        // 检查是否有数据库级约束
        val hasDbConstraint = codeLower.contains("where") &&
                              (codeLower.contains(">") || codeLower.contains(">="))

        if (!hasValidation && !hasOptimisticLock && !hasDbConstraint) {
            return createViolationResult(
                description = "库存扣减操作缺少校验或并发控制，可能导致超卖",
                suggestion = "建议添加库存充足性校验，或使用乐观锁/数据库条件更新防止超卖",
                lineNumber = inventoryOps.first().lineNumber
            )
        }

        return createPassResult()
    }
}
