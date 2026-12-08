package com.example.dbdmtouch

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

class DbdbOverlayView(context: Context) : View(context) {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(140, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(50, 255, 255, 255)
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 28f
        textAlign = Paint.Align.CENTER
    }

    private var joyPointerId = -1
    private var joyCenterX = 0f
    private var joyCenterY = 0f
    private var joyCurX = 0f
    private var joyCurY = 0f
    private val joyRadius = 130f

    private var camPointerId = -1
    private var lastCamX = 0f
    private var lastCamY = 0f
    private val cameraSensitivity = 2.5f

    private var wDown = false; private var sDown = false
    private var aDown = false; private var dDown = false
    private var shiftDown = false

    data class HudButton(
        val label: String,
        val rect: RectF,
        val keyCode: Int = -1,
        val mouseBtn: Int = -1,
        var pointerId: Int = -1
    )

    private val buttons = mutableListOf<HudButton>()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        buttons.clear()
        buttons.add(HudButton("SKILL / VAULT", RectF(w * 0.42f, h * 0.68f, w * 0.58f, h * 0.88f), keyCode = KeyEvent.KEYCODE_SPACE))
        buttons.add(HudButton("REPAIR", RectF(w * 0.82f, h * 0.62f, w * 0.94f, h * 0.82f), mouseBtn = MotionEvent.BUTTON_PRIMARY))
        buttons.add(HudButton("ITEM", RectF(w * 0.70f, h * 0.72f, w * 0.80f, h * 0.90f), mouseBtn = MotionEvent.BUTTON_SECONDARY))
        buttons.add(HudButton("CROUCH", RectF(w * 0.84f, h * 0.40f, w * 0.94f, h * 0.56f), keyCode = KeyEvent.KEYCODE_CTRL_LEFT))
        buttons.add(HudButton("SPRINT", RectF(w * 0.72f, h * 0.48f, w * 0.82f, h * 0.64f), keyCode = KeyEvent.KEYCODE_SHIFT_LEFT))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (btn in buttons) {
            canvas.drawRoundRect(btn.rect, 30f, 30f, fillPaint)
            canvas.drawRoundRect(btn.rect, 30f, 30f, strokePaint)
            canvas.drawText(btn.label, btn.rect.centerX(), btn.rect.centerY() + 10f, textPaint)
        }
        if (joyPointerId != -1) {
            canvas.drawCircle(joyCenterX, joyCenterY, joyRadius, strokePaint)
            canvas.drawCircle(joyCurX, joyCurY, 50f, fillPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val actionIndex = event.actionIndex
        val pointerId = event.getPointerId(actionIndex)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(actionIndex)
                val y = event.getY(actionIndex)

                val hitBtn = buttons.firstOrNull { it.rect.contains(x, y) && it.pointerId == -1 }
                if (hitBtn != null) {
                    hitBtn.pointerId = pointerId
                    triggerButton(hitBtn, true)
                    invalidate()
                    return true
                }

                if (x < width * 0.45f && joyPointerId == -1) {
                    joyPointerId = pointerId
                    joyCenterX = x; joyCenterY = y
                    joyCurX = x; joyCurY = y
                    invalidate()
                    return true
                }

                if (x >= width * 0.45f && camPointerId == -1) {
                    camPointerId = pointerId
                    lastCamX = x; lastCamY = y
                    return true
                }
            }

            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val id = event.getPointerId(i)
                    val x = event.getX(i)
                    val y = event.getY(i)

                    if (id == joyPointerId) {
                        joyCurX = x; joyCurY = y
                        updateJoystickMovement(x - joyCenterX, y - joyCenterY)
                        invalidate()
                    } else if (id == camPointerId) {
                        val dx = (x - lastCamX) * cameraSensitivity
                        val dy = (y - lastCamY) * cameraSensitivity
                        lastCamX = x; lastCamY = y
                        InputInjector.sendMouseMove(dx, dy)
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                val btn = buttons.firstOrNull { it.pointerId == pointerId }
                if (btn != null) {
                    btn.pointerId = -1
                    triggerButton(btn, false)
                }
                if (pointerId == joyPointerId) {
                    joyPointerId = -1
                    releaseAllMovementKeys()
                }
                if (pointerId == camPointerId) {
                    camPointerId = -1
                }
                invalidate()
            }
        }
        return true
    }

    private fun triggerButton(btn: HudButton, isDown: Boolean) {
        if (btn.keyCode != -1) InputInjector.sendKey(btn.keyCode, isDown)
        if (btn.mouseBtn != -1) InputInjector.sendMouseClick(btn.mouseBtn, isDown)
    }

    private fun updateJoystickMovement(dx: Float, dy: Float) {
        val dist = hypot(dx, dy)
        val deadzone = 25f

        val nextW = dy < -deadzone
        val nextS = dy > deadzone
        val nextA = dx < -deadzone
        val nextD = dx > deadzone
        val nextShift = dist > joyRadius * 0.85f

        if (nextW != wDown) { wDown = nextW; InputInjector.sendKey(KeyEvent.KEYCODE_W, wDown) }
        if (nextS != sDown) { sDown = nextS; InputInjector.sendKey(KeyEvent.KEYCODE_S, sDown) }
        if (nextA != aDown) { aDown = nextA; InputInjector.sendKey(KeyEvent.KEYCODE_A, aDown) }
        if (nextD != dDown) { dDown = nextD; InputInjector.sendKey(KeyEvent.KEYCODE_D, dDown) }
        if (nextShift != shiftDown) { shiftDown = nextShift; InputInjector.sendKey(KeyEvent.KEYCODE_SHIFT_LEFT, shiftDown) }
    }

    private fun releaseAllMovementKeys() {
        if (wDown) { wDown = false; InputInjector.sendKey(KeyEvent.KEYCODE_W, false) }
        if (sDown) { sDown = false; InputInjector.sendKey(KeyEvent.KEYCODE_S, false) }
        if (aDown) { aDown = false; InputInjector.sendKey(KeyEvent.KEYCODE_A, false) }
        if (dDown) { dDown = false; InputInjector.sendKey(KeyEvent.KEYCODE_D, false) }
        if (shiftDown) { shiftDown = false; InputInjector.sendKey(KeyEvent.KEYCODE_SHIFT_LEFT, false) }
    }
}
