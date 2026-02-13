package com.risk.analyzer.action

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.risk.analyzer.config.FinancialRiskSettings
import com.risk.analyzer.model.AnalysisReport
import com.risk.analyzer.parser.JavaCodeParser
import com.risk.analyzer.service.AnalysisOrchestrator

/**
 * 分析资损风险操作
 */
class AnalyzeRiskAction : AnAction() {

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return

        // 获取配置
        val settings = FinancialRiskSettings.getInstance()

        // 确定基准分支
        val baseBranch = if (settings.autoDetectBaseBranch) {
            // 尝试自动检测
            "main" // 简化处理，实际应该调用 GitChangeAnalyzer.detectBaseBranch()
        } else {
            settings.baseBranch
        }

        // 显示进度对话框
        ProgressManager.getInstance().run(object : Task.Modal(project, "分析资损风险", true) {
            private var analysisReport: AnalysisReport? = null
            private var errorMessage: String? = null

            override fun run(indicator: ProgressIndicator) {
                indicator.text = "正在分析代码变更..."
                indicator.isIndeterminate = false

                try {
                    val orchestrator = AnalysisOrchestrator(project)
                    analysisReport = orchestrator.analyze(baseBranch, indicator)
                    indicator.fraction = 1.0
                } catch (ex: Exception) {
                    errorMessage = "分析失败: ${ex.message}"
                }
            }

            override fun onSuccess() {
                // 在 EDT 上显示结果
                val report = analysisReport
                val error = errorMessage

                if (error != null) {
                    showError(project, error)
                } else if (report != null) {
                    showAnalysisResult(project, report)
                }
            }
        })
    }

    override fun update(e: AnActionEvent) {
        val project = e.project
        e.presentation.isEnabledAndVisible = project != null
    }

    private fun showAnalysisResult(project: Project, report: AnalysisReport) {
        val message = buildString {
            append("分析完成！\n\n")
            append("变更文件: ${report.summary.totalFilesChanged}\n")
            append("风险总数: ${report.summary.totalRisks}\n")
            append("  - 严重: ${report.summary.criticalCount}\n")
            append("  - 高: ${report.summary.highCount}\n")
            append("  - 中: ${report.summary.mediumCount}\n")
            append("  - 低: ${report.summary.lowCount}\n")
        }

        Messages.showInfoMessage(project, message, "资损风险分析结果")
    }

    private fun showError(project: Project, message: String) {
        Messages.showErrorDialog(project, message, "分析错误")
    }
}

/**
 * 分析当前文件资损风险操作
 */
class AnalyzeCurrentFileAction : AnAction() {

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val file = e.getData(CommonDataKeys.PSI_FILE) ?: return
        val fileName = file.name

        ProgressManager.getInstance().run(object : Task.Modal(project, "分析当前文件", true) {
            private var parsedResult: JavaCodeParser.ParsedJavaFile? = null
            private var errorMessage: String? = null

            override fun run(indicator: ProgressIndicator) {
                indicator.text = "正在分析 $fileName..."

                try {
                    val orchestrator = AnalysisOrchestrator(project)
                    parsedResult = orchestrator.analyzeFile(file, indicator)
                } catch (ex: Exception) {
                    errorMessage = "分析失败: ${ex.message}"
                }
            }

            override fun onSuccess() {
                // 在 EDT 上显示结果
                val result = parsedResult
                val error = errorMessage

                if (error != null) {
                    showError(project, error)
                } else if (result != null) {
                    showFileAnalysisResult(project, fileName, result)
                }
            }
        })
    }

    override fun update(e: AnActionEvent) {
        val project = e.project
        val file = e.getData(CommonDataKeys.PSI_FILE)
        // 只对 Java 文件显示此操作
        e.presentation.isEnabledAndVisible = project != null && file != null && file.name.endsWith(".java")
    }

    private fun showFileAnalysisResult(
        project: Project,
        fileName: String,
        result: JavaCodeParser.ParsedJavaFile
    ) {
        val message = buildString {
            append("文件: $fileName\n\n")
            append("金融操作数: ${result.financialOperations.size}\n")
            append("数据库操作数: ${result.databaseOperations.size}\n")
            val txInfo = result.transactionInfo
            if (txInfo != null) {
                append("事务保护: ${if (txInfo.isTransactional) "是" else "否"}\n")
            }
        }

        Messages.showInfoMessage(project, message, "文件分析结果")
    }

    private fun showError(project: Project, message: String) {
        Messages.showErrorDialog(project, message, "分析错误")
    }
}
