package com.example.api

import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GenerateContentRequest
    ): GenerateContentResponse
}

object GeminiClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    val service: GeminiApiService by lazy {
        retrofit.create(GeminiApiService::class.java)
    }

    suspend fun checkApiConnection(): Boolean = withContext(Dispatchers.IO) {
        val key = BuildConfig.GEMINI_API_KEY
        key.isNotEmpty() && key != "MY_GEMINI_API_KEY"
    }

    suspend fun parseReceiptTextOrImage(
        text: String?,
        base64Image: String?,
        mimeType: String?
    ): ExtractedJsonInvoice? = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext null
        }

        val prompt = """
            You are a receipt and invoice OCR analyst. Analyze the following receipt/invoice content.
            Extract the following fields and return ONLY a single JSON block. Do not write any markdown wrappers, code blocks (like ```json), introduction or conversational filler. Return just raw JSON.
            
            JSON Fields:
            - name (String: name of the product purchased, e.g. "NeoSmart TV 55 Inch")
            - brand (String: brand of the product, e.g. "Samsung")
            - modelNo (String: model number if found, otherwise empty string)
            - serialNo (String: serial number if found, otherwise empty string)
            - purchaseDate (String: YYYY-MM-DD, e.g. "2025-06-15")
            - warrantyLengthMonths (Int: number of months of warranty. If not mentioned, estimate logically: e.g. smartphones/laptops 12 months, TV/fridges 24 months, furniture 12 months, generic items 12 months)
            - seller (String: name of store or merchant, e.g. "BestBuy")
            - purchasePrice (Double: total purchase cost of this product, e.g. 799.99)
            - category (String: one of "Appliances", "Electronics", "Mobile", "Furniture", "Other")
            - notes (String: description of warranty cover or return details)
            
            Strictly return the JSON structure perfectly formatted.
            
            Receipt Content:
            ${text ?: ""}
        """.trimIndent()

        val parts = mutableListOf<Part>()
        parts.add(Part(text = prompt))
        if (base64Image != null && mimeType != null) {
            parts.add(Part(inlineData = InlineData(mimeType = mimeType, data = base64Image)))
        }

        val requestBody = GenerateContentRequest(
            contents = listOf(Content(parts = parts)),
            generationConfig = GenerationConfig(
                temperature = 0.2f,
                responseMimeType = "application/json"
            )
        )

        try {
            val response = service.generateContent(apiKey, requestBody)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (jsonText != null) {
                // Parse jsonText
                val cleanedJson = cleanJsonString(jsonText)
                val adapter = moshi.adapter(ExtractedJsonInvoice::class.java)
                return@withContext adapter.fromJson(cleanedJson)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext null
    }

    suspend fun getTroubleshootingHelp(
        assetName: String,
        brand: String,
        modelNo: String,
        warrantyStatus: String,
        userQuery: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "API Key is not configured. Please add your GEMINI_API_KEY in the AI Studio Secrets panel."
        }

        val systemPrompt = """
            You are the Expert AI Support Assistant for the "Warranty Vault AI" app.
            Your task is to provide high-quality troubleshooting steps, active support links/phone suggestions, and warranty strategy advice based on the user's issue with a product.
            
            Product Context:
            - Product: $assetName
            - Brand: $brand
            - Model ID: $modelNo
            - Warranty Status: $warrantyStatus (e.g. Active Warranty, Expired, Expiring Soon)
            
            Be direct, helpful, and organized using bullet points and brief bold headers. Address the hardware/software issue if possible. Advise the user if they should claim their warranty or request support directly.
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(Content(parts = listOf(Part(text = userQuery)))),
            systemInstruction = Content(parts = listOf(Part(text = systemPrompt))),
            generationConfig = GenerationConfig(temperature = 0.7f)
        )

        try {
            val response = service.generateContent(apiKey, request)
            return@withContext response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: "No troubleshooting steps were returned. Please try again."
        } catch (e: Exception) {
            return@withContext "Failed to fetch troubleshooting assistance: ${e.message ?: "Unknown Error"}"
        }
    }

    private fun cleanJsonString(raw: String): String {
        var str = raw.trim()
        if (str.startsWith("```json")) {
            str = str.substringAfter("```json").trim()
        } else if (str.startsWith("```")) {
            str = str.substringAfter("```").trim()
        }
        if (str.endsWith("```")) {
            str = str.substringBeforeLast("```").trim()
        }
        return str
    }
}
