package com.risk.analyzer.llm.service

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.risk.analyzer.config.FinancialRiskSettings
import com.risk.analyzer.llm.client.LlmApiClient
import com.risk.analyzer.llm.client.LlmChatRequest
import com.risk.analyzer.llm.prompt.FinancialRiskPromptBuilder
import com.risk.analyzer.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * LLM 分析结果
 */
data class LlmAnalysisResult(
    val riskLevel: String,
    val risks: List<LlmRisk>,
    val suggestions: List<LlmSuggestion>
) {
    data class LlmRisk(
        val type: String,
        val description: String,
        val lineNumber: Int?,
        val severity: String
    )

    data class LlmSuggestion(
        val category: String,
        val description: String,
        val implementation: String?,
        val codeExample: String?
    )
}

/**
 * LLM 服务接口
 */
interface LlmService {
    suspend fun analyzeFinancialRisk(
        fileChanges: List<FileChange>,
        financialOperations: List<FinancialOperation>
    ): Result<LlmAnalysisResult>
}

/**
 * LLM 服务实现
 */
class LlmServiceImpl : LlmService {

    private val client = LlmApiClient()
    private val promptBuilder = FinancialRiskPromptBuilder()
    private val gson = Gson()

    override suspend fun analyzeFinancialRisk(
        fileChanges: List<FileChange>,
        financialOperations: List<FinancialOperation>
    ): Result<LlmAnalysisResult> = withContext(Dispatchers.IO) {
        try {
            val settings = FinancialRiskSettings.getInstance()
            if (!settings.llmEnabled) {
                return@withContext Result.failure(IllegalStateException("LLM 分析未启用"))
            }

            // 构建 Prompt
            val systemPrompt = promptBuilder.buildSystemPrompt()
            val userPrompt = promptBuilder.buildUserPrompt(fileChanges, financialOperations)

            // 发送请求
            val messages = listOf(
                LlmChatRequest.Message(role = "system", content = systemPrompt),
                LlmChatRequest.Message(role = "user", content = userPrompt)
            )

            val response = when (settings.llmProvider.lowercase()) {
                "openai" -> client.sendChat(
                    endpoint = "${settings.llmApiEndpoint}/chat/completions",
                    apiKey = settings.llmApiKey,
                    model = settings.llmModel,
                    messages = messages
                )
                "deepseek" -> client.sendDeepSeekChat(
                    apiKey = settings.llmApiKey,
                    model = settings.llmModel,
                    messages = messages
                )
                "glm" -> client.sendGlmChat(
                    apiKey = settings.llmApiKey,
                    model = settings.llmModel,
                    messages = messages
                )
                else -> client.sendChat(
                    endpoint = "${settings.llmApiEndpoint}/chat/completions",
                    apiKey = settings.llmApiKey,
                    model = settings.llmModel,
                    messages = messages
                )
            }

            response.fold(
                onSuccess = { chatResponse ->
                    val content = chatResponse.choices.firstOrNull()?.message?.content ?: ""
                    val result = parseAnalysisResult(content)
                    Result.success(result)
                },
                onFailure = { error ->
                    Result.failure(error)
                }
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 解析 LLM 响应
     */
    private fun parseAnalysisResult(content: String): LlmAnalysisResult {
        return try {
            // 尝试从响应中提取 JSON
            val jsonStart = content.indexOf("{")
            val jsonEnd = content.lastIndexOf("}") + 1

            if (jsonStart >= 0 && jsonEnd > jsonStart) {
                val jsonContent = content.substring(jsonStart, jsonEnd)
                gson.fromJson(jsonContent, LlmAnalysisResult::class.java)
            } else {
                // 如果无法解析 JSON，创建默认结果
                LlmAnalysisResult(
                    riskLevel = "UNKNOWN",
                    risks = emptyList(),
                    suggestions = listOf(
                        LlmAnalysisResult.LlmSuggestion(
                            category = "GENERAL",
                            description = content,
                            implementation = null,
                            codeExample = null
                        )
                    )
                )
            }
        } catch (e: Exception) {
            LlmAnalysisResult(
                riskLevel = "UNKNOWN",
                risks = emptyList(),
                suggestions = listOf(
                    LlmAnalysisResult.LlmSuggestion(
                        category = "ERROR",
                        description = "解析 LLM 响应失败: ${e.message}",
                        implementation = null,
                        codeExample = null
                    )
                )
            )
        }
    }

    /**
     * 将 LLM 结果转换为风险项
     */
    fun convertToRiskItems(result: LlmAnalysisResult, filePath: String): List<RiskItem> {
        return result.risks.mapIndexed { index, risk ->
            RiskItem(
                id = "LLM-${index}",
                ruleId = "LLM-ANALYSIS",
                name = risk.type,
                description = risk.description,
                severity = try {
                    Severity.valueOf(risk.severity.uppercase())
                } catch (e: Exception) {
                    Severity.MEDIUM
                },
                riskLevel = try {
                    RiskLevel.valueOf(risk.severity.uppercase())
                } catch (e: Exception) {
                    RiskLevel.MEDIUM
                },
                filePath = filePath,
                lineNumber = risk.lineNumber,
                llmAnalysis = risk.description
            )
        }
    }

    /**
     * 将 LLM 建议转换为核对建议
     */
    fun convertToCheckSuggestions(result: LlmAnalysisResult): List<CheckSuggestion> {
        return result.suggestions.map { suggestion ->
            CheckSuggestion(
                category = try {
                    CheckCategory.valueOf(suggestion.category.uppercase())
                } catch (e: Exception) {
                    CheckCategory.INTERNAL
                },
                title = suggestion.category,
                description = suggestion.description,
                implementation = suggestion.implementation ?: "",
                codeExample = suggestion.codeExample
            )
        }
    }
}
