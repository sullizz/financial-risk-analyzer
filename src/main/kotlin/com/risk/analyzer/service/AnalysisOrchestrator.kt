package com.risk.analyzer.service

import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiJavaFile
import com.intellij.psi.PsiManager
import com.intellij.psi.xml.XmlFile
import com.risk.analyzer.config.FinancialRiskSettings
import com.risk.analyzer.git.GitChangeAnalyzer
import com.risk.analyzer.git.MethodChangeExtractor
import com.risk.analyzer.model.*
import com.risk.analyzer.parser.FinancialOperationDetector
import com.risk.analyzer.parser.JavaCodeParser
import com.risk.analyzer.parser.MyBatisMapperParser
import java.util.*

/**
 * 分析编排服务
 * 协调各模块完成资损风险分析
 */
class AnalysisOrchestrator(private val project: Project) {

    private val gitChangeAnalyzer = GitChangeAnalyzer(project)
    private val methodChangeExtractor = MethodChangeExtractor(project)
    private val javaCodeParser = JavaCodeParser(project)
    private val myBatisParser = MyBatisMapperParser(project)
    private val financialDetector = FinancialOperationDetector(project)
    private val settings = FinancialRiskSettings.getInstance()

    /**
     * 执行完整分析
     */
    fun analyze(baseBranch: String, indicator: ProgressIndicator): AnalysisReport? {
        val riskItems = mutableListOf<RiskItem>()
        val checkSuggestions = mutableListOf<CheckSuggestion>()
        val allFinancialOps = mutableListOf<FinancialOperation>()

        // Step 1: 获取 Git 变更
        indicator.text = "获取 Git 变更..."
        indicator.fraction = 0.1

        val currentBranch = gitChangeAnalyzer.getCurrentBranch() ?: return null
        val fileChanges = gitChangeAnalyzer.getFileChanges(baseBranch, currentBranch).get()
        val analyzableChanges = gitChangeAnalyzer.filterAnalyzableFiles(fileChanges)

        // Step 2: 解析代码
        indicator.text = "解析代码..."
        indicator.fraction = 0.3

        // 使用 ReadAction 包装 PSI 访问
        val parsedResults: List<ParsedResult> = ReadAction.compute<List<ParsedResult>, Exception> {
            val results = mutableListOf<ParsedResult>()
            val psiManager = PsiManager.getInstance(project)
            val localFileSystem = LocalFileSystem.getInstance()

            analyzableChanges.forEach { change ->
                try {
                    val virtualFile = localFileSystem.findFileByPath(change.filePath)
                    if (virtualFile != null) {
                        val psiFile = psiManager.findFile(virtualFile)

                        when (psiFile) {
                            is PsiJavaFile -> {
                                val parsed = javaCodeParser.parseFile(psiFile)
                                results.add(ParsedResult.Java(parsed, change))
                            }
                            is XmlFile -> {
                                if (change.filePath.contains("mapper", ignoreCase = true)) {
                                    val parsed = myBatisParser.parseFile(psiFile)
                                    results.add(ParsedResult.Xml(parsed, change))
                                }
                            }
                            else -> {}
                        }
                    }
                } catch (e: Exception) {
                    // 忽略解析错误
                }
            }
            results
        }

        // 处理解析结果
        parsedResults.forEach { result ->
            when (result) {
                is ParsedResult.Java -> {
                    allFinancialOps.addAll(result.parsed.financialOperations)
                    val risks = detectRisks(result.parsed, result.change)
                    riskItems.addAll(risks)
                }
                is ParsedResult.Xml -> {
                    allFinancialOps.addAll(result.parsed.financialOperations)
                    result.parsed.sqlStatements.forEach { stmt ->
                        val patterns = myBatisParser.detectRiskyPatterns(stmt)
                        patterns.forEach { pattern ->
                            riskItems.add(RiskItem(
                                id = UUID.randomUUID().toString(),
                                ruleId = "SQL-${pattern.type}",
                                name = pattern.type,
                                description = pattern.description,
                                severity = Severity.valueOf(pattern.severity),
                                riskLevel = RiskLevel.valueOf(pattern.severity),
                                filePath = result.change.filePath,
                                lineNumber = stmt.lineNumber,
                                codeSnippet = stmt.sqlContent.take(100)
                            ))
                        }
                    }
                }
            }
        }

        // Step 3: 规则检测
        indicator.text = "规则检测..."
        indicator.fraction = 0.5

        if (settings.rulesEnabled) {
            // TODO: 集成规则引擎
        }

        // Step 4: LLM 分析（可选）
        indicator.text = "LLM 分析..."
        indicator.fraction = 0.7

        if (settings.llmEnabled) {
            // TODO: 调用 LLM 服务进行增强分析
        }

        // Step 5: 生成核对建议
        indicator.text = "生成核对建议..."
        indicator.fraction = 0.9

        checkSuggestions.addAll(generateCheckSuggestions(riskItems, allFinancialOps))

        // Step 6: 生成报告
        indicator.text = "生成报告..."
        indicator.fraction = 1.0

        val summary = AnalysisSummary(
            totalFilesChanged = analyzableChanges.size,
            totalMethodsChanged = analyzableChanges.sumOf { it.methodChanges.size },
            totalRisks = riskItems.size,
            criticalCount = riskItems.count { it.severity == Severity.CRITICAL },
            highCount = riskItems.count { it.severity == Severity.HIGH },
            mediumCount = riskItems.count { it.severity == Severity.MEDIUM },
            lowCount = riskItems.count { it.severity == Severity.LOW },
            financialOperationCount = allFinancialOps.size,
            databaseOperationCount = allFinancialOps.mapNotNull { it.databaseOperation }.size
        )

        return AnalysisReport(
            id = UUID.randomUUID().toString(),
            projectName = project.name,
            baseBranch = baseBranch,
            targetBranch = currentBranch,
            fileChanges = fileChanges,
            riskItems = riskItems,
            checkSuggestions = checkSuggestions,
            summary = summary
        )
    }

