package com.risk.analyzer.ui.panel

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.JBUI
import com.risk.analyzer.model.*
import com.risk.analyzer.ui.exporter.ExcelExporter
import com.risk.analyzer.ui.exporter.MarkdownExporter
import java.awt.*
import java.awt.event.ActionEvent
import java.io.File
import java.time.format.DateTimeFormatter
import javax.swing.*
import javax.swing.table.AbstractTableModel
import javax.swing.table.DefaultTableCellRenderer

/**
 * 风险报告面板
 */
class RiskReportPanel(private val project: Project) : JPanel(BorderLayout()) {

    private val summaryPanel = JPanel()
    private val riskTableModel = RiskTableModel()
    private val riskTable = JBTable(riskTableModel)
    private val suggestionPanel = SuggestionPanel()

    private var currentReport: AnalysisReport? = null

    init {
        setupUI()
    }

    private fun setupUI() {
        // 顶部工具栏
        val toolbar = createToolbar()
        add(toolbar, BorderLayout.NORTH)

        // 中间分割面板
        val splitPane = JSplitPane(JSplitPane.VERTICAL_SPLIT).apply {
            topComponent = createRiskTablePanel()
            bottomComponent = suggestionPanel
            dividerLocation = 300
            resizeWeight = 0.6
        }
        add(splitPane, BorderLayout.CENTER)
    }

    private fun createToolbar(): JPanel {
        return JPanel(FlowLayout(FlowLayout.LEFT)).apply {
            border = JBUI.Borders.empty(5)

            add(JBLabel("分析报告").apply {
                font = font.deriveFont(Font.BOLD, 14f)
            })

            add(Box.createHorizontalStrut(20))

            add(JButton("导出 Markdown").apply {
                addActionListener { exportMarkdown() }
            })

            add(JButton("导出 Excel").apply {
                addActionListener { exportExcel() }
            })

            add(Box.createHorizontalStrut(20))

            add(JButton("刷新").apply {
                addActionListener { refresh() }
            })
        }
    }

    private fun createRiskTablePanel(): JPanel {
        // 摘要面板
        summaryPanel.layout = FlowLayout(FlowLayout.LEFT)
        summaryPanel.border = JBUI.Borders.empty(5, 5, 10, 5)
        updateSummaryPanel(null)

        // 设置表格
        riskTable.apply {
            setRowHeight(25)
            autoResizeMode = JTable.AUTO_RESIZE_ALL_COLUMNS
            columnModel.getColumn(0).preferredWidth = 100  // ID
            columnModel.getColumn(1).preferredWidth = 150  // 规则名称
            columnModel.getColumn(2).preferredWidth = 80   // 严重程度
            columnModel.getColumn(3).preferredWidth = 300  // 描述
            columnModel.getColumn(4).preferredWidth = 200  // 位置

            // 设置严重程度列的颜色渲染
            columnModel.getColumn(2).cellRenderer = SeverityRenderer()
        }

        return JPanel(BorderLayout()).apply {
            add(summaryPanel, BorderLayout.NORTH)
            add(JBScrollPane(riskTable), BorderLayout.CENTER)
        }
    }

    private fun updateSummaryPanel(report: AnalysisReport?) {
        summaryPanel.removeAll()

        if (report == null) {
            summaryPanel.add(JBLabel("暂无分析报告，请执行分析操作"))
            return
        }

        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

        summaryPanel.add(JBLabel("生成时间: ${report.generatedAt.format(formatter)}").apply {
            foreground = JBColor.GRAY
        })
        summaryPanel.add(Box.createHorizontalStrut(20))
        summaryPanel.add(JBLabel("变更文件: ${report.summary.totalFilesChanged}"))
        summaryPanel.add(Box.createHorizontalStrut(10))
        summaryPanel.add(JBLabel("总风险: ${report.summary.totalRisks}").apply {
            if (report.summary.totalRisks > 0) {
                foreground = JBColor.RED
                font = font.deriveFont(Font.BOLD)
            }
        })

        // 严重程度统计
        if (report.summary.criticalCount > 0) {
            summaryPanel.add(Box.createHorizontalStrut(10))
            summaryPanel.add(createSeverityLabel("严重", report.summary.criticalCount, JBColor.RED))
        }
        if (report.summary.highCount > 0) {
            summaryPanel.add(Box.createHorizontalStrut(10))
            summaryPanel.add(createSeverityLabel("高", report.summary.highCount, JBColor.ORANGE))
        }
        if (report.summary.mediumCount > 0) {
            summaryPanel.add(Box.createHorizontalStrut(10))
            summaryPanel.add(createSeverityLabel("中", report.summary.mediumCount, JBColor.YELLOW.darker()))
        }
        if (report.summary.lowCount > 0) {
            summaryPanel.add(Box.createHorizontalStrut(10))
            summaryPanel.add(createSeverityLabel("低", report.summary.lowCount, JBColor.GRAY))
        }
    }

