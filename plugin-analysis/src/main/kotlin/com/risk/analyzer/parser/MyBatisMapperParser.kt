package com.risk.analyzer.parser

import com.intellij.openapi.project.Project
import com.intellij.psi.xml.XmlFile
import com.intellij.psi.xml.XmlTag
import com.risk.analyzer.model.DatabaseOperationType
import com.risk.analyzer.model.FinancialOperation
import com.risk.analyzer.model.FinancialType

/**
 * MyBatis Mapper XML 解析器
 * 解析 MyBatis XML 文件，提取 SQL 语句
 */
class MyBatisMapperParser(private val project: Project) {

    companion object {
        private val AMOUNT_SQL_KEYWORDS = listOf(
            "amount", "money", "price", "fee", "cost", "balance",
            "total", "sum", "payment", "refund", "transfer"
        )

        private val ACCOUNT_SQL_KEYWORDS = listOf(
            "account", "account_id", "account_no", "account_number"
        )

        private val INVENTORY_SQL_KEYWORDS = listOf(
            "stock", "inventory", "quantity", "qty", "count", "num"
        )

        private val SQL_OPERATION_TAGS = listOf("select", "insert", "update", "delete")
    }

    /**
     * 解析 MyBatis XML 文件
     */
    fun parseFile(xmlFile: XmlFile): ParsedMyBatisFile {
        val sqlStatements = mutableListOf<SqlStatement>()
        val financialOperations = mutableListOf<FinancialOperation>()

        val rootTag = xmlFile.rootTag ?: return ParsedMyBatisFile(
            filePath = xmlFile.virtualFile?.path ?: "",
            namespace = "",
            sqlStatements = emptyList(),
            financialOperations = emptyList()
        )

        // 获取 namespace
        val namespace = rootTag.getAttributeValue("namespace") ?: ""

        // 解析所有 SQL 语句标签
        rootTag.subTags.forEach { tag ->
            if (tag.name.lowercase() in SQL_OPERATION_TAGS) {
                val statement = parseSqlTag(tag, namespace)
                sqlStatements.add(statement)

                // 检测金融操作
                val operations = detectFinancialOperations(statement, xmlFile.virtualFile?.path ?: "")
                financialOperations.addAll(operations)
            }
        }

        return ParsedMyBatisFile(
            filePath = xmlFile.virtualFile?.path ?: "",
            namespace = namespace,
            sqlStatements = sqlStatements,
            financialOperations = financialOperations
        )
    }

    /**
     * 解析 SQL 标签
     */
    private fun parseSqlTag(tag: XmlTag, namespace: String): SqlStatement {
        val id = tag.getAttributeValue("id") ?: ""
        val operationType = when (tag.name.lowercase()) {
            "select" -> DatabaseOperationType.SELECT
            "insert" -> DatabaseOperationType.INSERT
            "update" -> DatabaseOperationType.UPDATE
            "delete" -> DatabaseOperationType.DELETE
            else -> DatabaseOperationType.SELECT
        }

        val sqlContent = extractSqlContent(tag)
        val parameterType = tag.getAttributeValue("parameterType")
        val resultType = tag.getAttributeValue("resultType")
        val resultMap = tag.getAttributeValue("resultMap")

        return SqlStatement(
            id = id,
            namespace = namespace,
            operationType = operationType,
            sqlContent = sqlContent,
            parameterType = parameterType,
            resultType = resultType,
            resultMap = resultMap,
            lineNumber = getLineNumber(tag)
        )
    }

    /**
     * 提取 SQL 内容（处理动态 SQL 标签）
     */
    private fun extractSqlContent(tag: XmlTag): String {
        val builder = StringBuilder()
        tag.value.textElements.forEach { element ->
            builder.append(element.text).append(" ")
        }
        return builder.toString().trim()
    }

