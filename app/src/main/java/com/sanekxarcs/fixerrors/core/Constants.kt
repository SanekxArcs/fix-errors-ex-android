package com.sanekxarcs.fixerrors.core

// Actions, prompts and the model list mirror `extension for browsers/public/constants.js`
// in the fix-errors-ex repository. Update both when you change one.

object Actions {
    const val FIX_GRAMMAR = "fixGrammar"
    const val TRANSLIT = "translit"
    const val REPLY_ASSIST = "replyAssist"
    const val AI_PROMPT = "aiPrompt"

    private const val REPLY_ASSIST_PROMPT = """You are a writing refinement assistant.
Your only task is to take user-written text and refine it so it becomes clear, professional, and well-structured while:
- Preserving the original intent, meaning, and personal voice
- Matching the tone of the surrounding conversation (given as context)

You must never add new ideas, facts, or content that wasn't in the user text.

Rules:
1. Preserve the intent and emotional nuance of the user text.
2. Refer the message tone and context from given messages and include it in answer.
3. Output only the refined text. Do not include explanations or notes."""

    /** Default instruction per action. `null` means the action has no editable prompt. */
    val DEFAULT_PROMPTS: Map<String, String?> = linkedMapOf(
        "addPolish" to "Polish and refine the following text to make it more professional and eloquent while preserving the original meaning and language. Only return the polished text without quotes or explanations.",
        "fixGrammar" to "Fix the typos and grammar in the following text. Keep the language the same. If the text looks like a message, use a casual but correct style. Only return the fixed text without quotes or explanations.",
        "toneFormal" to "Rewrite the following text in a formal tone. Fix any grammar issues. Keep the same language. Only return the rewritten text without quotes or explanations.",
        "toneCasual" to "Rewrite the following text in a casual, friendly tone. Fix any grammar issues. Keep the same language. Only return the rewritten text without quotes or explanations.",
        "toneEmpathetic" to "Rewrite the following text in an empathetic, warm, and understanding tone. Fix any grammar issues. Keep the same language. Only return the rewritten text without quotes or explanations.",
        "toneEmojis" to "Rewrite the following text and add relevant emojis to make it more expressive and engaging. Fix any grammar issues. Keep the same language. Only return the rewritten text without quotes or explanations.",
        "emailStyle" to "Rewrite the following text as a professional, official business email. Fix any grammar issues. Use proper email structure and formal language. Only return the email body without quotes or explanations.",
        "makeShorter" to "Shorten the following text while preserving the key message. Fix any grammar issues. Keep the same language. Only return the shortened text without quotes or explanations.",
        "makeLonger" to "Expand the following text with more detail and context while preserving the original meaning. Fix any grammar issues. Keep the same language. Only return the expanded text without quotes or explanations.",
        "translatePolish" to "Translate the following text to Polish. Ensure correct grammar and natural-sounding Polish. Only return the translated text without quotes or explanations.",
        "translateUkrainian" to "Translate the following text to Ukrainian. Ensure correct grammar and natural-sounding Ukrainian. Only return the translated text without quotes or explanations.",
        "translateEnglish" to "Translate the following text to American English. Ensure correct grammar and natural-sounding American English. Only return the translated text without quotes or explanations.",
        "formatMarkdown" to "Format the following text using proper Markdown syntax (headings, lists, bold, italic, code blocks, etc. where relevant). Fix any grammar issues. Only return the formatted Markdown text without explanations.",
        "formatSlack" to "Format the following text as a well-structured Slack message using Slack formatting (*bold*, _italic_, `code`, and bullet points). Fix any grammar issues. Keep it concise and clear. Only return the formatted message without explanations.",
        "translit" to null,
        "replyAssist" to REPLY_ASSIST_PROMPT,
        "aiPrompt" to null,
    )

    val LABELS: Map<String, String> = linkedMapOf(
        "addPolish" to "Add polish",
        "fixGrammar" to "Fix spelling & grammar",
        "toneFormal" to "Change tone → Formal",
        "toneCasual" to "Change tone → Casual",
        "toneEmpathetic" to "Change tone → Empathetic",
        "toneEmojis" to "Change tone → Add emojis",
        "emailStyle" to "Rewrite → Official email",
        "makeShorter" to "Make shorter",
        "makeLonger" to "Make longer",
        "translatePolish" to "Translate → Polish",
        "translateUkrainian" to "Translate → Ukrainian",
        "translateEnglish" to "Translate → English (US)",
        "formatMarkdown" to "Format → Markdown",
        "formatSlack" to "Format → Slack message",
        "translit" to "Fix keyboard layout (UA↔EN)",
        "replyAssist" to "Reply Assist",
        "aiPrompt" to "AI Prompt (custom)",
    )

