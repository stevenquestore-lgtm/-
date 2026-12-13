package ru.newyear2027.game

import android.app.Activity
import android.os.Bundle
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.*

class CityGameActivity : Activity() {
    private lateinit var game: CitySurface
    private lateinit var hud: TextView
    private lateinit var action: TextView
    private var driving = false
    private var cash = 250
    private var missionStage = 0
    private var wanted = 0
    private var health = 100
    private var sideMissionStage = 0
    private val prefs by lazy { getSharedPreferences("last_district_save", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)

        cash = prefs.getInt("cash", 250)
        missionStage = prefs.getInt("missionStage", 0)
        wanted = prefs.getInt("wanted", 0)
        health = prefs.getInt("health", 100)
        sideMissionStage = prefs.getInt("sideMissionStage", 0)

        val root = FrameLayout(this)
        game = CitySurface(this)
        root.addView(game, FrameLayout.LayoutParams(-1, -1))

        hud = TextView(this).apply {
            text = "ВЛАДИМИР ЧЕПРАСОВ  •  $250\nГЛАВА 1: ВОЗВРАЩЕНИЕ\nПосле долгого отсутствия Владимир вернулся в старый район. Механик у автомастерской — единственный, кто может рассказать, что здесь произошло. Доберись до него."
            setTextColor(Color.WHITE); textSize = 14f; setPadding(22, 14, 22, 14)
            setBackgroundColor(0xAA101820.toInt())
        }
        root.addView(hud, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { setMargins(18, 18, 0, 0) })
        root.addView(MiniMapView(this), FrameLayout.LayoutParams(150, 150, Gravity.TOP or Gravity.END).apply { setMargins(0, 86, 22, 0) })

        val joystick = JoystickView(this) { x, y -> game.setMove(x, y) }
        root.addView(joystick, FrameLayout.LayoutParams(190, 190, Gravity.BOTTOM or Gravity.START).apply { setMargins(26, 0, 0, 22) })

        val run = makeButton("БЕГ", 68)
        root.addView(run, FrameLayout.LayoutParams(86, 62, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, 210, 26) })
        run.setOnTouchListener { _, e -> game.setRun(e.action != MotionEvent.ACTION_UP && e.action != MotionEvent.ACTION_CANCEL); true }

