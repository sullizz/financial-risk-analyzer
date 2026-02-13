package com.risk.analyzer.ui.exporter

import com.risk.analyzer.model.*
import java.io.File
import java.time.format.DateTimeFormatter

/**
 * Markdown 导出器
 */
class MarkdownExporter {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun export(report: AnalysisReport, file: File) {
        val content = buildMarkdownContent(report)
        file.writeText(content)
    }

    private fun buildMarkdownContent(report: AnalysisReport): String {
        val sb = StringBuilder()

        // 标题
        sb.appendLine("# 资损风险分析报告")
        sb.appendLine()

        // 基本信息
        sb.appendLine("> 生成时间: ${report.generatedAt.format(dateFormatter)}")
        sb.appendLine(">")
        sb.appendLine("> 项目: ${report.projectName}")
        sb.appendLine(">")
        sb.appendLine("> 分支: ${report.baseBranch} → ${report.targetBranch}")
        sb.appendLine()

        // 分析摘要
        sb.appendLine("## 分析摘要")
        sb.appendLine()
        sb.appendLine("| 指标 | 数量 |")
        sb.appendLine("|------|------|")
        sb.appendLine("| 变更文件 | ${report.summary.totalFilesChanged} |")
        sb.appendLine("| 变更方法 | ${report.summary.totalMethodsChanged} |")
        sb.appendLine("| 总风险数 | ${report.summary.totalRisks} |")
        sb.appendLine("| 金融操作 | ${report.summary.financialOperationCount} |")
        sb.appendLine("| 数据库操作 | ${report.summary.databaseOperationCount} |")
        sb.appendLine()

        // 风险分布
        sb.appendLine("### 风险分布")
        sb.appendLine()
        sb.appendLine("| 严重程度 | 数量 |")
        sb.appendLine("|----------|------|")
        if (report.summary.criticalCount > 0) {
            sb.appendLine("| 🔴 严重 | ${report.summary.criticalCount} |")
        }
        if (report.summary.highCount > 0) {
            sb.appendLine("| 🟠 高 | ${report.summary.highCount} |")
        }
        if (report.summary.mediumCount > 0) {
            sb.appendLine("| 🟡 中 | ${report.summary.mediumCount} |")
        }
        if (report.summary.lowCount > 0) {
            sb.appendLine("| 🟢 低 | ${report.summary.lowCount} |")
        }
        sb.appendLine()

        // 风险列表
        if (report.riskItems.isNotEmpty()) {
            sb.appendLine("## 风险列表")
            sb.appendLine()

            // 按严重程度分组
            val groupedRisks = report.riskItems.groupBy { it.severity }

            // CRITICAL
            groupedRisks[Severity.CRITICAL]?.let { risks ->
                sb.appendLine("### 🔴 CRITICAL")
                sb.appendLine()
                risks.forEachIndexed { index, risk ->
                    sb.appendLine("#### ${index + 1}. ${risk.name}")
                    sb.appendLine()
                    sb.appendLine("- **规则ID**: ${risk.ruleId}")
                    sb.appendLine("- **描述**: ${risk.description}")
                    sb.appendLine("- **位置**: ${buildLocation(risk)}")
                    risk.suggestion?.let {
                        sb.appendLine("- **建议**: $it")
                    }
                    risk.codeSnippet?.let {
                        sb.appendLine("- **代码片段**:")
                        sb.appendLine("```java")
                        sb.appendLine(it.take(200))
                        sb.appendLine("```")
                    }
                    sb.appendLine()
                }
            }

            // HIGH
            groupedRisks[Severity.HIGH]?.let { risks ->
                sb.appendLine("### 🟠 HIGH")
                sb.appendLine()
                risks.forEachIndexed { index, risk ->
                    sb.appendLine("#### ${index + 1}. ${risk.name}")
                    sb.appendLine()
                    sb.appendLine("- **规则ID**: ${risk.ruleId}")
                    sb.appendLine("- **描述**: ${risk.description}")
                    sb.appendLine("- **位置**: ${buildLocation(risk)}")
                    risk.suggestion?.let {
                        sb.appendLine("- **建议**: $it")
                    }
                    risk.codeSnippet?.let {
                        sb.appendLine("- **代码片段**:")
                        sb.appendLine("```java")
                        sb.appendLine(it.take(200))
                        sb.appendLine("```")
                    }
                    sb.appendLine()
                }
            }

            // MEDIUM
            groupedRisks[Severity.MEDIUM]?.let { risks ->
                sb.appendLine("### 🟡 MEDIUM")
                sb.appendLine()
                risks.forEach { risk ->
                    sb.appendLine("- **${risk.name}** (${risk.ruleId})")
                    sb.appendLine("  - ${risk.description}")
                    sb.appendLine("  - 位置: ${buildLocation(risk)}")
                }
                sb.appendLine()
            }

            // LOW
            groupedRisks[Severity.LOW]?.let { risks ->
                sb.appendLine("### 🟢 LOW")
                sb.appendLine()
                risks.forEach { risk ->
                    sb.appendLine("- **${risk.name}** (${risk.ruleId}): ${risk.description}")
                }
                sb.appendLine()
            }
        }

        // 核对建议
        if (report.checkSuggestions.isNotEmpty()) {
            sb.appendLine("## 核对建议")
            sb.appendLine()

            val groupedSuggestions = report.checkSuggestions.groupBy { it.category }

            groupedSuggestions.forEach { (category, suggestions) ->
                val categoryName = when (category) {
                    CheckCategory.UPSTREAM -> "上游核对"
                    CheckCategory.INTERNAL -> "内部核对"
                    CheckCategory.UPSTREAM_DOWNSTREAM -> "上下游核对"
                    CheckCategory.BYPASS -> "旁路核对"
                    CheckCategory.CONSISTENCY -> "一致性核对"
                    CheckCategory.CORRECTNESS -> "正确性核对"
                }

                sb.appendLine("### $categoryName")
                sb.appendLine()

                suggestions.forEach { suggestion ->
                    sb.appendLine("#### ${suggestion.title}")
                    sb.appendLine()
                    sb.appendLine(suggestion.description)
                    sb.appendLine()

                    suggestion.implementation?.takeIf { it.isNotBlank() }?.let {
                        sb.appendLine("**实现方式:**")
                        sb.appendLine("```")
                        sb.appendLine(it)
                        sb.appendLine("```")
                        sb.appendLine()
                    }

                    suggestion.codeExample?.takeIf { it.isNotBlank() }?.let {
                        sb.appendLine("**代码示例:**")
                        sb.appendLine("```java")
                        sb.appendLine(it)
                        sb.appendLine("```")
                        sb.appendLine()
                    }

                    if (suggestion.checkpoints.isNotEmpty()) {
                        sb.appendLine("**检查点:**")
                        suggestion.checkpoints.forEach { checkpoint ->
                            sb.appendLine("- [ ] $checkpoint")
                        }
                        sb.appendLine()
                    }
                }
            }
        }

        // 变更文件列表
        if (report.fileChanges.isNotEmpty()) {
            sb.appendLine("## 变更文件")
            sb.appendLine()
            report.fileChanges.forEach { change ->
                sb.appendLine("- `${change.filePath}` (${change.changeType})")
            }
            sb.appendLine()
        }

        // 页脚
        sb.appendLine("---")
        sb.appendLine()
        sb.appendLine("*由 Financial Risk Analyzer 生成*")

        return sb.toString()
    }

    private fun buildLocation(risk: RiskItem): String {
        val sb = StringBuilder(risk.filePath)
        risk.className?.let { sb.append("#$it") }
        risk.methodName?.let { sb.append(".$it()") }
        risk.lineNumber?.let { sb.append(":$it") }
        return sb.toString()
    }
}
