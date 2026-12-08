package com.example.dbdmtouch

import android.hardware.input.InputManager
import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import java.lang.reflect.Method

object InputInjector {
    private var injectInputEventMethod: Method? = null
    private var inputManagerInstance: Any? = null

    init {
        try {
            val imClass = InputManager::class.java
            val getInstance = imClass.getDeclaredMethod("getInstance")
            inputManagerInstance = getInstance.invoke(null)
            injectInputEventMethod = imClass.getMethod(
                "injectInputEvent",
                InputEvent::class.java,
                Int::class.javaPrimitiveType
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun sendKey(keyCode: Int, isDown: Boolean) {
        val now = SystemClock.uptimeMillis()
        val action = if (isDown) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP
        val event = KeyEvent(
            now, now, action, keyCode, 0, 0,
            KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD
        )
        inject(event)
    }

    fun sendMouseMove(dx: Float, dy: Float) {
        val now = SystemClock.uptimeMillis()
        val props = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_MOUSE
        })
        val coords = arrayOf(MotionEvent.PointerCoords().apply {
            x = dx
            y = dy
            setAxisValue(MotionEvent.AXIS_RELATIVE_X, dx)
            setAxisValue(MotionEvent.AXIS_RELATIVE_Y, dy)
        })
        val event = MotionEvent.obtain(
            now, now, MotionEvent.ACTION_MOVE, 1, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0
        )
        inject(event)
        event.recycle()
    }

    fun sendMouseClick(button: Int, isDown: Boolean) {
        val now = SystemClock.uptimeMillis()
        val action = if (isDown) MotionEvent.ACTION_BUTTON_PRESS else MotionEvent.ACTION_BUTTON_RELEASE
        val props = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_MOUSE
        })
        val coords = arrayOf(MotionEvent.PointerCoords().apply { x = 0f; y = 0f })
        val event = MotionEvent.obtain(
            now, now, action, 1, props, coords,
            0, if (isDown) button else 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0
        )
        inject(event)
        event.recycle()
    }

    private fun inject(event: InputEvent) {
        try {
            injectInputEventMethod?.invoke(inputManagerInstance, event, 0)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
