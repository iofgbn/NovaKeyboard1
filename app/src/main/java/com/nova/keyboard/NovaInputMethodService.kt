package com.nova.keyboard

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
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
    private var panel = "keys"
    private val composing = StringBuilder()

    override fun onCreateInputView(): View {
        language = getSharedPreferences("nova", Context.MODE_PRIVATE).getString("language", currentLanguage) ?: currentLanguage
        currentLanguage = language
        keyboard = NovaKeyboardView(this).also {
            it.listener = ::onKey
            it.setLanguage(language)
            it.setPanel(panel)
            it.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        return keyboard!!
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        composing.clear()
        language = getSharedPreferences("nova", Context.MODE_PRIVATE).getString("language", currentLanguage) ?: currentLanguage
        currentLanguage = language
        caps = false
        panel = "keys"
        keyboard?.setLanguage(language)
        keyboard?.setCaps(false)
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
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(14, 45))
            else @Suppress("DEPRECATION") v.vibrate(14)
        } catch (_: Exception) {}
        if (prefs.getBoolean("sound", false)) try {
            (getSystemService(AUDIO_SERVICE) as AudioManager).playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
        } catch (_: Exception) {}

        if (panel == "emoji" && key != "BACK") {
            ic.commitText(key, 1)
            panel = "keys"
            keyboard?.setPanel(panel)
            refreshSuggestions()
            return
        }

        when (key) {
            "SHIFT" -> { caps = !caps; keyboard?.setCaps(caps) }
            "LANG" -> {
                language = if (language == "ru") "en" else "ru"
                currentLanguage = language
                prefs.edit().putString("language", language).apply()
                keyboard?.setLanguage(language)
                refreshSuggestions()
            }
            "SPACE" -> {
                if (composing.isNotEmpty()) {
                    val raw = composing.toString()
                    ic.commitText(correctWord(raw) + " ", 1)
                    composing.clear()
                } else ic.commitText(" ", 1)
                caps = false
                keyboard?.setCaps(false)
                refreshSuggestions()
            }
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
                if (action != 0 && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
                    ic.performEditorAction(action)
                } else {
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
                }
            }
            "SETTINGS" -> {
                finishComposing(ic)
                startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "VOICE" -> {
                finishComposing(ic)
                pendingVoiceConnection = ic
                startActivity(Intent(this, VoiceInputActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "CLIP" -> {
                panel = if (panel == "clip") "keys" else "clip"
                keyboard?.setPanel(panel)
                if (panel == "clip") loadClipboard()
            }
            "EMOJI" -> {
                panel = if (panel == "emoji") "keys" else "emoji"
                keyboard?.setPanel(panel)
            }
            "BACK" -> { panel = "keys"; keyboard?.setPanel(panel) }
            "SYMBOLS", "LETTERS" -> { refreshSuggestions() }
            "CLIP0" -> {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                val item = cm.primaryClip?.getItemAt(0)?.coerceToText(this)
                if (item != null) ic.commitText(item, 1)
                panel = "keys"
                keyboard?.setPanel(panel)
            }
            "ACCEPT" -> {
                finishComposing(ic)
                caps = false
                keyboard?.setCaps(false)
                refreshSuggestions()
            }
            "SUG0", "SUG1", "SUG2" -> chooseSuggestion(key.last().digitToInt())
            else -> {
                if (key.length == 1) {
                    val char = if (caps && key[0].isLetter()) key.uppercase() else key
                    if (isPasswordField()) {
                        ic.commitText(char, 1)
                    } else if (char[0].isLetter()) {
                        composing.append(char)
                        ic.setComposingText(composing, 1)
                        refreshSuggestions()
                    } else {
                        finishComposing(ic)
                        ic.commitText(char, 1)
                        refreshSuggestions()
                    }
                    if (caps) { caps = false; keyboard?.setCaps(false) }
                }
            }
        }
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
        val map = if (language == "ru") mapOf(
            "превет" to "привет", "спосибо" to "спасибо", "пажалуйста" to "пожалуйста",
            "севодня" to "сегодня", "щас" to "сейчас"
        ) else mapOf("teh" to "the", "thier" to "their", "adn" to "and", "recieve" to "receive", "wierd" to "weird")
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
        if (isPasswordField() || !getSharedPreferences("nova", Context.MODE_PRIVATE).getBoolean("suggestions", true)) return emptyList()
        val q = composing.toString().lowercase()
        if (q.isBlank()) return emptyList()
        val words = if (language == "ru") RU else EN
        return words.filter { it.startsWith(q) && it != q }.sortedBy { it.length }.take(3)
    }

    private fun refreshSuggestions() { keyboard?.setSuggestions(suggestions()) }

    private fun loadClipboard() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val preview = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.take(1000).orEmpty()
        keyboard?.setClipboardPreview(preview)
    }

    companion object {
        @Volatile var currentLanguage = "ru"
        private var language = "ru"
        private val RU = listOf("привет","приветик","приветствую","пока","пожалуйста","спасибо","сегодня","завтра","сейчас","хорошо","хочу","можно","будет","меня","тебя","только","почему","потому","клавиатура","работает","магия","междумирец","лололошка","давай","делать","готово")
        private val EN = listOf("hello","help","have","how","here","there","thanks","please","good","great","keyboard","world","would","what","when","where","work","working","wonderful","welcome")
        @Volatile private var pendingVoiceConnection: InputConnection? = null
        fun insertVoiceText(text: String) { pendingVoiceConnection?.commitText(text, 1); pendingVoiceConnection = null }
    }
}
