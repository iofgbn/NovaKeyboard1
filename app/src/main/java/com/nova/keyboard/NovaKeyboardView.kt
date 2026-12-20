package com.nova.keyboard

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

class NovaKeyboardView(context: Context) : View(context) {
    var listener: ((String)->Unit)? = null
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val t=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.WHITE; textAlign=Paint.Align.CENTER; typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL) }
    private val rune=Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign=Paint.Align.CENTER; typeface=Typeface.create("serif",Typeface.BOLD) }
    private data class Hit(val r:RectF,val action:String)
    private val hits= mutableListOf<Hit>()
    private var lang="ru"; private var caps=false; private var panel="keys"; private var symbols=false
    private var suggestions= emptyList<String>(); private var clipboard=""; private var downAt=0L
    private val ru1=listOf("й","ц","у","к","е","н","г","ш","щ","з","х")
    private val ru2=listOf("ф","ы","в","а","п","р","о","л","д","ж","э")
    private val ru3=listOf("я","ч","с","м","и","т","ь","б","ю")
    private val en1=listOf("q","w","e","r","t","y","u","i","o","p")
    private val en2=listOf("a","s","d","f","g","h","j","k","l")
    private val en3=listOf("z","x","c","v","b","n","m")
    private val sy1=listOf("1","2","3","4","5","6","7","8","9","0")
    private val sy2=listOf("@","#","$","%","&","-","+","(",")","/")
    private val sy3=listOf("=","*","\"","'",":",";","!","?")
    private val emojis=listOf("😀","😂","🥰","😍","😎","😭","😡","🤔","👍","❤️","✨","🌙","⭐","🔥","💜","🦊","🐾","🌌","🎮","🪄","🦋","🌸","💫","🖤")
    init { isFocusable=true; isClickable=true; setLayerType(View.LAYER_TYPE_SOFTWARE,null) }
    private fun d(v:Float)=v*resources.displayMetrics.density
    fun setLanguage(v:String){lang=v;invalidate()}
    fun setCaps(v:Boolean){caps=v;invalidate()}
    fun setPanel(v:String){panel=v;invalidate()}
    fun setSuggestions(v:List<String>){suggestions=v;invalidate()}
    fun setClipboardPreview(v:String){clipboard=v;invalidate()}

    override fun onMeasure(wm:Int,hm:Int) {
        val w=MeasureSpec.getSize(wm); val wanted=d(296f).toInt()
        val h=if(MeasureSpec.getMode(hm)==MeasureSpec.UNSPECIFIED) wanted else min(wanted,MeasureSpec.getSize(hm))
        setMeasuredDimension(w,h)
    }
    override fun onDraw(c:Canvas) {
        super.onDraw(c); val w=width.toFloat(); val h=height.toFloat(); if(w<=0||h<=0)return
        val dark=context.getSharedPreferences("nova",Context.MODE_PRIVATE).getBoolean("dark",true)
        drawBackdrop(c,w,h,dark); hits.clear()
        if(panel=="emoji"){drawEmoji(c,w,h,dark);return}
        if(panel=="clip"){drawClip(c,w,h,dark);return}
        toolbar(c,w,dark); suggestionBar(c,w,dark)
        val rows=if(symbols) listOf(sy1,sy2,sy3) else if(lang=="ru") listOf(ru1,ru2,ru3) else listOf(en1,en2,en3)
        val top=d(72f); val gap=d(5f); val bottom=h-d(5f); val rh=(bottom-top-gap*3)/4f
        rows.forEachIndexed { i,row ->
            val keys=if(i==2) listOf("SHIFT")+row+listOf("DELETE") else row
            drawRow(c,w,top+i*(rh+gap),rh,keys,dark)
        }
        drawRow(c,w,top+3*(rh+gap),rh,if(symbols) listOf("ABC",",","SPACE",".","ENTER") else listOf("?123",",","SPACE",".","ENTER"),dark)
    }
    private fun drawBackdrop(c:Canvas,w:Float,h:Float,dark:Boolean){
        p.shader=LinearGradient(0f,0f,w,h,if(dark) intArrayOf(Color.rgb(7,7,24),Color.rgb(31,15,65),Color.rgb(9,12,35)) else intArrayOf(Color.rgb(224,217,246),Color.rgb(190,174,226),Color.rgb(235,229,249)),null,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,w,h,p);p.shader=null
        val cx=w*.52f;val cy=h*.51f
        p.style=Paint.Style.STROKE;p.strokeWidth=d(1f);p.color=Color.argb(if(dark)75 else 45,174,133,255)
        for(i in 0..4)c.drawCircle(cx,cy,d(32f+i*13f),p)
        for(i in 0 until 16){val a=Math.toRadians(i*22.5);c.drawLine(cx+cos(a).toFloat()*d(30f),cy+sin(a).toFloat()*d(30f),cx+cos(a).toFloat()*d(91f),cy+sin(a).toFloat()*d(91f),p)}
        p.style=Paint.Style.FILL
        val ox=w*.81f;val oy=h*.40f
        p.shader=RadialGradient(ox,oy,d(45f),intArrayOf(Color.argb(230,225,205,255),Color.argb(175,125,66,235),Color.TRANSPARENT),null,Shader.TileMode.CLAMP)
        c.drawCircle(ox,oy,d(45f),p);p.shader=null
        // Subtle white-haired traveller silhouette and a raised hand holding the void orb.
        p.color=Color.argb(if(dark)105 else 55,222,215,248)
        val hx=w*.17f;val hy=h*.36f
        c.drawOval(hx-d(12f),hy-d(18f),hx+d(12f),hy+d(17f),p)
        val hair=Path().apply{moveTo(hx-d(12f),hy-d(12f));quadTo(hx-d(28f),hy+d(15f),hx-d(18f),hy+d(57f));quadTo(hx-d(4f),hy+d(33f),hx+d(2f),hy+d(12f));quadTo(hx+d(14f),hy+d(46f),hx+d(21f),hy+d(52f));quadTo(hx+d(27f),hy, hx+d(11f),hy-d(18f));close()}
        c.drawPath(hair,p);c.drawRoundRect(hx-d(25f),hy+d(18f),hx+d(25f),h+d(12f),d(18f),d(18f),p)
        p.color=Color.argb(if(dark)85 else 50,170,123,245);p.strokeWidth=d(4f);p.style=Paint.Style.STROKE
        c.drawLine(hx+d(16f),hy+d(32f),ox-d(25f),oy+d(15f),p);p.style=Paint.Style.FILL
        rune.textSize=d(18f);rune.color=Color.argb(if(dark)100 else 55,213,183,255)
        listOf("ᚱ","✧","ᛟ","◇","ᚷ","☽","✦","ᚨ","⌘","ᛞ").forEachIndexed{i,s->c.drawText(s,w*(i+.5f)/10f,d(18f+(i%2)*5f),rune)}
    }
    private fun toolbar(c:Canvas,w:Float,dark:Boolean){
        val items=listOf("⚙" to "SETTINGS","▤" to "CLIP","☻" to "EMOJI","◉" to "VOICE","🌐" to "LANG")
        val pad=d(5f);val gap=d(5f);val y=d(4f);val h=d(29f);val cw=(w-pad*2-gap*4)/5
        items.forEachIndexed{i,item->val r=RectF(pad+i*(cw+gap),y,pad+i*(cw+gap)+cw,y+h)
            p.color=if(dark)Color.argb(220,39,29,68) else Color.argb(220,240,235,250);c.drawRoundRect(r,d(9f),d(9f),p)
            p.color=Color.argb(150,190,151,255);p.style=Paint.Style.STROKE;p.strokeWidth=d(.8f);c.drawRoundRect(r,d(9f),d(9f),p);p.style=Paint.Style.FILL
            t.color=if(dark)Color.rgb(239,226,255) else Color.rgb(58,39,89);t.textSize=d(16f);c.drawText(item.first,r.centerX(),r.centerY()-(t.ascent()+t.descent())/2,t)
            hits.add(Hit(r,item.second))
        }
    }
    private fun suggestionBar(c:Canvas,w:Float,dark:Boolean){
        val words=if(suggestions.isEmpty()) listOf("✧","Междумирец","✦") else suggestions.take(3)
        val pad=d(5f);val gap=d(4f);val y=d(37f);val h=d(29f);val cw=(w-pad*2-gap*2)/3
        words.forEachIndexed{i,s->val r=RectF(pad+i*(cw+gap),y,pad+i*(cw+gap)+cw,y+h)
            p.color=if(dark)Color.argb(140,59,43,95) else Color.argb(175,232,224,247);c.drawRoundRect(r,d(8f),d(8f),p)
            t.color=if(dark)Color.rgb(226,211,255) else Color.rgb(66,47,98);t.textSize=d(if(s.length>10)11f else 13f);c.drawText(s,r.centerX(),r.centerY()-(t.ascent()+t.descent())/2,t)
            if(suggestions.isNotEmpty())hits.add(Hit(r,"SUG$i"))
        }
    }
    private fun weight(k:String)=when(k){"SHIFT","DELETE"->1.45f;"SPACE"->4.1f;"ENTER"->1.5f;"?123","ABC"->1.55f;"," ,"."->.85f;else->1f}
    private fun drawRow(c:Canvas,w:Float,y:Float,h:Float,keys:List<String>,dark:Boolean){
        val side=d(4f);val gap=d(4f);val total=keys.sumOf{weight(it).toDouble()}.toFloat();val available=w-side*2-gap*(keys.size-1);var x=side
        keys.forEach{raw->val ww=available*weight(raw)/total;val r=RectF(x,y,x+ww,y+h)
            p.color=when(raw){"ENTER"->if(dark)Color.rgb(112,75,181)else Color.rgb(126,91,178);"SPACE"->if(dark)Color.rgb(69,50,112)else Color.rgb(157,133,195);"SHIFT","DELETE","?123","ABC"->if(dark)Color.rgb(48,37,78)else Color.rgb(180,166,207);else->if(dark)Color.argb(235,35,29,58)else Color.argb(240,248,245,253)}
            c.drawRoundRect(r,d(8f),d(8f),p);p.color=if(dark)Color.argb(170,190,151,255)else Color.argb(175,119,89,160);p.style=Paint.Style.STROKE;p.strokeWidth=d(.75f);c.drawRoundRect(r,d(8f),d(8f),p);p.style=Paint.Style.FILL
            val shown=when(raw){"SHIFT"->"⇧";"DELETE"->"⌫";"SPACE"->if(lang=="ru")"Русский" else "English";"ENTER"->"↵";else->if(caps&&raw.length==1&&raw[0].isLetter())raw.uppercase() else raw}
            t.color=if(dark)Color.rgb(249,244,255)else Color.rgb(39,28,62);t.textSize=d(when(raw){"SPACE"->12f;"SHIFT","DELETE","ENTER"->19f;"?123","ABC"->13f;else->20f})
            c.drawText(shown,r.centerX(),r.centerY()-(t.ascent()+t.descent())/2,t)
            hits.add(Hit(r,when(raw){"?123"->"SYMBOLS";"ABC"->"LETTERS";else->raw}));x+=ww+gap
        }
    }
    private fun header(c:Canvas,w:Float,title:String,dark:Boolean){t.color=if(dark)Color.rgb(231,216,255)else Color.rgb(57,39,87);t.textSize=d(16f);c.drawText(title,w/2,d(28f),t);t.textSize=d(20f);c.drawText("‹",w-d(28f),d(29f),t)}
    private fun drawEmoji(c:Canvas,w:Float,h:Float,dark:Boolean){
        header(c,w,"ЭМОДЗИ И СИМВОЛЫ",dark);val cw=w/6;val top=d(46f);val ch=(h-top-d(7f))/4
        emojis.forEachIndexed{i,s->val r=RectF(i%6*cw+d(3f),top+(i/6)*ch+d(2f),(i%6+1)*cw-d(3f),top+(i/6+1)*ch-d(2f))
            p.color=if(dark)Color.argb(225,46,34,76)else Color.rgb(242,236,250);c.drawRoundRect(r,d(9f),d(9f),p);t.color=Color.WHITE;t.textSize=d(25f);c.drawText(s,r.centerX(),r.centerY()-(t.ascent()+t.descent())/2,t);hits.add(Hit(r,s))}
        hits.add(Hit(RectF(w-d(58f),0f,w,d(42f)),"BACK"))
    }
    private fun drawClip(c:Canvas,w:Float,h:Float,dark:Boolean){
        header(c,w,"БУФЕР ОБМЕНА",dark);val value=if(clipboard.isBlank())"Буфер обмена пуст" else clipboard.take(150)
        t.color=if(dark)Color.WHITE else Color.DKGRAY;t.textSize=d(14f);value.chunked(34).take(4).forEachIndexed{i,s->c.drawText(s,w/2,d(76f+i*22f),t)}
        val r=RectF(d(18f),d(170f),w-d(18f),d(224f));p.color=if(dark)Color.rgb(75,53,121)else Color.rgb(154,126,193);c.drawRoundRect(r,d(12f),d(12f),p)
        t.color=Color.WHITE;t.textSize=d(15f);c.drawText("ВСТАВИТЬ ТЕКСТ",r.centerX(),r.centerY()-(t.ascent()+t.descent())/2,t);hits.add(Hit(r,"CLIP0"));hits.add(Hit(RectF(w-d(58f),0f,w,d(42f)),"BACK"))
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        when(e.action){MotionEvent.ACTION_DOWN->{downAt=e.eventTime;return true}
            MotionEvent.ACTION_UP->{val hit=hits.lastOrNull{it.r.contains(e.x,e.y)}?.action?:return true
                val action=if(hit=="SPACE"&&e.eventTime-downAt>=450L)"LANG" else hit
                if(action=="SYMBOLS")symbols=true;if(action=="LETTERS")symbols=false
                listener?.invoke(action);invalidate();return true}
            MotionEvent.ACTION_CANCEL->return true}
        return true
    }
}