        action = makeButton("ДЕЙСТВИЕ", 66)
        root.addView(action, FrameLayout.LayoutParams(142, 66, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, 34, 30) })
        action.setOnClickListener { performAction() }

        val camera = makeButton("КАМЕРА", 52)
        root.addView(camera, FrameLayout.LayoutParams(112, 54, Gravity.TOP or Gravity.END).apply { setMargins(0, 20, 22, 0) })
        camera.setOnClickListener { game.toggleCamera() }

        val phone = makeButton("ТЕЛЕФОН", 52)
        root.addView(phone, FrameLayout.LayoutParams(112, 54, Gravity.TOP or Gravity.END).apply { setMargins(0, 84, 22, 0) })
        phone.setOnClickListener { showPhone() }

        val pause = makeButton("Ⅱ", 54)
        root.addView(pause, FrameLayout.LayoutParams(62, 54, Gravity.TOP or Gravity.END).apply { setMargins(0, 20, 146, 0) })
        pause.setOnClickListener { game.togglePause(); hud.text = if (game.paused) "ПАУЗА  •  нажми Ⅱ чтобы продолжить" else statusText() }

        setContentView(root)
        game.setMissionStage(missionStage)
        game.setWanted(wanted)
        game.setSideMissionStage(sideMissionStage)
        hud.text = statusText()
    }

    private fun makeButton(label: String, size: Int) = TextView(this).apply {
        text = label; textSize = 13f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
        setPadding(10, 8, 10, 8); background = android.graphics.drawable.GradientDrawable().apply {
            setColor(0xCC172633.toInt()); cornerRadius = 24f; setStroke(2, 0xFF72C9D4.toInt())
        }
    }

    private fun performAction() {
        if (game.nearWorkshop()) {
            if (health >= 100) hud.text = "АВТОСЕРВИС: Владимир полностью здоров."
            else if (cash >= 150) { cash -= 150; health = 100; saveProgress(); hud.text = "ЛЕЧЕНИЕ ЗАВЕРШЕНО  •  -$150" }
            else hud.text = "НЕДОСТАТОЧНО ДЕНЕГ. Лечение стоит $150."
            return
        }
        if (missionStage >= 4 && sideMissionStage == 0 && game.nearContact()) {
            sideMissionStage = 1; game.setSideMissionStage(1); saveProgress()
            hud.text = "СВЯЗНОЙ: «Передай конверт человеку у старого моста. Не задавай вопросов»."
            return
        }
        if (sideMissionStage == 1 && game.nearMessageDrop()) {
            sideMissionStage = 2; cash += 400; game.setSideMissionStage(2); saveProgress()
            hud.text = "ПОБОЧНОЕ ЗАДАНИЕ ВЫПОЛНЕНО  •  +$400"
            return
        }
        val nearCar = game.nearCar()
        if (nearCar) {
            driving = !driving
            game.setDriving(driving)
            action.text = if (driving) "ВЫЙТИ" else "СЕСТЬ"
            hud.text = statusText(); saveProgress()
            return
        }
        if (missionStage == 0 && game.nearGarage()) {
            missionStage = 1; cash += 500
            game.setMissionStage(missionStage)
            hud.text = "ВЛАДИМИР ЧЕПРАСОВ  •  +$500\nГЛАВА 1: ВОЗВРАЩЕНИЕ\nМеханик рассказал о человеке по кличке Грач. Найди его у старого двора."
            saveProgress(); return
        }
        if (missionStage == 1 && game.nearRival()) {
            missionStage = 2
            game.setMissionStage(missionStage)
            hud.text = "ГРАЧ: «Чепрасов? Думал, ты больше не вернёшься».\nОн оставил адрес и исчез. Забери пакет у заброшенного склада."
            saveProgress(); return
        }
        if (missionStage == 2 && game.nearDrop()) {
            missionStage = 3; wanted = 1
            game.setMissionStage(missionStage); game.setWanted(wanted)
            hud.text = "ТРЕВОГА! ПОЛИЦИЯ ИЩЕТ ВЛАДИМИРА\nУходи от преследования и доберись до безопасного гаража."
            saveProgress(); return
        }
        if (missionStage == 3 && game.nearSafeHouse()) {
            missionStage = 4; cash += 1000; wanted = 0
            game.setMissionStage(missionStage); game.setWanted(0)
            hud.text = "ПОГОНЯ ОКОНЧЕНА  •  +$1000\nВладимир скрылся. На фотографии — человек, которого давно считали пропавшим."
            saveProgress(); return
        }
        hud.text = if (driving) "Нажми ВЫЙТИ, чтобы покинуть машину" else when(missionStage) {
            0 -> "Подойди к синему маркеру автомастерской"
            1 -> "Найди Грача у старого двора"
            2 -> "Доберись до заброшенного склада"
            3 -> "Уходи от полиции и доберись до гаража"
            else -> "Район открыт. Исследуй город и найди машину."
        }
    }

    private fun statusText() = "ВЛАДИМИР ЧЕПРАСОВ  •  $cash\nЗДОРОВЬЕ: $health%\n" + if (driving) "ЗА РУЛЁМ: исследуй район" else when(missionStage) {
        0 -> "ГЛАВА 1: найди автомастерскую"
        1 -> "ГЛАВА 2: найди Грача"
        2 -> "ГЛАВА 2: забери пакет со склада"
        3 -> "РОЗЫСК: $wanted  •  уходи от полиции"
        else -> "РАЙОН ОТКРЫТ: свободное исследование"
    }

    private fun saveProgress() {
        prefs.edit().putInt("cash", cash).putInt("missionStage", missionStage)
            .putInt("wanted", wanted).putInt("health", health)
            .putInt("sideMissionStage", sideMissionStage).apply()
    }

    private fun showPhone() {
        val objective = when {
            missionStage < 4 -> statusText().substringAfter("\n")
            sideMissionStage == 0 -> "Найди связного в восточной части района."
            sideMissionStage == 1 -> "Передай конверт у старого моста."
            else -> "Все задания завершены. Район открыт."
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("ТЕЛЕФОН ВЛАДИМИРА")
            .setMessage("ДЕНЬГИ: $cash\nЗДОРОВЬЕ: $health%\nРОЗЫСК: $wanted\n\nТЕКУЩАЯ ЦЕЛЬ\n$objective\n\nПрогресс сохраняется автоматически.")
            .setPositiveButton("ЗАКРЫТЬ", null).show()
    }

    override fun onPause() { saveProgress(); super.onPause(); if (::game.isInitialized) game.onPause() }
    override fun onResume() { super.onResume(); if (::game.isInitialized) game.onResume() }
}