    /**
     * 分析单个文件
     */
    fun analyzeFile(psiFile: PsiFile, indicator: ProgressIndicator): JavaCodeParser.ParsedJavaFile? {
        if (psiFile is PsiJavaFile) {
            return javaCodeParser.parseFile(psiFile)
        }
        return null
    }

    /**
     * 检测风险
     */
    private fun detectRisks(parsed: JavaCodeParser.ParsedJavaFile, change: FileChange): List<RiskItem> {
        val risks = mutableListOf<RiskItem>()

        // 检测金额更新无事务保护
        val txInfo = parsed.transactionInfo
        if (parsed.financialOperations.any { it.type == FinancialType.AMOUNT && it.databaseOperation == DatabaseOperationType.UPDATE }) {
            if (txInfo == null || !txInfo.isTransactional) {
                risks.add(RiskItem(
                    id = UUID.randomUUID().toString(),
                    ruleId = "FINANCIAL-001",
                    name = "金额更新无事务保护",
                    description = "文件 ${parsed.filePath} 包含金额更新操作但未配置事务",
                    severity = Severity.CRITICAL,
                    riskLevel = RiskLevel.CRITICAL,
                    filePath = parsed.filePath,
                    className = parsed.className,
                    suggestion = "建议在相关方法上添加 @Transactional 注解"
                ))
            }
        }

        return risks
    }

    /**
     * 生成核对建议
     */
    private fun generateCheckSuggestions(risks: List<RiskItem>, operations: List<FinancialOperation>): List<CheckSuggestion> {
        val suggestions = mutableListOf<CheckSuggestion>()

        // 根据风险类型生成建议
        risks.forEach { risk ->
            when (risk.ruleId) {
                "FINANCIAL-001" -> {
                    suggestions.add(CheckSuggestion(
                        category = CheckCategory.INTERNAL,
                        title = "事务一致性核对",
                        description = "验证金额更新操作的原子性",
                        implementation = "添加数据库事务并验证回滚机制",
                        checkpoints = listOf(
                            "验证事务是否正确配置",
                            "测试异常情况下的回滚",
                            "检查并发场景下的事务隔离"
                        ),
                        relatedRiskIds = listOf(risk.id)
                    ))
                }
            }
        }

        // 根据操作类型生成通用建议
        val hasAmountOps = operations.any { it.type == FinancialType.AMOUNT }
        val hasAccountOps = operations.any { it.type == FinancialType.ACCOUNT }
        val hasInventoryOps = operations.any { it.type == FinancialType.INVENTORY }

        if (hasAmountOps) {
            suggestions.add(CheckSuggestion(
                category = CheckCategory.UPSTREAM,
                title = "上游金额数据验证",
                description = "验证上游系统传递的金额数据",
                implementation = "对输入金额进行格式、范围、符号验证",
                checkpoints = listOf(
                    "验证金额非负",
                    "验证金额精度",
                    "验证金额范围"
                )
            ))
        }

        if (hasAccountOps) {
            suggestions.add(CheckSuggestion(
                category = CheckCategory.UPSTREAM_DOWNSTREAM,
                title = "账户数据传递核对",
                description = "验证账户数据在系统间传递的完整性",
                implementation = "添加账户数据签名和校验机制",
                checkpoints = listOf(
                    "验证账户 ID 格式",
                    "检查账户状态",
                    "核对账户余额"
                )
            ))
        }

        if (hasInventoryOps) {
            suggestions.add(CheckSuggestion(
                category = CheckCategory.BYPASS,
                title = "库存旁路核对",
                description = "建立独立的库存核对通道",
                implementation = "定期与库存中心对账",
                checkpoints = listOf(
                    "验证库存扣减准确性",
                    "检查超卖风险",
                    "核对库存快照"
                )
            ))
        }

        return suggestions
    }

    /**
     * 解析结果封装
     */
    private sealed class ParsedResult {
        data class Java(val parsed: JavaCodeParser.ParsedJavaFile, val change: FileChange) : ParsedResult()
        data class Xml(val parsed: MyBatisMapperParser.ParsedMyBatisFile, val change: FileChange) : ParsedResult()
    }
}
