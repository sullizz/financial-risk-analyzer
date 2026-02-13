package com.risk.analyzer.rules.engine

import com.risk.analyzer.model.RuleContext
import com.risk.analyzer.model.RuleResult
import com.risk.analyzer.rules.rules.*

/**
 * 规则引擎实现
 */
class RuleEngineImpl {

    private val rules: MutableList<RiskRule> = mutableListOf()

    init {
        // 注册默认规则
        registerDefaultRules()
    }

    /**
     * 注册默认规则
     */
    private fun registerDefaultRules() {
        rules.add(AmountUpdateWithoutTransactionRule())
        rules.add(BigDecimalPrecisionRule())
        rules.add(FullTableUpdateRule())
        rules.add(InventoryDeductionRule())
        rules.add(UpstreamValidationRule())
        rules.add(ConcurrentControlRule())
        rules.add(NullCheckRule())
        rules.add(ExceptionHandlingRule())
    }

    /**
     * 添加自定义规则
     */
    fun addRule(rule: RiskRule) {
        rules.add(rule)
    }

    /**
     * 移除规则
     */
    fun removeRule(ruleId: String) {
        rules.removeIf { it.id == ruleId }
    }

    /**
     * 获取所有规则
     */
    fun getAllRules(): List<RiskRule> = rules.toList()

    /**
     * 执行所有规则检测
     */
    fun evaluateAll(context: RuleContext): List<RuleResult> {
        return rules.map { rule ->
            try {
                rule.evaluate(context)
            } catch (e: Exception) {
                RuleResult(
                    ruleId = rule.id,
                    ruleName = rule.name,
                    isViolation = false,
                    description = "规则执行异常: ${e.message}"
                )
            }
        }.filter { it.isViolation }
    }

    /**
     * 执行特定规则检测
     */
    fun evaluate(ruleId: String, context: RuleContext): RuleResult? {
        val rule = rules.find { it.id == ruleId } ?: return null
        return rule.evaluate(context)
    }

    /**
     * 批量执行规则检测
     */
    fun evaluateBatch(contexts: List<RuleContext>): Map<String, List<RuleResult>> {
        return contexts.associate { context ->
            Pair(context.methodName ?: context.className, evaluateAll(context))
        }
    }
}