private class MiniMapView(context: Context) : View(context) {
    private val p=Paint(3)
    override fun onDraw(c: Canvas) {
        val w=width.toFloat(); val h=height.toFloat()
        p.color=0xCC101820.toInt(); c.drawRoundRect(0f,0f,w,h,18f,18f,p)
        p.color=0xFF52616B.toInt(); p.strokeWidth=5f
        c.drawLine(w*.5f,12f,w*.5f,h-12f,p); c.drawLine(12f,h*.5f,w-12f,h*.5f,p)
        p.color=0xFF8BD5DC.toInt(); c.drawCircle(w*.5f,h*.5f,7f,p)
        p.color=0xFFFFC45C.toInt(); c.drawCircle(w*.68f,h*.30f,5f,p)
        p.color=0xFF5BD18A.toInt(); c.drawCircle(w*.24f,h*.76f,5f,p)
        p.color=Color.WHITE; p.textSize=13f; c.drawText("РАЙОН",w*.34f,h-10f,p)
    }
}

private class JoystickView(context: Context, val changed: (Float, Float) -> Unit) : View(context) {
    private val p = Paint(3)
    private var dx = 0f; private var dy = 0f
    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = min(width, height) * .43f
        p.color = 0x66334455; c.drawCircle(cx, cy, r, p)
        p.color = 0xFF8BD5DC.toInt(); p.style = Paint.Style.STROKE; p.strokeWidth = 4f
        c.drawCircle(cx, cy, r, p); p.style = Paint.Style.FILL
        p.color = 0xCCB7E5E8.toInt(); c.drawCircle(cx + dx * r * .68f, cy + dy * r * .68f, r * .32f, p)
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val r = min(width, height) * .43f
        when (e.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                dx = ((e.x - width / 2f) / r).coerceIn(-1f, 1f)
                dy = ((e.y - height / 2f) / r).coerceIn(-1f, 1f)
                changed(dx, dy); invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { dx = 0f; dy = 0f; changed(0f, 0f); invalidate() }
        }
        return true
    }
}

private class CitySurface(context: Context) : GLSurfaceView(context) {
    private val scene = CityRenderer()
    @Volatile var paused = false
    init { setEGLContextClientVersion(2); setRenderer(scene); renderMode = RENDERMODE_CONTINUOUSLY }
    fun setMove(x: Float, y: Float) { scene.moveX = x; scene.moveY = y }
    fun setRun(v: Boolean) { scene.running = v }
    fun setDriving(v: Boolean) { scene.driving = v }
    fun nearCar() = scene.distanceToCar() < 2.8f
    fun nearGarage() = scene.distanceToGarage() < 3.2f
    fun nearRival() = scene.distanceToRival() < 3.4f
    fun nearDrop() = scene.distanceToDrop() < 3.4f
    fun nearSafeHouse() = scene.distanceToSafeHouse() < 4.0f
    fun nearWorkshop() = scene.distanceToWorkshop() < 4.0f
    fun nearContact() = scene.distanceToContact() < 3.8f
    fun nearMessageDrop() = scene.distanceToMessageDrop() < 4.0f
    fun setSideMissionStage(v: Int) { scene.sideMissionStage = v }
    fun setWanted(v: Int) { scene.wantedLevel = v }
    fun setMissionStage(v: Int) { scene.missionStage = v }
    fun toggleCamera() { scene.cameraFar = !scene.cameraFar }
    fun togglePause() { paused = !paused; scene.paused = paused }
}