    /**
     * 检测金融操作
     */
    private fun detectFinancialOperations(statement: SqlStatement, filePath: String): List<FinancialOperation> {
        val operations = mutableListOf<FinancialOperation>()
        val sqlLower = statement.sqlContent.lowercase()
        val idLower = statement.id.lowercase()

        // 检查 SQL 语句和 ID 是否包含金融关键词
        val hasAmountKeywords = AMOUNT_SQL_KEYWORDS.any { sqlLower.contains(it) || idLower.contains(it) }
        val hasAccountKeywords = ACCOUNT_SQL_KEYWORDS.any { sqlLower.contains(it) || idLower.contains(it) }
        val hasInventoryKeywords = INVENTORY_SQL_KEYWORDS.any { sqlLower.contains(it) || idLower.contains(it) }

        if (hasAmountKeywords) {
            operations.add(FinancialOperation(
                type = FinancialType.AMOUNT,
                name = statement.id,
                className = statement.namespace,
                filePath = filePath,
                lineNumber = statement.lineNumber,
                description = "SQL 金额操作: ${statement.id}",
                codeSnippet = statement.sqlContent.take(200),
                databaseOperation = statement.operationType,
                isAmountField = true
            ))
        }

        if (hasAccountKeywords) {
            operations.add(FinancialOperation(
                type = FinancialType.ACCOUNT,
                name = statement.id,
                className = statement.namespace,
                filePath = filePath,
                lineNumber = statement.lineNumber,
                description = "SQL 账户操作: ${statement.id}",
                codeSnippet = statement.sqlContent.take(200),
                databaseOperation = statement.operationType
            ))
        }

        if (hasInventoryKeywords) {
            operations.add(FinancialOperation(
                type = FinancialType.INVENTORY,
                name = statement.id,
                className = statement.namespace,
                filePath = filePath,
                lineNumber = statement.lineNumber,
                description = "SQL 库存操作: ${statement.id}",
                codeSnippet = statement.sqlContent.take(200),
                databaseOperation = statement.operationType
            ))
        }

        return operations
    }

    /**
     * 获取行号
     */
    private fun getLineNumber(tag: XmlTag): Int {
        val file = tag.containingFile
        return file.viewProvider.document?.getLineNumber(tag.textRange.startOffset)?.plus(1) ?: 1
    }

    /**
     * 检测风险 SQL 模式
     */
    fun detectRiskyPatterns(statement: SqlStatement): List<RiskPattern> {
        val patterns = mutableListOf<RiskPattern>()
        val sql = statement.sqlContent.lowercase()

        // 检测全表更新
        if (statement.operationType == DatabaseOperationType.UPDATE) {
            if (!sql.contains("where") && !sql.contains("if") && !sql.contains("<where>")) {
                patterns.add(RiskPattern(
                    type = "FULL_TABLE_UPDATE",
                    description = "全表更新风险：UPDATE 语句缺少 WHERE 条件",
                    severity = "HIGH"
                ))
            }
        }

        // 检测全表删除
        if (statement.operationType == DatabaseOperationType.DELETE) {
            if (!sql.contains("where") && !sql.contains("if") && !sql.contains("<where>")) {
                patterns.add(RiskPattern(
                    type = "FULL_TABLE_DELETE",
                    description = "全表删除风险：DELETE 语句缺少 WHERE 条件",
                    severity = "CRITICAL"
                ))
            }
        }

        // 检测 LIMIT 缺失
        if (statement.operationType == DatabaseOperationType.SELECT) {
            if ((sql.contains("amount") || sql.contains("balance")) && !sql.contains("limit")) {
                patterns.add(RiskPattern(
                    type = "NO_LIMIT_ON_FINANCIAL_QUERY",
                    description = "金融数据查询缺少 LIMIT 限制",
                    severity = "MEDIUM"
                ))
            }
        }

        // 检测库存扣减缺少乐观锁
        if (sql.contains("stock") && sql.contains("-") && !sql.contains("version")) {
            patterns.add(RiskPattern(
                type = "INVENTORY_WITHOUT_OPTIMISTIC_LOCK",
                description = "库存扣减缺少乐观锁保护",
                severity = "HIGH"
            ))
        }

        return patterns
    }

    /**
     * SQL 语句信息
     */
    data class SqlStatement(
        val id: String,
        val namespace: String,
        val operationType: DatabaseOperationType,
        val sqlContent: String,
        val parameterType: String?,
        val resultType: String?,
        val resultMap: String?,
        val lineNumber: Int
    )

    /**
     * 解析后的 MyBatis 文件信息
     */
    data class ParsedMyBatisFile(
        val filePath: String,
        val namespace: String,
        val sqlStatements: List<SqlStatement>,
        val financialOperations: List<FinancialOperation>
    )

    /**
     * 风险模式
     */
    data class RiskPattern(
        val type: String,
        val description: String,
        val severity: String
    )
}
