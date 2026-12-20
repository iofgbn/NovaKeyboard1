package com.nova.keyboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.*

class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs=getSharedPreferences("nova",Context.MODE_PRIVATE)
        val root=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(22,28,22,28)
            setBackgroundColor(Color.rgb(9,8,27))
        }
        root.addView(TextView(this).apply {
            text="NOVA KEYBOARD"
            textSize=25f
            setTextColor(Color.rgb(225,205,255))
            gravity=Gravity.CENTER
            setPadding(0,0,0,6)
        })
        root.addView(TextView(this).apply {
            text="Междумирец Edition · настройки"
            textSize=14f
            setTextColor(Color.rgb(134,191,255))
            gravity=Gravity.CENTER
            setPadding(0,0,0,22)
        })
        fun section(name:String) {
            root.addView(TextView(this).apply {
                text=name.uppercase()
                textSize=12f
                setTextColor(Color.rgb(169,132,255))
                setPadding(0,18,0,6)
            })
        }
        fun toggle(label:String,key:String,default:Boolean) {
            root.addView(Switch(this).apply {
                text=label
                textSize=16f
                setTextColor(Color.WHITE)
                isChecked=prefs.getBoolean(key,default)
                setPadding(0,9,0,9)
                setOnCheckedChangeListener { _,v -> prefs.edit().putBoolean(key,v).apply() }
            })
        }
        section("Ввод текста")
        toggle("Автоматическое исправление опечаток","autocorrect",true)
        toggle("Подсказки и варианты слов","suggestions",true)
        section("Отклик клавиш")
        toggle("Вибрация при нажатии","vibration",true)
        toggle("Звук клавиш","sound",false)
        section("Внешний вид")
        toggle("Усиленное неоновое свечение","brightNeon",true)
        root.addView(TextView(this).apply {
            text="Русский и English. Долгое нажатие на пробел меняет язык. Кнопка с кругом открывает эмодзи. GIF открывает поиск Tenor. Ввод голоса зависит от системной службы распознавания речи."
            setTextColor(Color.LTGRAY)
            textSize=13f
            setPadding(0,22,0,18)
        })
        root.addView(Button(this).apply {
            text="Выбрать Nova Keyboard"
            setOnClickListener { startActivity(Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        })
        root.addView(Button(this).apply {
            text="Переключиться на Nova Keyboard"
            setOnClickListener {
                val imm=getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                imm.showInputMethodPicker()
            }
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }
}