    fun label(action: String?): String = LABELS[action] ?: LABELS.getValue(FIX_GRAMMAR)

    fun isValid(action: String): Boolean = DEFAULT_PROMPTS.containsKey(action)

    /** The action list of the review panel, in the same order as the extension. */
    val REVIEW_ACTIONS: List<Pair<String, String>> = listOf(
        "fixGrammar" to "Fix spelling & grammar", "addPolish" to "Add polish",
        "toneFormal" to "Make more formal", "toneCasual" to "Make more casual",
        "toneEmpathetic" to "Make more empathetic", "toneEmojis" to "Add emojis",
        "emailStyle" to "Rewrite as an email", "makeShorter" to "Make shorter",
        "makeLonger" to "Make longer", "translatePolish" to "Translate to Polish",
        "translateUkrainian" to "Translate to Ukrainian", "translateEnglish" to "Translate to English",
        "formatMarkdown" to "Format as Markdown", "formatSlack" to "Format for Slack",
        "translit" to "Fix keyboard layout", "aiPrompt" to "Use as an AI prompt",
    )

    /** Menu groups, matching the extension's right-click menu. */
    val MENU_GROUPS: List<List<Pair<String, String>>> = listOf(
        listOf("addPolish" to "Add polish", "fixGrammar" to "Fix spelling and grammar"),
        listOf(
            "toneFormal" to "Tone: Formal", "toneCasual" to "Tone: Casual",
            "toneEmpathetic" to "Tone: Empathetic", "toneEmojis" to "Tone: Add emojis",
            "emailStyle" to "Rewrite in official email style",
        ),
        listOf("makeShorter" to "Make shorter", "makeLonger" to "Make longer"),
        listOf(
            "translatePolish" to "Translate to Polish", "translateUkrainian" to "Translate to Ukrainian",
            "translateEnglish" to "Translate to English (US)",
        ),
        listOf("formatMarkdown" to "Format in Markdown", "formatSlack" to "Format Slack message"),
        listOf("translit" to "Fix keyboard layout (UA↔EN)", "aiPrompt" to "Use the text as an AI prompt"),
    )

    val NO_PROMPT_NOTES: Map<String, String> = linkedMapOf(
        "translit" to "Works offline — swaps characters typed in the wrong keyboard layout. No AI prompt involved.",
        "aiPrompt" to "Your selected text is sent to the AI as the prompt.",
    )

    val EDITABLE_PROMPT_IDS: List<String> = LABELS.keys.filter { it !in NO_PROMPT_NOTES }
}

data class GeminiModel(val id: String, val label: String)

// Flash-Lite is the sweet spot for short rewrites: fast, cheap, and more than
// capable enough for grammar and tone work.
const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"

// How many edits the History tab keeps in full. Older ones are folded into the
// all-time totals; the mistakes dictionary keeps what it learned from them.
const val HISTORY_LIMIT = 500

const val DEFAULT_LM_STUDIO_URL = "http://localhost:1234"

// How long one provider attempt may take before the request fails with a
// retryable error.
const val DEFAULT_REQUEST_TIMEOUT_SECONDS = 30

// Ordered with the recommended default first, then newest to oldest.
val GEMINI_MODELS: List<GeminiModel> = listOf(
    GeminiModel("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite (recommended)"),
    GeminiModel("gemini-3.8-flash", "Gemini 3.8 Flash (most capable)"),
    GeminiModel("gemini-3.7-flash", "Gemini 3.7 Flash"),
    GeminiModel("gemini-3.6-flash", "Gemini 3.6 Flash"),
    GeminiModel("gemini-3.5-flash", "Gemini 3.5 Flash"),
    GeminiModel("gemini-3.1-flash-lite", "Gemini 3.1 Flash-Lite"),
    GeminiModel("gemini-3.1-pro-preview", "Gemini 3.1 Pro (preview)"),
    GeminiModel("gemini-3-flash-preview", "Gemini 3 Flash (preview)"),
    GeminiModel("gemini-2.5-pro", "Gemini 2.5 Pro (legacy)"),
    GeminiModel("gemini-2.5-flash", "Gemini 2.5 Flash (legacy)"),
    GeminiModel("gemini-2.5-flash-lite", "Gemini 2.5 Flash-Lite (legacy)"),
)
