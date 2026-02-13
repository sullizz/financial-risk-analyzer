package com.risk.analyzer.model

/**
 * 风险等级
 */
enum class RiskLevel {
    CRITICAL,   // 严重
    HIGH,       // 高
    MEDIUM,     // 中
    LOW         // 低
}

/**
 * 严重程度（与 RiskLevel 对应）
 */
enum class Severity {
    CRITICAL,
    HIGH,
    MEDIUM,
    LOW
}

/**
 * 金融操作类型
 */
enum class FinancialType {
    AMOUNT,     // 金额类操作
    ACCOUNT,    // 账户类操作
    INVENTORY,  // 库存类操作
    RESOURCE    // 资源类操作
}

/**
 * 核对建议类别
 */
enum class CheckCategory {
    UPSTREAM,               // 上游核对
    INTERNAL,               // 内部核对
    UPSTREAM_DOWNSTREAM,    // 上下游核对
    BYPASS,                 // 旁路核对
    CONSISTENCY,            // 一致性核对
    CORRECTNESS             // 正确性核对
}
