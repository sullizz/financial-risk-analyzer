package com.risk.analyzer.model

/**
 * 数据库操作类型
 */
enum class DatabaseOperationType {
    SELECT,
    INSERT,
    UPDATE,
    DELETE,
    BATCH
}

/**
 * 金融操作信息
 */
data class FinancialOperation(
    val type: FinancialType,                    // 操作类型
    val name: String,                           // 操作名称（字段名/方法名）
    val className: String,                      // 所在类名
    val filePath: String,                       // 文件路径
    val lineNumber: Int,                        // 行号
    val description: String,                    // 描述
    val codeSnippet: String,                    // 代码片段
    val databaseOperation: DatabaseOperationType? = null, // 关联的数据库操作
    val isAmountField: Boolean = false,         // 是否是金额字段
    val precision: Int? = null,                 // BigDecimal 精度
    val scale: Int? = null                      // BigDecimal 小数位
)

/**
 * 事务信息
 */
data class TransactionInfo(
    val isTransactional: Boolean,               // 是否在事务中
    val transactionAnnotation: String? = null,  // 事务注解
    val propagation: String? = null,            // 传播行为
    val isolation: String? = null,              // 隔离级别
    val readOnly: Boolean = false,              // 是否只读
    val timeout: Int? = null,                   // 超时时间
    val rollbackFor: List<String> = emptyList(), // 回滚异常
    val methodNames: List<String> = emptyList() // 涉及的方法
)
