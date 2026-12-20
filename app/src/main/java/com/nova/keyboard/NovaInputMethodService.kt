package com.nova.keyboard

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection

class NovaInputMethodService : InputMethodService() {
    private var keyboard: NovaKeyboardView? = null
    private var caps = false
    private var capsLock = false
    private var panel = "keys"
    private var symbols = false
    private val composing = StringBuilder()
    private var lastSpaceTime = 0L
    private var clipboardText = ""

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        language = getSharedPreferences("nova", Context.MODE_PRIVATE).getString("language", "ru") ?: "ru"
        currentLanguage = language
        keyboard = NovaKeyboardView(this).also {
            it.listener = ::onKey
            it.setLanguage(language)
            it.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        return keyboard!!
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        composing.clear()
        language = getSharedPreferences("nova", Context.MODE_PRIVATE).getString("language", "ru") ?: "ru"
        currentLanguage = language
        capsLock = false
        symbols = false
        panel = "keys"
        caps = shouldAutoCapitalize()
        keyboard?.setLanguage(language)
        keyboard?.setSymbols(false)
        keyboard?.setCaps(caps)
        keyboard?.setPanel(panel)
        refreshSuggestions()
    }

    override fun onFinishInput() {
        composing.clear()
        panel = "keys"
        super.onFinishInput()
    }

    private fun onKey(key: String) {
        val ic = currentInputConnection ?: return
        val prefs = getSharedPreferences("nova", Context.MODE_PRIVATE)
        if (prefs.getBoolean("vibration", true)) try {
            val v = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(13, 42))
            else @Suppress("DEPRECATION") v.vibrate(13)
        } catch (_: Exception) {}
        if (prefs.getBoolean("sound", false)) try {
            (getSystemService(AUDIO_SERVICE) as AudioManager).playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
        } catch (_: Exception) {}

        if (key.startsWith("EMOJI:") || key.startsWith("STICKER:")) {
            ic.commitText(key.substringAfter(':'), 1)
            panel = "keys"
            keyboard?.setPanel(panel)
            refreshSuggestions()
            return
        }

