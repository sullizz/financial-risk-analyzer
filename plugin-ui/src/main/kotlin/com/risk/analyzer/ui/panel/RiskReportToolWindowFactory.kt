package com.risk.analyzer.ui.panel

import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.content.ContentFactory

/**
 * 风险报告 Tool Window 工厂
 */
class RiskReportToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val reportPanel = RiskReportPanel(project)
        val contentFactory = ContentFactory.getInstance()
        val content = contentFactory.createContent(reportPanel, "", false)
        toolWindow.contentManager.addContent(content)
    }

    override fun init(toolWindow: ToolWindow) {
        toolWindow.setTitle("Financial Risk Analyzer")
    }
}
