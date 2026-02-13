package com.risk.analyzer.model

/**
 * 变更类型
 */
enum class ChangeType {
    ADDED,      // 新增
    MODIFIED,   // 修改
    DELETED,    // 删除
    RENAMED     // 重命名
}

/**
 * 文件变更信息
 */
data class FileChange(
    val filePath: String,           // 文件路径
    val changeType: ChangeType,     // 变更类型
    val oldContent: String? = null, // 变更前内容
    val newContent: String? = null, // 变更后内容
    val diffContent: String? = null,// Diff 内容
    val methodChanges: List<MethodChange> = emptyList() // 方法级变更
)

/**
 * 方法变更信息
 */
data class MethodChange(
    val methodName: String,         // 方法名
    val className: String,          // 类名
    val signature: String,          // 方法签名
    val startLine: Int,             // 起始行号
    val endLine: Int,               // 结束行号
    val changeType: ChangeType,     // 变更类型
    val oldContent: String? = null, // 变更前内容
    val newContent: String? = null, // 变更后内容
    val diffContent: String? = null // Diff 内容
)