        when (key) {
            "SHIFT" -> {
                caps = !caps
                if (!caps) capsLock = false
                keyboard?.setCaps(caps, capsLock)
            }
            "CAPS_LOCK" -> {
                capsLock = !capsLock
                caps = capsLock
                keyboard?.setCaps(caps, capsLock)
            }
            "LANG" -> switchLanguage()
            "SPACE" -> insertSpace(ic)
            "DELETE" -> {
                if (composing.isNotEmpty()) {
                    composing.deleteAt(composing.length - 1)
                    if (composing.isEmpty()) ic.finishComposingText() else ic.setComposingText(composing, 1)
                } else ic.deleteSurroundingText(1, 0)
                refreshSuggestions()
            }
            "ENTER" -> {
                finishComposing(ic)
                val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: 0
                if (action != 0 && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) ic.performEditorAction(action)
                else {
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
                }
            }
            "SETTINGS" -> {
                panel = "keys"; keyboard?.setPanel(panel)
                finishComposing(ic)
                startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "VOICE" -> {
                panel = "keys"; keyboard?.setPanel(panel)
                finishComposing(ic)
                pendingVoiceConnection = ic
                startActivity(Intent(this, VoiceInputActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "CLIP" -> {
                panel = if (panel == "clip") "keys" else "clip"
                keyboard?.setPanel(panel)
                if (panel == "clip") loadClipboard()
            }
            "EMOJI" -> openPanel("emoji")
            "STICKER" -> openPanel("stickers")
            "GIF" -> openPanel("gif")
            "MENU" -> openPanel("menu")
            "THEME" -> {
                panel = "keys"; keyboard?.setPanel(panel)
                val current = prefs.getBoolean("brightNeon", false)
                prefs.edit().putBoolean("brightNeon", !current).apply()
                keyboard?.invalidate()
            }
            "HIDE" -> requestHideSelf(0)
            "BACK" -> { panel = "keys"; keyboard?.setPanel(panel); refreshSuggestions() }
            "SYMBOLS" -> { symbols = true; keyboard?.setSymbols(true); keyboard?.setPanel("keys") }
            "LETTERS" -> { symbols = false; keyboard?.setSymbols(false); keyboard?.setPanel("keys") }
            "ABC" -> { symbols = false; keyboard?.setSymbols(false); keyboard?.setPanel("keys") }
            "?123" -> { symbols = true; keyboard?.setSymbols(true); keyboard?.setPanel("keys") }
            "CLIP0" -> {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                val item = cm.primaryClip?.getItemAt(0)?.coerceToText(this)
                if (item != null) ic.commitText(item, 1)
                panel = "keys"
                keyboard?.setPanel(panel)
            }
            "OPEN_GIF" -> {
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://tenor.com/")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
            }
            "SUG0", "SUG1", "SUG2" -> chooseSuggestion(key.last().digitToInt())
            else -> {
                if (key.length == 1) {
                    val char = if (caps && key[0].isLetter()) key.uppercase() else key
                    if (isPasswordField() || !char[0].isLetter()) {
                        finishComposing(ic)
                        ic.commitText(char, 1)
                    } else {
                        composing.append(char)
                        ic.setComposingText(composing, 1)
                    }
                    if (caps && !capsLock) {
                        caps = false
                        keyboard?.setCaps(false)
                    }
                    refreshSuggestions()
                }
            }
        }
    }

    private fun openPanel(name: String) {
        panel = name
        keyboard?.setPanel(name)
        if (name == "clip") loadClipboard()
    }

    private fun switchLanguage() {
        panel = "keys"; keyboard?.setPanel(panel)
        language = if (language == "ru") "en" else "ru"
        currentLanguage = language
        getSharedPreferences("nova", Context.MODE_PRIVATE).edit().putString("language", language).apply()
        keyboard?.setLanguage(language)
        refreshSuggestions()
    }

    private fun insertSpace(ic: InputConnection) {
        if (composing.isNotEmpty()) {
            val raw = composing.toString()
            ic.commitText(correctWord(raw) + " ", 1)
            composing.clear()
        } else {
            val now = System.currentTimeMillis()
            val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
            if (now - lastSpaceTime < 650L && before == " ") {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                caps = true
                keyboard?.setCaps(caps)
            } else ic.commitText(" ", 1)
            lastSpaceTime = now
        }
        if (!capsLock) caps = shouldAutoCapitalize()
        keyboard?.setCaps(caps, capsLock)
        refreshSuggestions()
    }

    private fun shouldAutoCapitalize(): Boolean {
        if (isPasswordField()) return false
        val before = currentInputConnection?.getTextBeforeCursor(3, 0)?.toString().orEmpty()
        return before.isBlank() || before.endsWith(". ") || before.endsWith("! ") || before.endsWith("? ") || before.endsWith("\n")
    }

    private fun isPasswordField(): Boolean {
        val type = currentInputEditorInfo?.inputType ?: return false
        val variation = type and InputType.TYPE_MASK_VARIATION
        return when (type and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    private fun correctWord(word: String): String {
        if (isPasswordField() || !getSharedPreferences("nova", Context.MODE_PRIVATE).getBoolean("autocorrect", true)) return word
        val map = if (language == "ru") mapOf(
            "превет" to "привет", "превит" to "привет", "спосибо" to "спасибо",
            "пажалуйста" to "пожалуйста", "пожалусто" to "пожалуйста",
            "севодня" to "сегодня", "завтро" to "завтра", "потомушто" to "потому что",
            "какдила" to "как дела", "чево" to "чего", "щас" to "сейчас"
        ) else mapOf(
            "teh" to "the", "thier" to "their", "adn" to "and", "recieve" to "receive",
            "wierd" to "weird", "becuase" to "because", "definately" to "definitely"
        )
        val fixed = map[word.lowercase()] ?: return word
        return if (word.firstOrNull()?.isUpperCase() == true) fixed.replaceFirstChar { it.uppercase() } else fixed
    }

    private fun finishComposing(ic: InputConnection) {
        if (composing.isNotEmpty()) {
            ic.commitText(composing.toString(), 1)
            composing.clear()
        } else ic.finishComposingText()
    }

    private fun chooseSuggestion(index: Int) {
        val ic = currentInputConnection ?: return
        val chosen = suggestions().getOrNull(index) ?: return
        ic.commitText(chosen, 1)
        composing.clear()
        refreshSuggestions()
    }

    private fun suggestions(): List<String> {
        if (isPasswordField() || !getSharedPreferences("nova", Context.MODE_PRIVATE).getBoolean("suggestions", true)) return listOf("", "", "")
        val q = composing.toString().lowercase()
        val words = if (language == "ru") RU else EN
        if (q.isBlank()) {
            val before = currentInputConnection?.getTextBeforeCursor(24, 0)?.toString().orEmpty().trimEnd().substringAfterLast(' ').lowercase()
            val next = if (language == "ru") NEXT_RU[before] else NEXT_EN[before]
            return next ?: listOf("", "", "")
        }
        val candidates = words.filter { it.startsWith(q) && it != q }.sortedBy { it.length }.take(3)
        return candidates.ifEmpty { listOf("", "", "") }
    }

    private fun refreshSuggestions() { keyboard?.setSuggestions(suggestions()) }

    private fun loadClipboard() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboardText = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.take(1000).orEmpty()
        keyboard?.setClipboardPreview(clipboardText)
    }

    companion object {
        @Volatile var currentLanguage = "ru"
        private var language = "ru"
        private val RU = listOf("привет","приветик","приветствую","пока","пожалуйста","спасибо","сегодня","завтра","сейчас","хорошо","хочу","можно","будет","меня","тебя","только","почему","потому","клавиатура","работает","магия","междумирец","лололошка","давай","делать","готово","мир","дела","как","что","это","всё","очень","красиво","добрый","день","ночь","люблю","время","дом","просто","может","если","тогда","никогда","всегда","потому что")
        private val EN = listOf("hello","help","have","how","here","there","thanks","please","good","great","keyboard","world","would","what","when","where","work","working","wonderful","welcome","because","beautiful","today","tomorrow","everything","really","maybe","always","never")
        private val NEXT_RU = mapOf("как" to listOf("дела?","ты","тебя"),"добрый" to listOf("день!","вечер!","утро!"),"спасибо" to listOf("большое","тебе","за"),"я" to listOf("хочу","думаю","не"),"это" to listOf("очень","просто","не"),"привет" to listOf("!","как","тебе"))
        private val NEXT_EN = mapOf("how" to listOf("are","is","do"),"good" to listOf("morning","to","job"),"thank" to listOf("you","you!","you so much"),"i" to listOf("am","have","want"),"hello" to listOf("!","there","how"))
        @Volatile private var pendingVoiceConnection: InputConnection? = null
        fun insertVoiceText(text: String) { pendingVoiceConnection?.commitText(text, 1); pendingVoiceConnection = null }
    }
}
