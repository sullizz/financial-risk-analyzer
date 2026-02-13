package com.risk.analyzer.config

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.util.xmlb.XmlSerializerUtil
import org.jetbrains.annotations.NotNull
import org.jetbrains.annotations.Nullable

/**
 * 金融风险分析器配置状态
 */
@State(
    name = "com.risk.analyzer.config.FinancialRiskSettings",
    storages = [Storage("FinancialRiskAnalyzer.xml")]
)
class FinancialRiskSettings : PersistentStateComponent<FinancialRiskSettings> {

    // LLM 配置
    var llmEnabled: Boolean = false
    var llmProvider: String = "openai"  // openai, deepseek, glm
    var llmApiKey: String = ""
    var llmApiEndpoint: String = "https://api.openai.com/v1"
    var llmModel: String = "gpt-4"

    // 分析配置
    var baseBranch: String = "main"
    var autoDetectBaseBranch: Boolean = true
    var analyzeUncommitted: Boolean = true
    var maxFileSize: Int = 100000  // 最大分析文件大小（字节）

    // 规则配置
    var rulesEnabled: Boolean = true
    var customRulesPath: String = ""

    // 报告配置
    var defaultExportFormat: String = "markdown"  // markdown, excel
    var outputDirectory: String = ""

    // 通知配置
    var showNotifications: Boolean = true
    var notificationLevel: String = "HIGH"  // ALL, HIGH, CRITICAL, NONE

    @Nullable
    override fun getState(): FinancialRiskSettings {
        return this
    }

    override fun loadState(@NotNull state: FinancialRiskSettings) {
        XmlSerializerUtil.copyBean(state, this)
    }

    companion object {
        fun getInstance(): FinancialRiskSettings {
            return ApplicationManager.getApplication().getService(FinancialRiskSettings::class.java)
        }
    }
}