    private fun createSeverityLabel(text: String, count: Int, color: Color): JBLabel {
        return JBLabel("$text: $count").apply {
            foreground = color
        }
    }

    /**
     * 更新报告数据
     */
    fun updateReport(report: AnalysisReport) {
        currentReport = report
        updateSummaryPanel(report)
        riskTableModel.updateData(report.riskItems)
        suggestionPanel.updateSuggestions(report.checkSuggestions)
    }

    private fun exportMarkdown() {
        val report = currentReport ?: run {
            JOptionPane.showMessageDialog(this, "暂无报告数据", "提示", JOptionPane.WARNING_MESSAGE)
            return
        }

        val fileChooser = JFileChooser().apply {
            selectedFile = File("risk-report-${report.id}.md")
        }

        if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                val exporter = MarkdownExporter()
                exporter.export(report, fileChooser.selectedFile)
                JOptionPane.showMessageDialog(this, "导出成功: ${fileChooser.selectedFile.absolutePath}", "成功", JOptionPane.INFORMATION_MESSAGE)
            } catch (e: Exception) {
                JOptionPane.showMessageDialog(this, "导出失败: ${e.message}", "错误", JOptionPane.ERROR_MESSAGE)
            }
        }
    }

    private fun exportExcel() {
        val report = currentReport ?: run {
            JOptionPane.showMessageDialog(this, "暂无报告数据", "提示", JOptionPane.WARNING_MESSAGE)
            return
        }

        val fileChooser = JFileChooser().apply {
            selectedFile = File("risk-report-${report.id}.xlsx")
        }

        if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                val exporter = ExcelExporter()
                exporter.export(report, fileChooser.selectedFile)
                JOptionPane.showMessageDialog(this, "导出成功: ${fileChooser.selectedFile.absolutePath}", "成功", JOptionPane.INFORMATION_MESSAGE)
            } catch (e: Exception) {
                JOptionPane.showMessageDialog(this, "导出失败: ${e.message}", "错误", JOptionPane.ERROR_MESSAGE)
            }
        }
    }

    private fun refresh() {
        // TODO: 重新执行分析
    }

    /**
     * 风险表格模型
     */
    private class RiskTableModel : AbstractTableModel() {
        private val columnNames = arrayOf("ID", "规则名称", "严重程度", "描述", "位置")
        private var data: List<RiskItem> = emptyList()

        fun updateData(risks: List<RiskItem>) {
            data = risks
            fireTableDataChanged()
        }

        override fun getRowCount(): Int = data.size
        override fun getColumnCount(): Int = columnNames.size
        override fun getColumnName(column: Int): String = columnNames[column]

        override fun getValueAt(rowIndex: Int, columnIndex: Int): Any {
            val risk = data[rowIndex]
            return when (columnIndex) {
                0 -> risk.ruleId
                1 -> risk.name
                2 -> risk.severity.name
                3 -> risk.description
                4 -> buildLocation(risk)
                else -> ""
            }
        }

        private fun buildLocation(risk: RiskItem): String {
            val sb = StringBuilder(risk.filePath.substringAfterLast("/"))
            risk.methodName?.let { sb.append("#$it") }
            risk.lineNumber?.let { sb.append(":$it") }
            return sb.toString()
        }
    }

    /**
     * 严重程度渲染器
     */
    private class SeverityRenderer : DefaultTableCellRenderer() {
        override fun getTableCellRendererComponent(
            table: JTable?,
            value: Any?,
            isSelected: Boolean,
            hasFocus: Boolean,
            row: Int,
            column: Int
        ): Component {
            val component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column)

            val severity = value as? String ?: ""
            foreground = when (severity) {
                "CRITICAL" -> JBColor.RED
                "HIGH" -> JBColor.ORANGE
                "MEDIUM" -> JBColor.YELLOW.darker()
                "LOW" -> JBColor.GRAY
                else -> JBColor.BLACK
            }

            if (severity in listOf("CRITICAL", "HIGH")) {
                font = font.deriveFont(Font.BOLD)
            }

            return component
        }
    }
}
