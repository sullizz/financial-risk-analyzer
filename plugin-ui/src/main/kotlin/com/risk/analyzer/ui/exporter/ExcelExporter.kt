package com.risk.analyzer.ui.exporter

import com.risk.analyzer.model.*
import org.apache.poi.ss.usermodel.*
import org.apache.poi.ss.util.CellRangeAddress
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.FileOutputStream

/**
 * Excel 导出器
 */
class ExcelExporter {

    fun export(report: AnalysisReport, file: File) {
        XSSFWorkbook().use { workbook ->
            // 创建摘要表
            createSummarySheet(workbook, report)

            // 创建风险列表表
            createRiskSheet(workbook, report)

            // 创建核对建议表
            createSuggestionSheet(workbook, report)

            // 创建变更文件表
            createFileChangeSheet(workbook, report)

            // 写入文件
            FileOutputStream(file).use { out ->
                workbook.write(out)
            }
        }
    }

    private fun createSummarySheet(workbook: Workbook, report: AnalysisReport) {
        val sheet = workbook.createSheet("分析摘要")

        // 创建样式
        val headerStyle = createHeaderStyle(workbook)
        val titleStyle = createTitleStyle(workbook)

        // 标题
        val titleRow = sheet.createRow(0)
        titleRow.createCell(0).setCellValue("资损风险分析报告")
        titleRow.getCell(0).cellStyle = titleStyle
        sheet.addMergedRegion(CellRangeAddress(0, 0, 0, 3))

        // 基本信息
        var rowNum = 2
        createRow(sheet, rowNum++, "生成时间", report.generatedAt.toString(), headerStyle)
        createRow(sheet, rowNum++, "项目名称", report.projectName, headerStyle)
        createRow(sheet, rowNum++, "基准分支", report.baseBranch, headerStyle)
        createRow(sheet, rowNum++, "目标分支", report.targetBranch, headerStyle)

        // 统计信息
        rowNum++
        createRow(sheet, rowNum++, "统计项", "数量", headerStyle)
        createRow(sheet, rowNum++, "变更文件", report.summary.totalFilesChanged.toString())
        createRow(sheet, rowNum++, "变更方法", report.summary.totalMethodsChanged.toString())
        createRow(sheet, rowNum++, "总风险数", report.summary.totalRisks.toString())
        createRow(sheet, rowNum++, "金融操作", report.summary.financialOperationCount.toString())
        createRow(sheet, rowNum++, "数据库操作", report.summary.databaseOperationCount.toString())

        // 风险分布
        rowNum++
        createRow(sheet, rowNum++, "风险分布", "数量", headerStyle)
        createRow(sheet, rowNum++, "严重 (CRITICAL)", report.summary.criticalCount.toString())
        createRow(sheet, rowNum++, "高 (HIGH)", report.summary.highCount.toString())
        createRow(sheet, rowNum++, "中 (MEDIUM)", report.summary.mediumCount.toString())
        createRow(sheet, rowNum++, "低 (LOW)", report.summary.lowCount.toString())

        // 调整列宽
        sheet.setColumnWidth(0, 20 * 256)
        sheet.setColumnWidth(1, 30 * 256)
    }

    private fun createRiskSheet(workbook: Workbook, report: AnalysisReport) {
        val sheet = workbook.createSheet("风险列表")

        val headerStyle = createHeaderStyle(workbook)
        val criticalStyle = createSeverityStyle(workbook, IndexedColors.RED)
        val highStyle = createSeverityStyle(workbook, IndexedColors.ORANGE)
        val mediumStyle = createSeverityStyle(workbook, IndexedColors.YELLOW)
        val lowStyle = createSeverityStyle(workbook, IndexedColors.GREY_50_PERCENT)

        // 表头
        val headerRow = sheet.createRow(0)
        val headers = listOf("规则ID", "规则名称", "严重程度", "描述", "文件路径", "类名", "方法名", "行号", "建议")
        headers.forEachIndexed { index, header ->
            headerRow.createCell(index).setCellValue(header)
            headerRow.getCell(index).cellStyle = headerStyle
        }

        // 数据行
        report.riskItems.forEachIndexed { index, risk ->
            val row = sheet.createRow(index + 1)
            row.createCell(0).setCellValue(risk.ruleId)
            row.createCell(1).setCellValue(risk.name)
            row.createCell(2).setCellValue(risk.severity.name)
            row.createCell(3).setCellValue(risk.description)
            row.createCell(4).setCellValue(risk.filePath)
            row.createCell(5).setCellValue(risk.className ?: "")
            row.createCell(6).setCellValue(risk.methodName ?: "")
            row.createCell(7).setCellValue(risk.lineNumber?.toString() ?: "")
            row.createCell(8).setCellValue(risk.suggestion ?: "")

            // 根据严重程度设置行颜色
            val style = when (risk.severity) {
                Severity.CRITICAL -> criticalStyle
                Severity.HIGH -> highStyle
                Severity.MEDIUM -> mediumStyle
                Severity.LOW -> lowStyle
            }
            for (i in 0..8) {
                row.getCell(i).cellStyle = style
            }
        }

        // 调整列宽
        sheet.setColumnWidth(0, 15 * 256)
        sheet.setColumnWidth(1, 20 * 256)
        sheet.setColumnWidth(2, 12 * 256)
        sheet.setColumnWidth(3, 50 * 256)
        sheet.setColumnWidth(4, 40 * 256)
        sheet.setColumnWidth(5, 20 * 256)
        sheet.setColumnWidth(6, 20 * 256)
        sheet.setColumnWidth(7, 8 * 256)
        sheet.setColumnWidth(8, 50 * 256)
    }

