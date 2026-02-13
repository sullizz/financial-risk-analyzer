package com.risk.analyzer.model

import java.time.LocalDateTime

/**
 * 核对建议
 */
data class CheckSuggestion(
    val category: CheckCategory,                // 核对类别
    val title: String,                          // 标题
    val description: String,                    // 描述
    val implementation: String,                 // 实现方式
    val sqlTemplate: String? = null,            // SQL 模板
    val codeExample: String? = null,            // 代码示例
    val checkpoints: List<String> = emptyList(), // 检查点
    val relatedRiskIds: List<String> = emptyList() // 关联的风险 ID
)

/**
 * 分析报告
 */
data class AnalysisReport(
    val id: String,                             // 报告 ID
    val generatedAt: LocalDateTime = LocalDateTime.now(), // 生成时间
    val projectName: String,                    // 项目名称
    val baseBranch: String,                     // 基准分支
    val targetBranch: String,                   // 目标分支
    val fileChanges: List<FileChange>,          // 文件变更列表
    val riskItems: List<RiskItem>,              // 风险项列表
    val checkSuggestions: List<CheckSuggestion>,// 核对建议列表
    val summary: AnalysisSummary                // 分析摘要
)

/**
 * 分析摘要
 */
data class AnalysisSummary(
    val totalFilesChanged: Int,                 // 变更文件总数
    val totalMethodsChanged: Int,               // 变更方法总数
    val totalRisks: Int,                        // 风险总数
    val criticalCount: Int,                     // 严重风险数
    val highCount: Int,                         // 高风险数
    val mediumCount: Int,                       // 中风险数
    val lowCount: Int,                          // 低风险数
    val financialOperationCount: Int,           // 金融操作数
    val databaseOperationCount: Int             // 数据库操作数
) {
    fun getRiskDistribution(): Map<Severity, Int> {
        return mapOf(
            Severity.CRITICAL to criticalCount,
            Severity.HIGH to highCount,
            Severity.MEDIUM to mediumCount,
            Severity.LOW to lowCount
        )
    }
}
