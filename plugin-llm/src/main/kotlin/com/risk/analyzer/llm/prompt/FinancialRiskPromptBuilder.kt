package com.risk.analyzer.llm.prompt

import com.risk.analyzer.model.FileChange
import com.risk.analyzer.model.FinancialOperation

/**
 * 金融风险分析 Prompt 构建器
 */
class FinancialRiskPromptBuilder {

    /**
     * 构建系统 Prompt
     */
    fun buildSystemPrompt(): String {
        return """
            你是资深金融系统架构师，专注于资金安全和风险控制。

            任务：分析代码变更中潜在的资损风险。

            分析维度：
            1. 金额计算风险（BigDecimal 精度、溢出、舍入）
            2. 数据一致性风险（事务边界、分布式事务、并发控制）
            3. 并发控制风险（竞态条件、锁机制、超卖超买）
            4. 上游数据验证（空值、格式、范围、业务规则）
            5. 内部业务逻辑（边界条件、异常处理、补偿机制）
            6. 核对机制（旁路对账、一致性检查、幂等性）

            请严格按照以下 JSON 格式返回结果：
            ```json
            {
                "riskLevel": "HIGH|MEDIUM|LOW",
                "risks": [
                    {
                        "type": "AMOUNT|ACCOUNT|INVENTORY|RESOURCE",
                        "description": "具体风险描述",
                        "lineNumber": 123,
                        "severity": "CRITICAL|HIGH|MEDIUM|LOW"
                    }
                ],
                "suggestions": [
                    {
                        "category": "UPSTREAM|INTERNAL|UPSTREAM_DOWNSTREAM|BYPASS|CONSISTENCY|CORRECTNESS",
                        "description": "核对建议",
                        "implementation": "实现方式",
                        "codeExample": "代码示例"
                    }
                ]
            }
            ```

            注意：
            - 只返回 JSON，不要包含其他说明文字
            - 风险描述要具体、可操作
            - 建议要实用、可落地
        """.trimIndent()
    }

    /**
     * 构建用户 Prompt
     */
    fun buildUserPrompt(
        fileChanges: List<FileChange>,
        financialOperations: List<FinancialOperation>
    ): String {
        val builder = StringBuilder()

        builder.appendLine("# 代码变更分析请求")
        builder.appendLine()

        // 添加文件变更摘要
        builder.appendLine("## 变更文件列表")
        builder.appendLine()
        fileChanges.forEach { change ->
            builder.appendLine("- **${change.filePath}** (${change.changeType})")
        }
        builder.appendLine()

        // 添加金融操作摘要
        if (financialOperations.isNotEmpty()) {
            builder.appendLine("## 已识别的金融操作")
            builder.appendLine()
            financialOperations.groupBy { it.type }.forEach { (type, ops) ->
                builder.appendLine("### ${type.name} 操作 (${ops.size} 个)")
                ops.take(5).forEach { op ->
                    builder.appendLine("- ${op.name} (${op.description})")
                    builder.appendLine("  - 位置: ${op.filePath}:${op.lineNumber}")
                    if (op.databaseOperation != null) {
                        builder.appendLine("  - 数据库操作: ${op.databaseOperation}")
                    }
                }
                if (ops.size > 5) {
                    builder.appendLine("- ... 还有 ${ops.size - 5} 个操作")
                }
            }
            builder.appendLine()
        }

        // 添加详细的代码变更内容
        builder.appendLine("## 详细代码变更")
        builder.appendLine()

        fileChanges.take(3).forEach { change ->
            builder.appendLine("### 文件: ${change.filePath}")
            builder.appendLine()

            if (change.methodChanges.isNotEmpty()) {
                builder.appendLine("**方法变更:**")
                change.methodChanges.forEach { method ->
                    builder.appendLine("- ${method.methodName} (${method.changeType})")
                    builder.appendLine("  - 签名: ${method.signature}")
                    builder.appendLine("  - 位置: 行 ${method.startLine}-${method.endLine}")
                }
                builder.appendLine()
            }

            // 添加代码片段（限制大小）
            val newContent = change.newContent
            if (!newContent.isNullOrBlank()) {
                builder.appendLine("**变更后代码片段:**")
                builder.appendLine("```java")
                val lines = newContent.lines()
                if (lines.size > 100) {
                    builder.appendLine(lines.take(100).joinToString("\n"))
                    builder.appendLine("// ... 省略 ${lines.size - 100} 行")
                } else {
                    builder.appendLine(newContent)
                }
                builder.appendLine("```")
                builder.appendLine()
            }
        }

        // 添加分析要求
        builder.appendLine("## 分析要求")
        builder.appendLine()
        builder.appendLine("请分析以上代码变更，重点关注：")
        builder.appendLine("1. 是否存在金额计算或存储的风险")
        builder.appendLine("2. 事务处理是否完善")
        builder.appendLine("3. 并发控制是否充分")
        builder.appendLine("4. 上游数据是否有足够的验证")
        builder.appendLine("5. 异常处理是否完善")
        builder.appendLine("6. 需要添加哪些核对机制")

        return builder.toString()
    }

    /**
     * 构建单文件分析 Prompt
     */
    fun buildSingleFilePrompt(
        filePath: String,
        content: String,
        financialOperations: List<FinancialOperation>
    ): String {
        val builder = StringBuilder()

        builder.appendLine("# 单文件分析请求")
        builder.appendLine()
        builder.appendLine("**文件路径:** $filePath")
        builder.appendLine()

        if (financialOperations.isNotEmpty()) {
            builder.appendLine("**已识别的金融操作:**")
            financialOperations.forEach { op ->
                builder.appendLine("- ${op.type}: ${op.name} (行 ${op.lineNumber})")
            }
            builder.appendLine()
        }

        builder.appendLine("**代码内容:**")
        builder.appendLine("```java")
        val lines = content.lines()
        if (lines.size > 200) {
            builder.appendLine(lines.take(200).joinToString("\n"))
            builder.appendLine("// ... 省略 ${lines.size - 200} 行")
        } else {
            builder.appendLine(content)
        }
        builder.appendLine("```")

        return builder.toString()
    }

    /**
     * 构建 SQL 风险分析 Prompt
     */
    fun buildSqlAnalysisPrompt(
        sqlStatements: List<String>,
        mapperInfo: String
    ): String {
        val builder = StringBuilder()

        builder.appendLine("# SQL 风险分析请求")
        builder.appendLine()
        builder.appendLine("**Mapper 信息:** $mapperInfo")
        builder.appendLine()

        builder.appendLine("**SQL 语句:**")
        sqlStatements.forEachIndexed { index, sql ->
            builder.appendLine("### SQL ${index + 1}")
            builder.appendLine("```sql")
            builder.appendLine(sql)
            builder.appendLine("```")
            builder.appendLine()
        }

        builder.appendLine("请分析以上 SQL 语句，重点关注：")
        builder.appendLine("1. 是否存在全表更新/删除风险")
        builder.appendLine("2. WHERE 条件是否完整")
        builder.appendLine("3. 是否有 SQL 注入风险")
        builder.appendLine("4. 金额相关操作是否安全")
        builder.appendLine("5. 库存操作是否有并发控制")

        return builder.toString()
    }
}
