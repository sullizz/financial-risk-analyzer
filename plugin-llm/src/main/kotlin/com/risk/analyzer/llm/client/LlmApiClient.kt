package com.risk.analyzer.llm.client

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

/**
 * LLM API 响应模型
 */
data class LlmChatRequest(
    val model: String,
    val messages: List<Message>,
    val temperature: Double = 0.7,
    val maxTokens: Int = 4000
) {
    data class Message(
        val role: String,
        val content: String
    )
}

data class LlmChatResponse(
    val id: String,
    val choices: List<Choice>,
    val usage: Usage?
) {
    data class Choice(
        val index: Int,
        val message: Message,
        val finishReason: String
    ) {
        data class Message(
            val role: String,
            val content: String
        )
    }

    data class Usage(
        @SerializedName("prompt_tokens") val promptTokens: Int,
        @SerializedName("completion_tokens") val completionTokens: Int,
        @SerializedName("total_tokens") val totalTokens: Int
    )
}

/**
 * LLM API 接口
 */
interface LlmApiService {
    @POST
    suspend fun chat(
        @Url url: String,
        @Header("Authorization") authorization: String,
        @Body request: LlmChatRequest
    ): LlmChatResponse
}

/**
 * LLM API 客户端
 */
class LlmApiClient {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl("https://api.openai.com/")  // 默认 base URL，实际使用动态 URL
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create(Gson()))
        .build()

    private val apiService = retrofit.create(LlmApiService::class.java)

    /**
     * 发送聊天请求
     */
    suspend fun sendChat(
        endpoint: String,
        apiKey: String,
        model: String,
        messages: List<LlmChatRequest.Message>
    ): Result<LlmChatResponse> {
        return try {
            val request = LlmChatRequest(
                model = model,
                messages = messages
            )
            val response = apiService.chat(
                url = endpoint,
                authorization = "Bearer $apiKey",
                request = request
            )
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * DeepSeek API 客户端
     */
    suspend fun sendDeepSeekChat(
        apiKey: String,
        model: String,
        messages: List<LlmChatRequest.Message>
    ): Result<LlmChatResponse> {
        return sendChat(
            endpoint = "https://api.deepseek.com/v1/chat/completions",
            apiKey = apiKey,
            model = model,
            messages = messages
        )
    }

    /**
     * 智谱 GLM API 客户端
     */
    suspend fun sendGlmChat(
        apiKey: String,
        model: String,
        messages: List<LlmChatRequest.Message>
    ): Result<LlmChatResponse> {
        return sendChat(
            endpoint = "https://open.bigmodel.cn/api/paas/v4/chat/completions",
            apiKey = apiKey,
            model = model,
            messages = messages
        )
    }
}
