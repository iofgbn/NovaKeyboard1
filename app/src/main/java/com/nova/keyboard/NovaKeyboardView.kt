package com.nova.keyboard

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

class NovaKeyboardView(context:Context):View(context) {
    var listener:((String)->Unit)?=null
    private val bg=Paint(Paint.ANTI_ALIAS_FLAG)
    private val text=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.WHITE; textAlign=Paint.Align.CENTER; typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL) }
    private val rune=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.argb(35,190,155,255); textSize=26f; typeface=Typeface.create("serif",Typeface.BOLD) }
    private var lang="ru"; private var caps=false; private var panel="keys"; private var suggestions=listOf<String>(); private var clipboard=""
    private var keyRects= mutableListOf<Pair<RectF,String>>()
    private var downAt=0L
    private val radius=dp(9f)
    private val rowsRu=listOf(listOf("й","ц","у","к","е","н","г","ш","щ","з","х"),listOf("ф","ы","в","а","п","р","о","л","д","ж","э"),listOf("SHIFT","я","ч","с","м","и","т","ь","б","ю","DELETE"),listOf("123","EMOJI","LANG","CLIP","SPACE","VOICE","ENTER"))
    private val rowsEn=listOf(listOf("q","w","e","r","t","y","u","i","o","p"),listOf("a","s","d","f","g","h","j","k","l"),listOf("SHIFT","z","x","c","v","b","n","m","DELETE"),listOf("123","EMOJI","LANG","CLIP","SPACE","VOICE","ENTER"))
    private val rowsSym=listOf(listOf("1","2","3","4","5","6","7","8","9","0"),listOf("@","#","$","%","&","-","+","(",")","/"),listOf("=","*","\"","'",":",";","!","?","DELETE"),listOf("ABC","EMOJI","LANG","CLIP","SPACE","VOICE","ENTER"))
    private val emoji=listOf("😀","😂","🥰","😍","😎","😭","😡","🤔","👍","❤️","✨","🌙","⭐","🔥","💜","🦊","🐾","🌌")
    init { isFocusable=true; isClickable=true; setLayerType(View.LAYER_TYPE_SOFTWARE,null) }
    fun setLanguage(value:String){lang=value; invalidate()}
    fun setCaps(value:Boolean){caps=value; invalidate()}
    fun setPanel(value:String){panel=value; invalidate()}
    fun setSuggestions(value:List<String>){suggestions=value; invalidate()}
    fun setClipboardPreview(value:String){clipboard=value; invalidate()}
    private fun dp(v:Float)=v*resources.displayMetrics.density
    override fun onMeasure(w:Int,h:Int) { val width=MeasureSpec.getSize(w); val desired=dp(286f).toInt(); val mode=MeasureSpec.getMode(h); val maxH=MeasureSpec.getSize(h); val height=if(mode==MeasureSpec.UNSPECIFIED) desired else min(desired,maxH); setMeasuredDimension(width,height) }
    override fun onDraw(c:Canvas) {
        super.onDraw(c); val w=width.toFloat(); val h=height.toFloat()
        val dark=context.getSharedPreferences("nova",Context.MODE_PRIVATE).getBoolean("dark",true)
        val grad=LinearGradient(0f,0f,w,h, if(dark) intArrayOf(Color.rgb(10,9,29),Color.rgb(26,17,58),Color.rgb(13,13,39)) else intArrayOf(Color.rgb(220,215,244),Color.rgb(195,184,230),Color.rgb(230,225,247)),null,Shader.TileMode.CLAMP)
        bg.shader=grad; c.drawRect(0f,0f,w,h,bg); bg.shader=null
        rune.textSize=dp(24f); for(i in 0..7) { c.drawText(listOf("✧","ᚱ","◇","ᛟ","✦","ᚷ","⌘","☽")[i],w*(i+0.5f)/8f,dp(22f),rune) }
        keyRects.clear()
        if(panel=="emoji") { drawEmoji(c,w,h); return }
        if(panel=="clip") { drawClip(c,w,h); return }
        val pad=dp(4f); val top=dp(31f); val sugH=dp(35f)
        bg.color=Color.argb(55,145,111,220); c.drawRoundRect(pad,top,w-pad,top+sugH,dp(8f),dp(8f),bg)
        val sug=if(suggestions.isEmpty()) listOf("⚙","✦","☾") else suggestions
        val sw=w/sug.size
        sug.take(3).forEachIndexed { i,s ->
            text.textSize=dp(14f); text.color=Color.rgb(226,216,255); c.drawText(s,sw*(i+.5f),top+sugH*.65f,text)
            keyRects.add(RectF(sw*i,top,sw*(i+1),top+sugH) to if(suggestions.isEmpty()) "SETTINGS" else "SUG$i")
        }
        val rows=if(symbols) rowsSym else if(lang=="ru") rowsRu else rowsEn
        val areaTop=top+sugH+dp(5f); val bottom= h-dp(5f); val gap=dp(4f); val rowGap=dp(5f)
        val rowH=(bottom-areaTop-rowGap*(rows.size-1))/rows.size
        rows.forEachIndexed { ri,row ->
            val totalWeight=row.sumOf { weight(it).toDouble() }.toFloat()
            val avail=w-pad*2-gap*(row.size-1); var x=pad
            row.forEach { raw ->
                val key=if(raw.length==1 && raw !in listOf("123","ABC")) if(caps) raw.uppercase() else raw else raw
                val ww=avail*weight(raw)/totalWeight
                val rect=RectF(x,areaTop+ri*(rowH+rowGap),x+ww,areaTop+ri*(rowH+rowGap)+rowH)
                val special=raw in listOf("SHIFT","DELETE","SPACE","ENTER","LANG","CLIP","VOICE","EMOJI","123","ABC")
                bg.color=if(dark) when(raw) { "SPACE"->Color.rgb(68,51,111); "ENTER"->Color.rgb(108,75,180); "SHIFT","DELETE","LANG","CLIP","VOICE","EMOJI","123","ABC"->Color.rgb(48,39,79); else->Color.rgb(39,34,65) } else when(raw) { "SPACE"->Color.rgb(143,117,190); "ENTER"->Color.rgb(116,84,171); "SHIFT","DELETE","LANG","CLIP","VOICE","EMOJI","123","ABC"->Color.rgb(160,148,193); else->Color.rgb(245,242,252) }
                c.drawRoundRect(rect, radius,radius,bg)
                bg.color=Color.argb(75,205,177,255); bg.style=Paint.Style.STROKE; bg.strokeWidth=dp(0.7f); c.drawRoundRect(rect,radius,radius,bg); bg.style=Paint.Style.FILL
                val label=when(raw) { "SHIFT"->"⇧"; "DELETE"->"⌫"; "SPACE"->"Русский · English".let { if(lang=="ru") "Пробел" else "Space" }; "ENTER"->"↵"; "LANG"->"🌐"; "CLIP"->"▤"; "VOICE"->"🎙"; "EMOJI"->"☻"; "123"->"?123"; "ABC"->"ABC"; else->key }
                text.textSize=when(raw) { "SPACE"->dp(11f); "ENTER","SHIFT","DELETE"->dp(19f); else->dp(if(raw.length>1) 12f else 19f) }
                text.color=if(dark) { if(special) Color.rgb(224,211,255) else Color.WHITE } else Color.rgb(38,28,63)
                val cy=rect.centerY()-(text.ascent()+text.descent())/2
                c.drawText(label,rect.centerX(),cy,text)
                keyRects.add(rect to when(raw) { "123"->"SYMBOLS"; "ABC"->"LETTERS"; else->raw })
                x+=ww+gap
            }
        }
    }
    private var symbols=false
    private fun weight(k:String)=when(k) { "SHIFT","DELETE"->1.45f; "SPACE"->3.6f; "ENTER"->1.55f; "LANG","CLIP","VOICE","EMOJI","123","ABC"->1.15f; else->1f }
    private fun drawEmoji(c:Canvas,w:Float,h:Float) {
        drawPanelHeader(c,w,"Эмодзи")
        val cols=6; val cellW=w/cols; val cellH=dp(51f)
        emoji.forEachIndexed { i,e -> val x=(i%cols)*cellW; val y=dp(52f)+(i/cols)*cellH; bg.color=Color.rgb(42,34,69); c.drawRoundRect(x+dp(3f),y+dp(2f),x+cellW-dp(3f),y+cellH-dp(3f),dp(8f),dp(8f),bg); text.textSize=dp(25f); c.drawText(e,x+cellW/2,y+cellH*.68f,text); keyRects.add(RectF(x,y,x+cellW,y+cellH) to e) }
        keyRects.add(RectF(w-dp(70f),0f,w,dp(42f)) to "BACK")
    }
    private fun drawClip(c:Canvas,w:Float,h:Float) {
        drawPanelHeader(c,w,"Буфер обмена")
        text.textSize=dp(14f); text.color=Color.WHITE; val preview=if(clipboard.isBlank()) "Буфер обмена пуст" else clipboard.take(130)
        c.drawText(preview,w/2,dp(105f),text); bg.color=Color.rgb(62,48,100); c.drawRoundRect(dp(18f),dp(130f),w-dp(18f),dp(182f),dp(10f),dp(10f),bg); text.textSize=dp(16f); c.drawText("Вставить последний фрагмент",w/2,dp(162f),text); keyRects.add(RectF(dp(18f),dp(130f),w-dp(18f),dp(182f)) to "CLIP0"); keyRects.add(RectF(w-dp(70f),0f,w,dp(42f)) to "BACK")
    }
    private fun drawPanelHeader(c:Canvas,w:Float,label:String) { text.color=Color.rgb(226,216,255); text.textSize=dp(17f); c.drawText(label,w/2,dp(29f),text) }
    override fun onTouchEvent(e:MotionEvent):Boolean {
        if(e.action==MotionEvent.ACTION_DOWN) { downAt=e.eventTime; return true }
        if(e.action==MotionEvent.ACTION_UP) {
            val hit=keyRects.lastOrNull { it.first.contains(e.x,e.y) }?.second ?: return true
            val action=if(hit=="SPACE" && e.eventTime-downAt>=500L) "LANG" else hit
            when(action) { "SYMBOLS"->symbols=true; "LETTERS"->symbols=false; else->{} }
            listener?.invoke(when(action) { "SYMBOLS"->"REDRAW"; "LETTERS"->"REDRAW"; else->action })
            invalidate(); return true
        }
        return true
    }
}
