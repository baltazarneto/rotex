package com.example.ai

import android.util.Log
import com.example.data.CutSegment
import com.example.data.GeneratedViralScript
import com.example.data.NarrationFormat
import com.example.data.StyleProfile
import com.example.data.VideoMetadata
import com.example.data.estimateSpeakingSeconds
import com.example.media.formatTimeMs
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ViralAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class ViralAiService {

    private val styleProfileSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short catchy name for this viral style profile (max 60 chars)"),
            "hookFormula" to Schema.string(description = "How this creator captures attention in the first 0-3 seconds"),
            "pacingStyle" to Schema.string(description = "Visual cut rhythm, transition speed, and escalation pattern"),
            "narrativeStructure" to Schema.string(description = "Step-by-step retention arc from hook to CTA"),
            "toneOfVoice" to Schema.string(description = "Vocal delivery, emotion, energy, and vocabulary style"),
            "ctaPattern" to Schema.string(description = "How the video drives comments, shares, or subscribes"),
            "viralRules" to Schema.array(
                items = Schema.string(),
                description = "5 to 8 concrete actionable storytelling rules to replicate this viral DNA"
            )
        )
    )

    private val viralScriptSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Best high-CTR YouTube title (max 100 chars)"),
            "altTitles" to Schema.array(
                items = Schema.string(),
                description = "4 alternative scroll-stopping titles"
            ),
            "hookText" to Schema.string(description = "Explosive opening hook spoken in the first 0-3 seconds"),
            "fullNarration" to Schema.string(description = "Complete extraordinary high-retention narration script ready to record"),
            "descriptionSeo" to Schema.string(description = "SEO-friendly YouTube video description"),
            "thumbnailConcept" to Schema.string(description = "Striking thumbnail visual concept with 2-3 bold overlay words"),
            "tags" to Schema.array(
                items = Schema.string(),
                description = "8 to 15 relevant SEO tags"
            ),
            "recommendedFormat" to Schema.enumeration(
                values = listOf("CURTA", "LONGA"),
                description = "Whether this video works best with a short punchy narration (CURTA) or a longer deep storytelling narration (LONGA)"
            ),
            "formatReason" to Schema.string(
                description = "Short explanation in target language of why CURTA or LONGA fits the video duration and visual pacing"
            ),
            "estimatedNarrationSeconds" to Schema.integer(
                description = "Estimated speaking duration in seconds for the generated narration script"
            ),
            "segments" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer(description = "Clip start timestamp in milliseconds within video duration"),
                        "endMs" to Schema.integer(description = "Clip end timestamp in milliseconds, greater than startMs"),
                        "beatLabel" to Schema.string(description = "Short uppercase beat label e.g. GANCHO, TENSAO, REVELACAO, CTA"),
                        "narration" to Schema.string(description = "Exact punchy narration line spoken during this cut"),
                        "visualCue" to Schema.string(description = "Editing note matching what appears on screen during this cut")
                    )
                ),
                description = "Ordered timeline of 4 to 14 sharp video cuts synced to the narration"
            )
        )
    )

    private fun styleConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = styleProfileSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun scriptConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = viralScriptSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStyleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = styleConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackStyleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = styleConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryScriptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = scriptConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackScriptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = scriptConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeReferenceVideo(
        video: VideoMetadata,
        channelNameOrHint: String,
        optionalTranscript: String,
        targetLanguage: String
    ): StyleProfile {
        val promptContent = content {
            text(
                """
                Você é um diretor criativo de YouTube especialista em retenção extrema e engenharia reversa de roteiros virais.
                Analise as cenas extraídas do vídeo de referência abaixo (duração total: ${formatTimeMs(video.durationMs)}, arquivo: ${video.displayName}).
                ${if (channelNameOrHint.isNotBlank()) "Canal/Referência: $channelNameOrHint" else ""}
                ${if (optionalTranscript.isNotBlank()) "Transcrição/notas fornecidas pelo criador:\n$optionalTranscript" else ""}

                Extraia o DNA viral replicável deste estilo. Escreva TODOS os campos no idioma: $targetLanguage.
                Foque em: fórmula de gancho dos primeiros 3 segundos, ritmo de cortes, progressão de curiosidade, tom emocional e fechamento CTA.
                """.trimIndent()
            )
            video.frames.forEachIndexed { idx, frame ->
                text("Quadro ${idx + 1} (${formatTimeMs(frame.timestampMs)}):")
                image(frame.bitmap)
            }
        }

        val rawJson = runWithFallback(primaryStyleModel, fallbackStyleModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("A IA retornou uma resposta vazia. Tente novamente.")
        }

        val json = JSONObject(rawJson)
        val rulesArr = json.optJSONArray("viralRules")
        val rules = if (rulesArr != null) {
            (0 until rulesArr.length()).mapNotNull { rulesArr.optString(it).takeIf(String::isNotBlank) }.take(12)
        } else emptyList()

        return StyleProfile(
            name = json.optString("name", "Estilo Viral").take(80),
            sourceLabel = channelNameOrHint.ifBlank { video.displayName }.take(120),
            language = targetLanguage.take(40),
            hookFormula = json.optString("hookFormula").take(600),
            pacingStyle = json.optString("pacingStyle").take(600),
            narrativeStructure = json.optString("narrativeStructure").take(1200),
            toneOfVoice = json.optString("toneOfVoice").take(600),
            ctaPattern = json.optString("ctaPattern").take(500),
            viralRules = rules
        )
    }

    suspend fun generateViralNarrationAndCuts(
        video: VideoMetadata,
        language: String,
        vibe: String,
        formatPreference: NarrationFormat,
        styleProfile: StyleProfile?,
        extraInstructions: String
    ): GeneratedViralScript {
        val styleBlock = if (styleProfile != null) {
            """
            APLIQUE ESTE DNA VIRAL ESTUDADO:
            - Estilo: ${styleProfile.name}
            - Fórmula de gancho: ${styleProfile.hookFormula}
            - Ritmo de cortes: ${styleProfile.pacingStyle}
            - Estrutura: ${styleProfile.narrativeStructure}
            - Tom de voz: ${styleProfile.toneOfVoice}
            - CTA: ${styleProfile.ctaPattern}
            - Regras obrigatórias: ${styleProfile.viralRules.joinToString(" | ")}
            """.trimIndent()
        } else {
            "Use estrutura viral moderna de altíssima retenção: gancho brutal (0-3s), loop aberto de curiosidade, escalada de tensão, virada/clímax e CTA natural."
        }

        val totalSec = (video.durationMs / 1000L).coerceAtLeast(1L)
        val formatInstruction = when (formatPreference) {
            NarrationFormat.AUTO ->
                "MODO DE DURAÇÃO: AUTO — analise a duração real (${totalSec}s) e a densidade visual das cenas para decidir se a narração deve ser CURTA (ritmo rápido de Shorts, ~2.5 palavras/s) ou LONGA (storytelling profundo, ~2.2 palavras/s), justificando em formatReason."
            NarrationFormat.CURTA ->
                "MODO DE DURAÇÃO: CURTA (FORÇADA) — escreva uma narração ultra direta, elétrica e condensada (ritmo de Shorts, frases curtas, zero enrolação) que caiba confortavelmente em até ${totalSec}s."
            NarrationFormat.LONGA ->
                "MODO DE DURAÇÃO: LONGA (FORÇADA) — escreva uma narração cinematográfica, rica em detalhes, tensão progressiva e desenvolvimento completo (aprox. 2.2 palavras/s cobrindo bem toda a duração de ${totalSec}s)."
        }

        val promptContent = content {
            text(
                """
                Você é o maior roteirista e editor de vídeos virais do YouTube.
                Assista com atenção aos quadros cronológicos do vídeo do usuário abaixo.
                Duração REAL do vídeo: ${video.durationMs} ms (${formatTimeMs(video.durationMs)} / ${totalSec}s), resolução ${video.width}x${video.height}.
                Idioma OBRIGATÓRIO para TODO o roteiro, títulos, descrição, tags, justificativa e falas: $language
                Energia / Vibe desejada: $vibe
                $formatInstruction
                $styleBlock
                ${if (extraInstructions.isNotBlank()) "Contexto adicional do criador:\n$extraInstructions" else ""}

                MISSÃO:
                Crie uma narração FORA DO COMUM, hipnótica, cinematográfica e impossível de ignorar, 100% ancorada no que REALMENTE aparece nos quadros do vídeo.
                Nada de introduções lentas como "Olá pessoal". Comece já no impacto máximo!
                Monte entre 5 e 10 cortes (segments) ordenados que vão de 0 até ${video.durationMs} ms.
                Cada segmento DEVE respeitar:
                - 0 <= startMs < endMs <= ${video.durationMs}
                - Duração mínima de cada corte: 1200 ms (exceto se o vídeo inteiro for menor que 6s)
                - A fala `narration` deve caber naturalmente no tempo (endMs - startMs)
                - `visualCue` deve descrever exatamente o que o vídeo mostra naquele corte e qual efeito/energia de edição usar.
                - `beatLabel` curto em MAIÚSCULAS (ex.: GANCHO, CHOQUE, PROVA, VIRADA, CLIMAX, CTA).
                """.trimIndent()
            )
            video.frames.forEachIndexed { idx, frame ->
                text("Quadro ${idx + 1} (${frame.timestampMs} ms / ${formatTimeMs(frame.timestampMs)}):")
                image(frame.bitmap)
            }
        }

        val rawJson = runWithFallback(primaryScriptModel, fallbackScriptModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("A IA retornou uma resposta vazia. Tente novamente.")
        }

        val json = JSONObject(rawJson)
        val altTitlesArr = json.optJSONArray("altTitles")
        val altTitles = if (altTitlesArr != null) {
            (0 until altTitlesArr.length()).mapNotNull { altTitlesArr.optString(it).takeIf(String::isNotBlank) }.take(6)
        } else emptyList()

        val tagsArr = json.optJSONArray("tags")
        val tags = if (tagsArr != null) {
            (0 until tagsArr.length()).mapNotNull { tagsArr.optString(it).takeIf(String::isNotBlank) }.take(20)
        } else emptyList()

        val segArr = json.optJSONArray("segments")
        val parsedSegments = mutableListOf<CutSegment>()
        if (segArr != null) {
            for (i in 0 until segArr.length()) {
                val obj = segArr.optJSONObject(i) ?: continue
                val start = obj.optLong("startMs", 0L).coerceIn(0L, (video.durationMs - 500L).coerceAtLeast(0L))
                val end = obj.optLong("endMs", video.durationMs).coerceIn(start + 400L, video.durationMs)
                if (end > start) {
                    parsedSegments.add(
                        CutSegment(
                            startMs = start,
                            endMs = end,
                            beatLabel = obj.optString("beatLabel", "CENA").uppercase().take(32),
                            narration = obj.optString("narration").take(600),
                            visualCue = obj.optString("visualCue").take(240),
                            enabled = true
                        )
                    )
                }
            }
        }

        val safeSegments = if (parsedSegments.isNotEmpty()) {
            parsedSegments
        } else {
            val half = (video.durationMs / 2L).coerceAtLeast(1000L)
            listOf(
                CutSegment(0L, half, json.optString("hookText"), "Abertura de impacto", "GANCHO", true),
                CutSegment(half, video.durationMs, json.optString("fullNarration").take(500), "Desfecho principal", "CLIMAX", true)
            )
        }

        val fullNarration = json.optString("fullNarration").take(15000)
        val rawFormat = json.optString("recommendedFormat").uppercase()
        val recommendedFormat = when {
            formatPreference != NarrationFormat.AUTO -> formatPreference
            rawFormat == "LONGA" -> NarrationFormat.LONGA
            rawFormat == "CURTA" -> NarrationFormat.CURTA
            else -> video.recommendedFormat
        }
        val estimatedSeconds = json.optLong("estimatedNarrationSeconds", 0L)
            .takeIf { it > 0L }
            ?: estimateSpeakingSeconds(fullNarration, recommendedFormat)

        return GeneratedViralScript(
            title = json.optString("title", "Roteiro Viral").take(120),
            altTitles = altTitles,
            hookText = json.optString("hookText").take(1000),
            fullNarration = fullNarration,
            descriptionSeo = json.optString("descriptionSeo").take(3000),
            thumbnailConcept = json.optString("thumbnailConcept").take(800),
            tags = tags,
            segments = safeSegments,
            recommendedFormat = recommendedFormat,
            formatReason = json.optString("formatReason").take(500),
            estimatedNarrationSeconds = estimatedSeconds
        )
    }
}
