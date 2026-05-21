package com.example.data

import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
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

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<Content>,
    val generationConfig: GenerationConfig? = null,
    @Json(name = "systemInstruction") val systemInstruction: Content? = null
)

@JsonClass(generateAdapter = true)
data class Content(
    val parts: List<Part>
)

@JsonClass(generateAdapter = true)
data class Part(
    val text: String
)

@JsonClass(generateAdapter = true)
data class GenerationConfig(
    val responseMimeType: String? = null,
    val temperature: Double? = null
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<Candidate>?
)

@JsonClass(generateAdapter = true)
data class Candidate(
    val content: Content?
)

// Main parsed search result payload
@JsonClass(generateAdapter = true)
data class SearchResult(
    val description: String,
    val links: List<WebResource>,
    val videos: List<VideoResource>
) {
    companion object {
        fun createEmpty() = SearchResult(
            description = "",
            links = emptyList(),
            videos = emptyList()
        )
    }
}

@JsonClass(generateAdapter = true)
data class WebResource(
    val title: String,
    val url: String,
    val sourceName: String,
    val description: String
)

@JsonClass(generateAdapter = true)
data class VideoResource(
    val title: String,
    val channel: String,
    val searchQuery: String,
    val description: String
)

interface GeminiApi {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi: Moshi = Moshi.Builder()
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

    val apiService: GeminiApi = retrofit.create(GeminiApi::class.java)

    // Moshi parser specifically for the JSON string search result returned by Gemini
    private val resultAdapter = moshi.adapter(SearchResult::class.java)

    fun parseSearchResult(rawResponse: String): SearchResult? {
        val cleaned = rawResponse
            .trim()
            .removePrefix("```json")
            .removeSuffix("```")
            .trim()
        return try {
            resultAdapter.fromJson(cleaned)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
