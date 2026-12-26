package com.phamthang.base.domain.effect

import com.phamthang.base.domain.hand.HandGesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EffectChoiceTest {

    @Test
    fun `starts with an effect for every gesture`() {
        for (gesture in HandGesture.entries) {
            assertEquals(gesture, EffectChoice.DEFAULT[gesture]?.gesture)
        }
    }

    @Test
    fun `goes through every effect, then off, then starts over`() {
        val gesture = HandGesture.FIST
        var choice = EffectChoice.DEFAULT
        for (effect in Effect.forGesture(gesture)) {
            assertEquals(effect, choice[gesture])
            choice = choice.next(gesture)
        }
        assertNull(choice[gesture])
        assertEquals(EffectChoice.DEFAULT, choice.next(gesture))
    }

    @Test
    fun `leaves the other gestures alone`() {
        val choice = EffectChoice.DEFAULT.next(HandGesture.FIST)
        assertEquals(Effect.LIGHTNING, choice[HandGesture.TWO_FINGERS])
    }
}
