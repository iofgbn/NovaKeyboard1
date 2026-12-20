package com.nova.keyboard

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

class NovaKeyboardView(context: Context) : View(context) {
    var listener: ((String) -> Unit)? = null
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val tx=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.WHITE; textAlign=Paint.Align.CENTER; typeface=Typeface.create("sans-serif",Typeface.NORMAL) }
    private val rune=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=0x99D7C2FF.toInt(); textAlign=Paint.Align.CENTER; typeface=Typeface.create("serif",Typeface.BOLD) }
    private data class Key(val rect:RectF,val label:String,val action:String)
    private val keys=mutableListOf<Key>()
    private var lang="ru"; private var caps=false; private var capsLock=false; private var symbols=false; private var panel="keys"
    private var suggestions=listOf("Привет!","Как дела?","Мир..."); private var clipboardText=""; private var pressed:Key?=null; private var downTime=0L
    private var wallpaper:Bitmap?=null
    private val emoji=listOf("😀","😂","🥰","😍","😎","😭","😡","🤔","👍","❤️","✨","🌙","⭐","🔥","💜","🦊","🐾","🌌","🎮","🪄","🦋","🌸","💫","🖤","😉","😴","🥳","🙏","👏","💯","💀","👀","🍀","🌈","⚡","☄️")
    private val stickers=listOf("💜✨","🌌💫","🪄⭐","🦊💜","☄️🌙","✨🖤","🔥⚡","🌠💜","🎮✨","🌟🌀","🪐💫","🦋🌙")
    private val nums=listOf("1","2","3","4","5","6","7","8","9","0")
    private val ru1=listOf("й","ц","у","к","е","н","г","ш","щ","з","х")
    private val ru2=listOf("ф","ы","в","а","п","р","о","л","д","ж","э")
    private val ru3=listOf("я","ч","с","м","и","т","ь","б","ю")
    private val en1=listOf("q","w","e","r","t","y","u","i","o","p")
    private val en2=listOf("a","s","d","f","g","h","j","k","l")
    private val en3=listOf("z","x","c","v","b","n","m")
    private val sym1=listOf("@","#","\$","%","&","-","+","(",")","/")
    private val sym2=listOf("=","*","\u0022","'",":",";","!","?","…","—")
    private val sym3=listOf("~","`","|","•","√","π","÷","×","§")

    init { isFocusable=true; isClickable=true; setLayerType(View.LAYER_TYPE_SOFTWARE,null); try { wallpaper=BitmapFactory.decodeResource(resources,R.drawable.interworlder_wallpaper) } catch (_:Exception) {} }
    private fun d(v:Float)=v*resources.displayMetrics.density
    fun setLanguage(v:String){lang=v;invalidate()}
    fun setSymbols(v:Boolean){symbols=v;invalidate()}
    fun setCaps(v:Boolean,locked:Boolean=false){caps=v;capsLock=locked;invalidate()}
    fun setPanel(v:String){panel=v;invalidate()}
    fun setSuggestions(v:List<String>){suggestions=v.take(3);invalidate()}
    fun setClipboardPreview(v:String){clipboardText=v;invalidate()}

    override fun onMeasure(wm:Int,hm:Int){
        val w=MeasureSpec.getSize(wm);val wanted=d(324f).toInt()
        val h=if(MeasureSpec.getMode(hm)==MeasureSpec.UNSPECIFIED)wanted else min(wanted,MeasureSpec.getSize(hm))
        setMeasuredDimension(w,h)
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c);val w=width.toFloat();val h=height.toFloat();if(w<=0||h<=0)return
        drawBackground(c,w,h);keys.clear()
        if(panel!="keys"){drawPanel(c,w,h);return}
        val compact=h<d(300f);val pad=d(5f);val gap=d(4f)
        val th=if(compact)d(32f) else d(38f);val sh=if(compact)d(32f) else d(39f);val nh=if(compact)d(34f) else d(37f)
        val kh=if(compact)d(40f) else d(47f);val bh=if(compact)d(44f) else d(48f)
        var y=d(3f)
        drawToolbar(c,w,y,th,pad,gap);y+=th+d(2f)
        drawSuggestions(c,w,y,sh,pad);y+=sh+gap
        drawRow(c,w,y,nh,nums,pad,gap);y+=nh+gap
        val r1=if(symbols)sym1 else if(lang=="ru")ru1 else en1
        val r2=if(symbols)sym2 else if(lang=="ru")ru2 else en2
        val r3=if(symbols)sym3 else if(lang=="ru")ru3 else en3
        drawRow(c,w,y,kh,r1,pad,gap);y+=kh+gap
        drawRow(c,w,y,kh,r2,pad,gap);y+=kh+gap
        drawWeighted(c,w,y,kh,listOf("SHIFT")+r3+listOf("DELETE"),pad,gap);y+=kh+gap
        drawBottom(c,w,y,max(d(36f),min(bh,h-y-d(3f))),pad,gap)
    }
    private fun drawBackground(c:Canvas,w:Float,h:Float){
        p.shader=LinearGradient(0f,0f,w,h,intArrayOf(0xFF08091E.toInt(),0xFF17103B.toInt(),0xFF07091C.toInt()),null,Shader.TileMode.CLAMP);c.drawRect(0f,0f,w,h,p);p.shader=null
        wallpaper?.let{b->
            val sr=b.width.toFloat()/b.height;val dr=w/h
            val src=if(sr>dr){val sw=(b.height*dr).toInt();Rect((b.width-sw)/2,0,(b.width+sw)/2,b.height)}else{val sh=(b.width/dr).toInt();Rect(0,(b.height-sh)/2,b.width,(b.height+sh)/2)}
            p.alpha=230;c.drawBitmap(b,src,RectF(0f,0f,w,h),p);p.alpha=255
        }
        p.shader=LinearGradient(0f,0f,0f,h,0x44100A2F,0x9920205C.toInt(),Shader.TileMode.CLAMP);c.drawRect(0f,0f,w,h,p);p.shader=null
        p.color=if(context.getSharedPreferences("nova",Context.MODE_PRIVATE).getBoolean("brightNeon",true))0x559D7DFF else 0x229D7DFF;p.style=Paint.Style.STROKE;p.strokeWidth=d(1f)
        for(i in 0..2)c.drawCircle(w*.52f,h*.43f,d(74f+i*16f),p)
        p.style=Paint.Style.FILL
    }
    private fun drawToolbar(c:Canvas,w:Float,y:Float,h:Float,pad:Float,gap:Float){
        val items=listOf("▦" to "MENU","☺" to "EMOJI","▣" to "STICKER","GIF" to "GIF","▤" to "CLIP","⚙" to "SETTINGS","◉" to "THEME","⌄" to "HIDE")
        val cw=(w-pad*2-gap*(items.size-1))/items.size
        items.forEachIndexed{i,it->val r=RectF(pad+i*(cw+gap),y,pad+i*(cw+gap)+cw,y+h);glass(c,r,true)
            tx.color=0xFFE7D6FF.toInt();tx.textSize=d(if(it.first=="GIF")11f else 18f);c.drawText(it.first,r.centerX(),r.centerY()-(tx.ascent()+tx.descent())/2,tx);keys.add(Key(r,it.first,it.second))}
    }
    private fun drawSuggestions(c:Canvas,w:Float,y:Float,h:Float,pad:Float){
        val gap=d(2f);val cw=(w-pad*2-gap*2)/3f
        repeat(3){i->val r=RectF(pad+i*(cw+gap),y,pad+i*(cw+gap)+cw,y+h);p.color=0x663B2B78;c.drawRoundRect(r,d(7f),d(7f),p)
            if(i>0){p.color=0x887D69C8.toInt();p.strokeWidth=d(.7f);c.drawLine(r.left,y+d(5f),r.left,y+h-d(5f),p)}
            tx.color=0xFFF0E7FF.toInt();tx.textSize=d(14f);val word=suggestions.getOrElse(i){""};c.drawText(word,r.centerX(),r.centerY()-(tx.ascent()+tx.descent())/2,tx);keys.add(Key(r,word,"SUG$i"))}
        rune.textSize=d(12f);c.drawText("✦",d(12f),y+h/2+d(4f),rune);c.drawText("✧",w-d(12f),y+h/2+d(4f),rune)
    }
    private fun drawRow(c:Canvas,w:Float,y:Float,h:Float,labels:List<String>,pad:Float,gap:Float){
        val cw=(w-pad*2-gap*(labels.size-1))/labels.size
        labels.forEachIndexed{i,s->val r=RectF(pad+i*(cw+gap),y,pad+i*(cw+gap)+cw,y+h);letter(c,r,s);keys.add(Key(r,s,s))}
    }
    private fun drawWeighted(c:Canvas,w:Float,y:Float,h:Float,labels:List<String>,pad:Float,gap:Float){
        val weights=labels.map{if(it=="SHIFT"||it=="DELETE")1.42f else 1f};val available=w-pad*2-gap*(labels.size-1);val total=weights.sum();var x=pad
        labels.forEachIndexed{i,s->val ww=available*weights[i]/total;val r=RectF(x,y,x+ww,y+h);letter(c,r,s);keys.add(Key(r,s,when(s){"SHIFT"->"SHIFT";"DELETE"->"DELETE";else->s}));x+=ww+gap}
    }
    private fun drawBottom(c:Canvas,w:Float,y:Float,h:Float,pad:Float,gap:Float){
        val labels=listOf(if(symbols)"ABC" else "?123",",","PORTAL","SPACE",".","VOICE","ENTER")
        val weights=labels.map{when(it){"SPACE"->3.65f;"?123","ENTER"->1.35f;"PORTAL","VOICE"->.92f;else->.72f}}
        val available=w-pad*2-gap*(labels.size-1);val total=weights.sum();var x=pad
        labels.forEachIndexed{i,s->val ww=available*weights[i]/total;val r=RectF(x,y,x+ww,y+h);glass(c,r,true)
            val shown=when(s){"PORTAL"->"◉";"VOICE"->"♩";"ENTER"->"↵";"SPACE"->"✦  "+(if(lang=="ru")"Русский" else "English")+"  ✦";else->s}
            tx.color=0xFFF1E8FF.toInt();tx.textSize=d(when(s){"SPACE"->12f;"?123"->13f;"ENTER","VOICE","PORTAL"->20f;else->18f})
            c.drawText(shown,r.centerX(),r.centerY()-(tx.ascent()+tx.descent())/2,tx)
            keys.add(Key(r,s,when(s){"PORTAL"->"EMOJI";"ABC"->"ABC";else->s}));x+=ww+gap}
    }
    private fun letter(c:Canvas,r:RectF,s:String){
        glass(c,r,s=="SHIFT"||s=="DELETE")
        val shown=when(s){"SHIFT"->"⇧";"DELETE"->"⌫";else->if(caps&&s.length==1&&s[0].isLetter())s.uppercase() else s}
        tx.color=0xFFFFFBFF.toInt();tx.textSize=d(when(s){"SHIFT","DELETE"->22f;else->20f});tx.setShadowLayer(d(4f),0f,0f,0xCC9C70FF.toInt())
        c.drawText(shown,r.centerX(),r.centerY()-(tx.ascent()+tx.descent())/2,tx);tx.clearShadowLayer()
        rune.textSize=d(7f);rune.color=0x669FBAFF;c.drawText("✧",r.right-d(7f),r.top+d(10f),rune)
    }
    private fun glass(c:Canvas,r:RectF,emphasis:Boolean){
        val glow=context.getSharedPreferences("nova",Context.MODE_PRIVATE).getBoolean("brightNeon",true)
        p.setShadowLayer(d(if(glow)if(emphasis)7f else 4f else 1f),0f,d(1f),if(glow)0xBB6F48FF.toInt() else 0x556F48FF.toInt())
        p.shader=LinearGradient(r.left,r.top,r.right,r.bottom,if(emphasis)intArrayOf(0xDD24165A.toInt(),0xE70D1748.toInt(),0xDD26145A.toInt()) else intArrayOf(0xCC111A4B.toInt(),0xD91B164D.toInt(),0xCC0C1C4B.toInt()),null,Shader.TileMode.CLAMP)
        c.drawRoundRect(r,d(10f),d(10f),p);p.clearShadowLayer();p.shader=null;p.style=Paint.Style.STROKE;p.strokeWidth=d(if(glow)1.3f else .7f)
        p.shader=LinearGradient(r.left,r.top,r.right,r.bottom,0xFF72D7FF.toInt(),0xFFB36BFF.toInt(),Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(r.left+d(.5f),r.top+d(.5f),r.right-d(.5f),r.bottom-d(.5f)),d(10f),d(10f),p)
        p.shader=null;p.style=Paint.Style.FILL;p.color=0x337BD7FF;c.drawRoundRect(r.left+d(2f),r.top+d(2f),r.right-d(2f),r.top+d(3f),d(2f),d(2f),p)
    }
    private fun drawPanel(c:Canvas,w:Float,h:Float){
        val title=when(panel){"emoji"->"ЭМОДЗИ";"stickers"->"СТИКЕРЫ";"gif"->"GIF";"clip"->"БУФЕР ОБМЕНА";"menu"->"ИНСТРУМЕНТЫ";else->"СИМВОЛЫ"}
        tx.color=0xFFF0E4FF.toInt();tx.textSize=d(16f);c.drawText(title,w/2,d(26f),tx)
        val back=RectF(w-d(48f),d(2f),w-d(4f),d(39f));glass(c,back,true);tx.textSize=d(24f);c.drawText("‹",back.centerX(),back.centerY()-(tx.ascent()+tx.descent())/2,tx);keys.add(Key(back,"‹","BACK"))
        if(panel=="emoji"||panel=="stickers"){
            val data=if(panel=="emoji")emoji else stickers;val cols=8;val top=d(48f);val cw=w/cols;val rows=(data.size+cols-1)/cols;val ch=(h-top-d(8f))/rows
            data.forEachIndexed{i,s->val r=RectF(i%cols*cw+d(2f),top+(i/cols)*ch+d(2f),(i%cols+1)*cw-d(2f),top+(i/cols+1)*ch-d(2f));glass(c,r,false);tx.textSize=d(22f);c.drawText(s,r.centerX(),r.centerY()-(tx.ascent()+tx.descent())/2,tx);keys.add(Key(r,s,if(panel=="emoji")"EMOJI:$s" else "STICKER:$s"))}
        }else if(panel=="clip"){
            tx.textSize=d(14f);val value=if(clipboardText.isBlank())"Буфер обмена пуст" else clipboardText.take(180)
            value.chunked(38).take(4).forEachIndexed{i,s->c.drawText(s,w/2,d(78f+i*23f),tx)}
            val r=RectF(d(18f),d(175f),w-d(18f),d(226f));glass(c,r,true);tx.textSize=d(15f);c.drawText("ВСТАВИТЬ",r.centerX(),r.centerY()-(tx.ascent()+tx.descent())/2,tx);keys.add(Key(r,"ВСТАВИТЬ","CLIP0"))
        }else if(panel=="gif"){
            tx.textSize=d(14f);c.drawText("Поиск GIF откроется в браузере",w/2,d(105f),tx)
            val r=RectF(d(18f),d(140f),w-d(18f),d(194f));glass(c,r,true);tx.textSize=d(15f);c.drawText("ОТКРЫТЬ ПОИСК GIF",r.centerX(),r.centerY()-(tx.ascent()+tx.descent())/2,tx);keys.add(Key(r,"GIF","OPEN_GIF"))
        }else{
            val items=listOf("Голосовой ввод" to "VOICE","Буфер обмена" to "CLIP","Эмодзи" to "EMOJI","Символы" to "SYMBOLS","Настройки" to "SETTINGS","Сменить язык" to "LANG")
            val top=d(48f);val ch=min(d(38f),(h-top-d(8f)-d(5f)*5)/6f);items.forEachIndexed{i,it->val r=RectF(d(10f),top+i*(ch+d(5f)),w-d(10f),top+i*(ch+d(5f))+ch);glass(c,r,false);tx.textSize=d(15f);c.drawText(it.first,r.centerX(),r.centerY()-(tx.ascent()+tx.descent())/2,tx);keys.add(Key(r,it.first,it.second))}
        }
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{pressed=keys.lastOrNull{it.rect.contains(e.x,e.y)};downTime=e.eventTime;return true}
            MotionEvent.ACTION_UP->{val k=pressed;pressed=null;if(k!=null&&k.rect.contains(e.x,e.y)){val long=e.eventTime-downTime>=420L;val a=if(long&&k.action=="SPACE")"LANG" else if(long&&k.action=="SHIFT")"CAPS_LOCK" else k.action;listener?.invoke(a)};invalidate();return true}
            MotionEvent.ACTION_CANCEL->{pressed=null;return true}
            MotionEvent.ACTION_MOVE->return true
        };return true
    }
}