private class CityRenderer : GLSurfaceView.Renderer {
    @Volatile var moveX = 0f; @Volatile var moveY = 0f
    @Volatile var running = false; @Volatile var driving = false
    @Volatile var paused = false; @Volatile var cameraFar = false
    @Volatile var missionStage = 0
    @Volatile var wantedLevel = 0
    @Volatile var sideMissionStage = 0
    private var px = 0f; private var pz = 7f; private var yaw = 0f
    private var carX = 3.2f; private var carZ = -5.2f
    private var program = 0; private var aPos = 0; private var uMvp = 0; private var uColor = 0
    private val projection = FloatArray(16); private val view = FloatArray(16)
    private val vp = FloatArray(16); private val model = FloatArray(16); private val mvp = FloatArray(16)
    private var width = 1; private var height = 1; private var tick = 0f
    private val vertices = floatArrayOf(
        -0.5f,-0.5f, 0.5f,  0.5f,-0.5f, 0.5f,  0.5f,0.5f,0.5f,  -0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,0.5f,0.5f,
        0.5f,-0.5f,-0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,0.5f,-0.5f,
        -0.5f,-0.5f,-0.5f, -0.5f,-0.5f,0.5f, -0.5f,0.5f,0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,0.5f, -0.5f,0.5f,-0.5f,
        0.5f,-0.5f,0.5f, 0.5f,-0.5f,-0.5f, 0.5f,0.5f,-0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,-0.5f, 0.5f,0.5f,0.5f,
        -0.5f,0.5f,0.5f, 0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,-0.5f,
        -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,0.5f
    )
    private val buffer = java.nio.ByteBuffer.allocateDirect(vertices.size * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().apply { put(vertices); position(0) }

    override fun onSurfaceCreated(gl: javax.microedition.khronos.opengles.GL10?, config: javax.microedition.khronos.egl.EGLConfig?) {
        GLES20.glClearColor(0.055f,0.09f,0.13f,1f); GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        val vs = "attribute vec3 aPosition; uniform mat4 uMVP; void main(){ gl_Position=uMVP*vec4(aPosition,1.0); }"
        val fs = "precision mediump float; uniform vec4 uColor; void main(){ gl_FragColor=uColor; }"
        val v = shader(GLES20.GL_VERTEX_SHADER, vs); val f = shader(GLES20.GL_FRAGMENT_SHADER, fs)
        program = GLES20.glCreateProgram(); GLES20.glAttachShader(program,v); GLES20.glAttachShader(program,f); GLES20.glLinkProgram(program)
        aPos = GLES20.glGetAttribLocation(program,"aPosition"); uMvp = GLES20.glGetUniformLocation(program,"uMVP"); uColor = GLES20.glGetUniformLocation(program,"uColor")
    }
    private fun shader(type:Int, src:String):Int { val s=GLES20.glCreateShader(type); GLES20.glShaderSource(s,src); GLES20.glCompileShader(s); return s }
    override fun onSurfaceChanged(gl: javax.microedition.khronos.opengles.GL10?, w:Int, h:Int) {
        width=w; height=max(1,h); GLES20.glViewport(0,0,w,h); Matrix.perspectiveM(projection,0,58f,w.toFloat()/height,0.1f,140f)
    }
    override fun onDrawFrame(gl: javax.microedition.khronos.opengles.GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (!paused) update()
        val cx=if(cameraFar) 0f else -sin(yaw)*7.5f
        val cz=if(cameraFar) 13f else 7.5f
        Matrix.setLookAtM(view,0,px+cx,4.4f,pz+cz,px,1.0f,pz-1.0f,0f,1f,0f)
        Matrix.multiplyMM(vp,0,projection,0,view,0)
        drawBox(0f,-0.35f,0f,80f,0.5f,80f,0.16f,0.20f,0.22f)
        // Roads and sidewalks
        drawBox(0f,-0.08f,0f,9f,0.12f,90f,0.10f,0.12f,0.14f)
        drawBox(0f,-0.07f,0f,90f,0.12f,8f,0.10f,0.12f,0.14f)
        for (i in -4..4) { drawBox(0f,0.0f,i*8f,0.18f,0.025f,3.2f,0.75f,0.68f,0.42f); drawBox(i*8f,0.0f,0f,3.2f,0.025f,0.18f,0.75f,0.68f,0.42f) }
        // City blocks
        for (x in -3..3) for (z in -3..3) {
            if (abs(x)<=0 && abs(z)<=0) continue
            val bx=x*12f+if(x>0) 2f else -2f; val bz=z*12f+if(z>0) 2f else -2f
            val h=5.5f+((x*x+z*z+abs(x*z))%5)*1.25f
            val shade=0.18f+((x+z+8)%4)*0.035f
            drawBox(bx,h/2f,bz,7.2f,h,7.2f,shade,shade+0.035f,shade+0.07f)
            drawBox(bx,h+0.12f,bz,7.5f,0.24f,7.5f,0.22f,0.29f,0.34f)
            for (wy in 1..(h/1.6f).toInt().coerceAtMost(5)) {
                drawBox(bx-1.8f,wy*1.45f,bz-3.66f,0.85f,0.62f,0.06f,0.25f,0.66f,0.72f)
                drawBox(bx+1.8f,wy*1.45f,bz-3.66f,0.85f,0.62f,0.06f,0.25f,0.66f,0.72f)
            }
        }
        // Garage marker and mission beacon
        drawBox(-5f,0.08f,-5f,2.4f,0.16f,2.4f,0.05f,0.55f,0.85f)
        if (missionStage == 0) drawBox(-5f,1.3f,-5f,0.18f,2.4f,0.18f,0.05f,0.85f,1f)
        if (missionStage == 1) {
            drawBox(10f,0.08f,-9f,2.4f,0.16f,2.4f,0.75f,0.48f,0.08f)
            drawBox(10f,1.05f,-9f,0.72f,1.35f,0.48f,0.20f,0.17f,0.16f)
            drawBox(10f,1.86f,-9f,0.48f,0.48f,0.44f,0.62f,0.43f,0.31f)
        }
        if (missionStage == 2) {
            drawBox(15f,0.08f,12f,2.8f,0.16f,2.8f,0.8f,0.55f,0.08f)
            drawBox(15f,1.2f,12f,0.18f,2.3f,0.18f,1f,0.65f,0.12f)
        }
        if (missionStage == 3) {
            drawBox(-22f,0.08f,22f,3.2f,0.16f,3.2f,0.08f,0.75f,0.42f)
            drawBox(-22f,1.0f,22f,0.18f,2.0f,0.18f,0.08f,1f,0.4f)
        }
        // Автосервис: точка восстановления здоровья
        drawBox(-14f,0.08f,-18f,3.0f,0.16f,3.0f,0.12f,0.62f,0.72f)
        drawBox(-14f,1.0f,-18f,2.0f,1.8f,2.0f,0.22f,0.27f,0.30f)
        drawBox(-14f,2.0f,-18f,1.2f,0.18f,2.1f,0.9f,0.48f,0.12f)
        if (missionStage >= 4 && sideMissionStage == 0) {
            drawBox(-12f,0.08f,18f,2.5f,0.16f,2.5f,0.75f,0.45f,0.08f)
            drawBox(-12f,1.0f,18f,0.48f,1.4f,0.42f,0.18f,0.20f,0.22f)
            drawBox(-12f,1.82f,18f,0.40f,0.42f,0.40f,0.62f,0.45f,0.34f)
        }
        if (sideMissionStage == 1) {
            drawBox(24f,0.08f,-20f,2.8f,0.16f,2.8f,0.08f,0.72f,0.38f)
            drawBox(24f,1.0f,-20f,0.18f,2.0f,0.18f,0.08f,1f,0.45f)
        }
        for (i in 0..3) {
            val tx=-24f+i*15f; val tz=sin(tick*0.35f+i)*18f
            drawBox(tx,0.48f,tz,1.65f,0.58f,2.6f,0.18f+i*0.12f,0.25f,0.34f)
            val nx=cos(tick*0.45f+i*2f)*18f; val nz=-20f+i*11f
            drawBox(nx,0.78f,nz,0.34f,1.05f,0.30f,0.45f,0.52f,0.58f)
            drawBox(nx,1.48f,nz,0.28f,0.28f,0.28f,0.62f,0.46f,0.34f)
        }
        if (wantedLevel > 0) {
            val chaseX=px+6f; val chaseZ=pz+8f
            drawBox(chaseX,0.52f,chaseZ,1.9f,0.62f,3.0f,0.08f,0.12f,0.55f)
            drawBox(chaseX,0.92f,chaseZ,1.25f,0.28f,1.0f,if(tick.toInt()%2==0)1f else 0.08f,0.08f,0.08f)
        }
        // parked vehicle
        drawBox(carX,0.62f,carZ,2.0f,0.75f,3.5f,0.55f,0.12f,0.10f)
        drawBox(carX,1.18f,carZ-0.25f,1.65f,0.55f,1.75f,0.15f,0.24f,0.29f)
        for (wx in listOf(-0.88f,0.88f)) for (wz in listOf(-1.1f,1.1f)) drawBox(carX+wx,0.28f,carZ+wz,0.42f,0.5f,0.55f,0.025f,0.03f,0.035f)
        // player or driver
        val bob=if(running || driving) sin(tick*10f)*0.06f else 0f
        if (!driving) {
            drawBox(px,0.92f+bob,pz,0.72f,1.22f,0.48f,0.10f,0.12f,0.16f) // long dark coat
            drawBox(px,1.72f+bob,pz,0.48f,0.48f,0.44f,0.72f,0.52f,0.39f) // face
            drawBox(px,1.98f+bob,pz,0.50f,0.14f,0.46f,0.055f,0.045f,0.04f) // hair
            drawBox(px-0.39f,1.05f+bob,pz,0.18f,0.82f,0.22f,0.10f,0.12f,0.16f)
            drawBox(px+0.39f,1.05f+bob,pz,0.18f,0.82f,0.22f,0.10f,0.12f,0.16f)
            val legSwing=if(abs(moveX)+abs(moveY)>0.1f) sin(tick*10f)*0.22f else 0f
            drawBox(px-0.18f,0.32f,pz+legSwing,0.19f,0.65f,0.22f,0.07f,0.09f,0.13f)
            drawBox(px+0.18f,0.32f,pz-legSwing,0.19f,0.65f,0.22f,0.07f,0.09f,0.13f)
        } else {
            drawBox(px,0.82f,pz,0.5f,0.5f,0.55f,0.72f,0.52f,0.39f)
        }
        tick += 0.016f
    }
    private fun update() {
        if (abs(moveX)+abs(moveY)>0.08f) {
            val speed=if(driving)0.16f else if(running)0.105f else 0.055f
            val angle=atan2(moveX.toDouble(),(-moveY).toDouble()).toFloat()
            yaw=angle
            px += moveX*speed
            pz += moveY*speed
            px=px.coerceIn(-36f,36f); pz=pz.coerceIn(-36f,36f)
            if(driving) { carX=px; carZ=pz }
        }
    }
    fun distanceToCar()=hypot((px-carX).toDouble(),(pz-carZ).toDouble()).toFloat()
    fun distanceToGarage()=hypot((px+5f).toDouble(),(pz+5f).toDouble()).toFloat()
    fun distanceToRival()=hypot((px-10f).toDouble(),(pz+9f).toDouble()).toFloat()
    fun distanceToDrop()=hypot((px-15f).toDouble(),(pz-12f).toDouble()).toFloat()
    fun distanceToSafeHouse()=hypot((px+22f).toDouble(),(pz-22f).toDouble()).toFloat()
    fun distanceToWorkshop()=hypot((px+14f).toDouble(),(pz+18f).toDouble()).toFloat()
    fun distanceToContact()=hypot((px+12f).toDouble(),(pz-18f).toDouble()).toFloat()
    fun distanceToMessageDrop()=hypot((px-24f).toDouble(),(pz+20f).toDouble()).toFloat()
    private fun drawBox(x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,r:Float,g:Float,b:Float) {
        Matrix.setIdentityM(model,0); Matrix.translateM(model,0,x,y,z); Matrix.scaleM(model,0,sx,sy,sz)
        Matrix.multiplyMM(mvp,0,vp,0,model,0)
        GLES20.glUseProgram(program); GLES20.glUniformMatrix4fv(uMvp,1,false,mvp,0); GLES20.glUniform4f(uColor,r,g,b,1f)
        GLES20.glEnableVertexAttribArray(aPos); GLES20.glVertexAttribPointer(aPos,3,GLES20.GL_FLOAT,false,0,buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,36); GLES20.glDisableVertexAttribArray(aPos)
    }
}
