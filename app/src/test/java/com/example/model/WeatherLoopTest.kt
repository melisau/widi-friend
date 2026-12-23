package com.example.model

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherLoopTest {

    @Test
    fun `every loop ends where it starts and nothing is cut off at the top`() {
        for (effect in WeatherEffect.entries.drop(1)) for (seconds in listOf(1.2f, 2.8f, 4.6f)) {
            val start = frame(effect, 0f, seconds)
            val end = frame(effect, 0.99999f, seconds)
            val jumped = start.indices.count { kotlin.math.abs(Color.alpha(start[it]) - Color.alpha(end[it])) > 24 }
            assertTrue("$effect at $seconds s: $jumped pixels jump", jumped < 20)
            assertTrue("$effect touches the upper edge", (0 until W).all { Color.alpha(start[it]) < 90 })
        }
    }

    private fun frame(effect: WeatherEffect, progress: Float, seconds: Float): IntArray {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        WeatherOverlayRenderer.drawWeather(Canvas(bitmap), W.toFloat(), H.toFloat(), effect, progress, seconds)
        return IntArray(W * H).also { bitmap.getPixels(it, 0, W, 0, 0, W, H) }
    }

    private companion object {
        const val W = 420
        const val H = 150
    }
}
