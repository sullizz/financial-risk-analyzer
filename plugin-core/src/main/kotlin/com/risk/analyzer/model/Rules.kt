package com.risk.analyzer.model

/**
 * 规则上下文
 */
data class RuleContext(
    val filePath: String,
    val className: String,
    val methodName: String?,
    val financialOperations: List<FinancialOperation> = emptyList(),
    val transactionInfo: TransactionInfo? = null,
    val databaseOperations: List<DatabaseOperationType> = emptyList(),
    val codeSnippet: String? = null,
    val methodChanges: List<MethodChange> = emptyList()
)

/**
 * 规则检测结果
 */
data class RuleResult(
    val ruleId: String,                         // 规则 ID
    val ruleName: String,                       // 规则名称
    val isViolation: Boolean,                   // 是否违规
    val severity: Severity = Severity.MEDIUM,   // 严重程度
    val description: String = "",               // 描述
    val suggestion: String = "",                // 建议
    val lineNumber: Int? = null,                // 行号
    val codeSnippet: String? = null             // 代码片段
)

/**
 * 风险项
 */
data class RiskItem(
    val id: String,                             // 风险 ID
    val ruleId: String,                         // 关联的规则 ID
    val name: String,                           // 风险名称
    val description: String,                    // 风险描述
    val severity: Severity,                     // 严重程度
    val riskLevel: RiskLevel,                   // 风险等级
    val filePath: String,                       // 文件路径
    val className: String? = null,              // 类名
    val methodName: String? = null,             // 方法名
    val lineNumber: Int? = null,                // 行号
    val codeSnippet: String? = null,            // 代码片段
    val suggestion: String? = null,             // 修复建议
    val llmAnalysis: String? = null             // LLM 分析结果
)