    private fun createSuggestionSheet(workbook: Workbook, report: AnalysisReport) {
        val sheet = workbook.createSheet("核对建议")

        val headerStyle = createHeaderStyle(workbook)

        // 表头
        val headerRow = sheet.createRow(0)
        val headers = listOf("类别", "标题", "描述", "实现方式", "检查点")
        headers.forEachIndexed { index, header ->
            headerRow.createCell(index).setCellValue(header)
            headerRow.getCell(index).cellStyle = headerStyle
        }

        // 数据行
        report.checkSuggestions.forEachIndexed { index, suggestion ->
            val row = sheet.createRow(index + 1)
            row.createCell(0).setCellValue(suggestion.category.name)
            row.createCell(1).setCellValue(suggestion.title)
            row.createCell(2).setCellValue(suggestion.description)
            row.createCell(3).setCellValue(suggestion.implementation)
            row.createCell(4).setCellValue(suggestion.checkpoints.joinToString("\n"))
        }

        // 调整列宽
        sheet.setColumnWidth(0, 20 * 256)
        sheet.setColumnWidth(1, 30 * 256)
        sheet.setColumnWidth(2, 50 * 256)
        sheet.setColumnWidth(3, 50 * 256)
        sheet.setColumnWidth(4, 40 * 256)
    }

    private fun createFileChangeSheet(workbook: Workbook, report: AnalysisReport) {
        val sheet = workbook.createSheet("变更文件")

        val headerStyle = createHeaderStyle(workbook)

        // 表头
        val headerRow = sheet.createRow(0)
        val headers = listOf("文件路径", "变更类型", "方法变更数")
        headers.forEachIndexed { index, header ->
            headerRow.createCell(index).setCellValue(header)
            headerRow.getCell(index).cellStyle = headerStyle
        }

        // 数据行
        report.fileChanges.forEachIndexed { index, change ->
            val row = sheet.createRow(index + 1)
            row.createCell(0).setCellValue(change.filePath)
            row.createCell(1).setCellValue(change.changeType.name)
            row.createCell(2).setCellValue(change.methodChanges.size.toString())
        }

        // 调整列宽
        sheet.setColumnWidth(0, 60 * 256)
        sheet.setColumnWidth(1, 12 * 256)
        sheet.setColumnWidth(2, 12 * 256)
    }

    private fun createRow(sheet: Sheet, rowNum: Int, label: String, value: String, headerStyle: CellStyle? = null) {
        val row = sheet.createRow(rowNum)
        row.createCell(0).setCellValue(label)
        row.createCell(1).setCellValue(value)
        if (headerStyle != null) {
            row.getCell(0).cellStyle = headerStyle
        }
    }

    private fun createHeaderStyle(workbook: Workbook): CellStyle {
        val style = workbook.createCellStyle()
        style.fillForegroundColor = IndexedColors.GREY_25_PERCENT.index
        style.fillPattern = FillPatternType.SOLID_FOREGROUND
        style.alignment = HorizontalAlignment.CENTER
        val font = workbook.createFont()
        font.bold = true
        style.setFont(font)
        return style
    }

    private fun createTitleStyle(workbook: Workbook): CellStyle {
        val style = workbook.createCellStyle()
        style.alignment = HorizontalAlignment.CENTER
        val font = workbook.createFont()
        font.bold = true
        font.fontHeightInPoints = 16
        style.setFont(font)
        return style
    }

    private fun createSeverityStyle(workbook: Workbook, color: IndexedColors): CellStyle {
        val style = workbook.createCellStyle()
        style.fillForegroundColor = color.index
        style.fillPattern = FillPatternType.SOLID_FOREGROUND
        return style
    }
}
