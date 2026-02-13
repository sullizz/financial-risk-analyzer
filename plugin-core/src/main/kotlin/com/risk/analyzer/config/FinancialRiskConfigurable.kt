package com.risk.analyzer.config

import com.intellij.openapi.options.Configurable
import com.intellij.openapi.ui.ComboBox
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import com.intellij.util.ui.JBUI
import javax.swing.*

/**
 * 金融风险分析器配置面板
 */
class FinancialRiskConfigurable : Configurable {

    private val settings = FinancialRiskSettings.getInstance()

    // LLM 配置组件
    private val llmEnabledCheckBox = JBCheckBox("启用 LLM 辅助分析")
    private val llmProviderComboBox = ComboBox(arrayOf("openai", "deepseek", "glm"))
    private val llmApiKeyField = JBTextField(40)
    private val llmApiEndpointField = JBTextField(40)
    private val llmModelField = JBTextField(20)

    // 分析配置组件
    private val baseBranchField = JBTextField(20)
    private val autoDetectBaseBranchCheckBox = JBCheckBox("自动检测基准分支")
    private val analyzeUncommittedCheckBox = JBCheckBox("分析未提交的变更")

    // 规则配置组件
    private val rulesEnabledCheckBox = JBCheckBox("启用规则引擎")
    private val customRulesPathField = JBTextField(40)

    // 报告配置组件
    private val defaultExportFormatComboBox = ComboBox(arrayOf("markdown", "excel"))
    private val outputDirectoryField = JBTextField(40)

    // 通知配置组件
    private val showNotificationsCheckBox = JBCheckBox("显示通知")
    private val notificationLevelComboBox = ComboBox(arrayOf("ALL", "HIGH", "CRITICAL", "NONE"))

    private var panel: JPanel? = null

    override fun getDisplayName(): String {
        return "Financial Risk Analyzer"
    }

    override fun createComponent(): JComponent {
        // LLM 配置面板
        val llmPanel = FormBuilder.createFormBuilder()
            .addComponent(llmEnabledCheckBox)
            .addLabeledComponent("LLM 提供商:", llmProviderComboBox)
            .addLabeledComponent("API Key:", llmApiKeyField)
            .addLabeledComponent("API Endpoint:", llmApiEndpointField)
            .addLabeledComponent("模型:", llmModelField)
            .panel
            .apply {
                border = BorderFactory.createTitledBorder("LLM 配置")
            }

        // 分析配置面板
        val analysisPanel = FormBuilder.createFormBuilder()
            .addLabeledComponent("基准分支:", baseBranchField)
            .addComponent(autoDetectBaseBranchCheckBox)
            .addComponent(analyzeUncommittedCheckBox)
            .panel
            .apply {
                border = BorderFactory.createTitledBorder("分析配置")
            }

        // 规则配置面板
        val rulesPanel = FormBuilder.createFormBuilder()
            .addComponent(rulesEnabledCheckBox)
            .addLabeledComponent("自定义规则路径:", customRulesPathField)
            .panel
            .apply {
                border = BorderFactory.createTitledBorder("规则配置")
            }

        // 报告配置面板
        val reportPanel = FormBuilder.createFormBuilder()
            .addLabeledComponent("默认导出格式:", defaultExportFormatComboBox)
            .addLabeledComponent("输出目录:", outputDirectoryField)
            .panel
            .apply {
                border = BorderFactory.createTitledBorder("报告配置")
            }

        // 通知配置面板
        val notificationPanel = FormBuilder.createFormBuilder()
            .addComponent(showNotificationsCheckBox)
            .addLabeledComponent("通知级别:", notificationLevelComboBox)
            .panel
            .apply {
                border = BorderFactory.createTitledBorder("通知配置")
            }

        // 主面板
        panel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = JBUI.Borders.empty(10)

            add(llmPanel)
            add(Box.createVerticalStrut(10))
            add(analysisPanel)
            add(Box.createVerticalStrut(10))
            add(rulesPanel)
            add(Box.createVerticalStrut(10))
            add(reportPanel)
            add(Box.createVerticalStrut(10))
            add(notificationPanel)
            add(Box.createVerticalGlue())
        }

        // 加载当前设置
        reset()

        return panel!!
    }

    override fun isModified(): Boolean {
        return llmEnabledCheckBox.isSelected != settings.llmEnabled ||
               llmProviderComboBox.selectedItem != settings.llmProvider ||
               llmApiKeyField.text != settings.llmApiKey ||
               llmApiEndpointField.text != settings.llmApiEndpoint ||
               llmModelField.text != settings.llmModel ||
               baseBranchField.text != settings.baseBranch ||
               autoDetectBaseBranchCheckBox.isSelected != settings.autoDetectBaseBranch ||
               analyzeUncommittedCheckBox.isSelected != settings.analyzeUncommitted ||
               rulesEnabledCheckBox.isSelected != settings.rulesEnabled ||
               customRulesPathField.text != settings.customRulesPath ||
               defaultExportFormatComboBox.selectedItem != settings.defaultExportFormat ||
               outputDirectoryField.text != settings.outputDirectory ||
               showNotificationsCheckBox.isSelected != settings.showNotifications ||
               notificationLevelComboBox.selectedItem != settings.notificationLevel
    }

    override fun apply() {
        settings.llmEnabled = llmEnabledCheckBox.isSelected
        settings.llmProvider = llmProviderComboBox.selectedItem as String
        settings.llmApiKey = llmApiKeyField.text
        settings.llmApiEndpoint = llmApiEndpointField.text
        settings.llmModel = llmModelField.text
        settings.baseBranch = baseBranchField.text
        settings.autoDetectBaseBranch = autoDetectBaseBranchCheckBox.isSelected
        settings.analyzeUncommitted = analyzeUncommittedCheckBox.isSelected
        settings.rulesEnabled = rulesEnabledCheckBox.isSelected
        settings.customRulesPath = customRulesPathField.text
        settings.defaultExportFormat = defaultExportFormatComboBox.selectedItem as String
        settings.outputDirectory = outputDirectoryField.text
        settings.showNotifications = showNotificationsCheckBox.isSelected
        settings.notificationLevel = notificationLevelComboBox.selectedItem as String
    }

    override fun reset() {
        llmEnabledCheckBox.isSelected = settings.llmEnabled
        llmProviderComboBox.selectedItem = settings.llmProvider
        llmApiKeyField.text = settings.llmApiKey
        llmApiEndpointField.text = settings.llmApiEndpoint
        llmModelField.text = settings.llmModel
        baseBranchField.text = settings.baseBranch
        autoDetectBaseBranchCheckBox.isSelected = settings.autoDetectBaseBranch
        analyzeUncommittedCheckBox.isSelected = settings.analyzeUncommitted
        rulesEnabledCheckBox.isSelected = settings.rulesEnabled
        customRulesPathField.text = settings.customRulesPath
        defaultExportFormatComboBox.selectedItem = settings.defaultExportFormat
        outputDirectoryField.text = settings.outputDirectory
        showNotificationsCheckBox.isSelected = settings.showNotifications
        notificationLevelComboBox.selectedItem = settings.notificationLevel
    }
}
