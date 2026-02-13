package com.risk.analyzer.rules.engine

import com.risk.analyzer.model.*

/**
 * 规则接口
 */
interface RiskRule {
    val id: String
    val name: String
    val description: String
    val severity: Severity

    fun evaluate(context: RuleContext): RuleResult
}

/**
 * 抽象规则基类
 */
abstract class AbstractRiskRule : RiskRule {
    override val description: String = ""

    protected fun createViolationResult(description: String, suggestion: String, lineNumber: Int? = null): RuleResult {
        return RuleResult(
            ruleId = id,
            ruleName = name,
            isViolation = true,
            severity = severity,
            description = description,
            suggestion = suggestion,
            lineNumber = lineNumber
        )
    }

    protected fun createPassResult(): RuleResult {
        return RuleResult(
            ruleId = id,
            ruleName = name,
            isViolation = false
        )
    }
}
