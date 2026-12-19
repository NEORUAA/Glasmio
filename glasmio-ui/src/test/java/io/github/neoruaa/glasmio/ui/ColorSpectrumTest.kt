package io.github.neoruaa.glasmio.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorSpectrumTest {
    @Test fun saturationAndBrightnessRunAcrossTheHorizontalAxis() {
        assertEquals(Color.White, spectrumColorAt(Offset(0f, .25f)))
        assertEquals(Color.Black, spectrumColorAt(Offset(1f, .25f)))
        assertEquals(Color.Red, spectrumColorAt(Offset(.5f, 0f)))
        assertEquals(Color.Green, spectrumColorAt(Offset(.5f, 2f / 6f)))
        assertEquals(Color.Blue, spectrumColorAt(Offset(.5f, 4f / 6f)))
    }

    @Test fun shadeUsesTheServiceCurveInsteadOfLinearInterpolation() {
        val paleRed = spectrumColorAt(Offset(.25f, 0f))
        val darkRed = spectrumColorAt(Offset(.75f, 0f))
        assertEquals(1f, paleRed.red, .0001f)
        assertEquals(paleRed.green, paleRed.blue, .0001f)
        assertEquals(paleRed.green, darkRed.red, .0001f)
        assertTrue(paleRed.green > .55f)
    }

    @Test fun selectingTheSameColorRestoresItsPositionOnEitherSide() {
        for (position in listOf(Offset(.3f, .27f), Offset(.71f, .58f), Offset(.5f, .81f))) {
            val restored = spectrumPositionOf(spectrumColorAt(position))
            assertEquals(position.x, restored.x, .001f)
            assertEquals(position.y, restored.y, .001f)
        }
    }
}
