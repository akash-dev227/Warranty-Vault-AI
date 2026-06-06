package com.example.api

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GenerateContentRequest(
    val contents: List<Content>,
    val generationConfig: GenerationConfig? = null,
    val systemInstruction: Content? = null
)

@JsonClass(generateAdapter = true)
data class Content(
    val parts: List<Part>
)

@JsonClass(generateAdapter = true)
data class Part(
    val text: String? = null,
    val inlineData: InlineData? = null
)

@JsonClass(generateAdapter = true)
data class InlineData(
    val mimeType: String,
    val data: String // Bas64 encoded string
)

@JsonClass(generateAdapter = true)
data class GenerationConfig(
    val temperature: Float? = null,
    val topP: Float? = null,
    val topK: Int? = null,
    val responseMimeType: String? = null
)

@JsonClass(generateAdapter = true)
data class GenerateContentResponse(
    val candidates: List<Candidate>?
)

@JsonClass(generateAdapter = true)
data class Candidate(
    val content: Content?
)

// Extracted invoice metadata JSON structure
@JsonClass(generateAdapter = true)
data class ExtractedJsonInvoice(
    val name: String,
    val brand: String,
    val modelNo: String? = "",
    val serialNo: String? = "",
    val purchaseDate: String, // YYYY-MM-DD
    val warrantyLengthMonths: Int,
    val seller: String? = "",
    val purchasePrice: Double? = 0.0,
    val category: String? = "Other",
    val notes: String? = ""
)
