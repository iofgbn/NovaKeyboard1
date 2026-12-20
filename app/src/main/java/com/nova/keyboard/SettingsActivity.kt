package com.nova.keyboard

import android.app.Activity
import android.os.Bundle
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.*

class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("nova", Context.MODE_PRIVATE)
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(24,28,24,24); setBackgroundColor(Color.rgb(12,10,31)) }
        val title = TextView(this).apply { text="NOVA KEYBOARD"; textSize=24f; setTextColor(Color.WHITE); gravity=Gravity.CENTER; setPadding(0,0,0,20) }
        root.addView(title)
        val subtitle = TextView(this).apply { text="Междумирец Edition · Настройки"; textSize=15f; setTextColor(Color.rgb(190,174,255)); gravity=Gravity.CENTER; setPadding(0,0,0,24) }
        root.addView(subtitle)
        fun toggle(label:String,key:String,default:Boolean) {
            val s=Switch(this).apply { text=label; textSize=16f; setTextColor(Color.WHITE); isChecked=prefs.getBoolean(key,default); setPadding(0,14,0,14); setOnCheckedChangeListener { _,v -> prefs.edit().putBoolean(key,v).apply() } }
            root.addView(s)
        }
        toggle("Вибрация клавиш","vibration",true)
        toggle("Звук клавиш","sound",false)
        toggle("Показывать подсказки","suggestions",true)
        toggle("Тёмная магическая тема","dark",true)
        val info=TextView(this).apply { text="Языки: русский и English. Переключение — кнопкой 🌐. Долгое нажатие на пробел меняет язык. Голосовой ввод использует системное распознавание речи."; setTextColor(Color.LTGRAY); textSize=14f; setPadding(0,28,0,20) }
        root.addView(info)
        val enable=Button(this).apply { text="Выбрать клавиатуру"; setOnClickListener { startActivity(android.content.Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)) } }
        root.addView(enable)
        val pick=Button(this).apply { text="Включить Nova Keyboard"; setOnClickListener { val imm=getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager; imm.showInputMethodPicker() } }
        root.addView(pick)
        setContentView(ScrollView(this).apply { addView(root) })
    }
}
