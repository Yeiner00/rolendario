package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveBadgesTest {
    private val density = Density(1f)

    @Test fun oneOrTwoBadgesKeepTheSameSizeWithAndWithoutALetter() = with(density) {
        val centered = fitDayBadges(1, 50, 25, 70, 5, 0, 0)
        assertEquals(21, centered.size)
        assertEquals(25f, centered.x(0) + centered.size / 2f, 0.5f)
        val night = fitDayBadges(1, 50, 25, 70, 5, 9, 13)
        assertEquals(21, night.size)
        assertEquals(5, night.x(0))
        for (letter in listOf(0, 9)) {
            val pair = fitDayBadges(2, 50, 25, 70, 5, letter, if (letter == 0) 0 else 13)
            assertEquals(21, pair.size)
            assertEquals(pair.x(0), pair.x(1))
            assertTrue(pair.y(1) + pair.size < pair.y(0))
        }
    }

    @Test fun theLetterTakesTheFourthPlaceOfTheGrid() = with(density) {
        for (total in 3..6) {
            val layout = fitDayBadges(total, 50, 25, 78, 5, 9, 13)
            assertEquals(3, layout.count)
            assertEquals(19, layout.size)
            // Dos a la izquierda y una arriba a la derecha: abajo a la derecha queda la letra.
            assertEquals(layout.x(0), layout.x(1))
            assertTrue(layout.x(2) > layout.x(0) && layout.y(2) == layout.y(1))
        }
        val free = fitDayBadges(5, 50, 25, 78, 5, 0, 0)
        assertEquals(4, free.count)
        assertEquals(19, free.size)
    }

    @Test fun marksStayInsideCellAndClearOfLettersAndEachOther() = with(density) {
        for (width in listOf(36, 40, 46, 50, 70)) for (bottom in listOf(40, 56, 70, 90)) {
            for (letter in listOf(0, 9, 15, 24)) for (total in 1..7) {
                val layout = fitDayBadges(total, width, 25, bottom, 5, letter, if (letter == 0) 0 else 13)
                if (layout.count == 0) {
                    // Sin sitio legible junto a la letra: la celda la oculta y la marca sí cabe.
                    assertTrue(letter > 0)
                    assertTrue(fitDayBadges(total, width, 25, bottom, 5, 0, 0).count > 0)
                    continue
                }
                assertTrue(layout.count <= minOf(4, total))
                assertTrue("Marca ilegible: ${layout.size}", layout.size >= 10)
                for (i in 0 until layout.count) {
                    val x = layout.x(i)
                    val y = layout.y(i)
                    assertTrue(x >= 5 && x + layout.size <= width - 5)
                    assertTrue(y >= 25 && y + layout.size <= bottom)
                    assertTrue(letter == 0 || x + layout.size <= width - 5 - letter || y + layout.size <= bottom - 13)
                    for (j in 0 until i) {
                        assertTrue(kotlin.math.abs(x - layout.x(j)) >= layout.size ||
                            kotlin.math.abs(y - layout.y(j)) >= layout.size)
                    }
                }
            }
        }
    }
}
