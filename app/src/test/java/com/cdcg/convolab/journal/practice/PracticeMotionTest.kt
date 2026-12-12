package com.cdcg.convolab.journal.practice

import org.junit.Assert.*
import org.junit.Test

class PracticeMotionTest {
    @Test fun bubblePopsOnceAndLandsAtItsMeasuredSize() {
        val frames = (0..BUBBLE_MS step 10).map { bubbleScale(it.toFloat() / BUBBLE_MS) }
        assertEquals(.79f, frames.first(), .0001f)
        assertEquals(1.024f, frames[22], .0001f)
        assertEquals(1f, frames.last(), .0001f)
        assertTrue(frames.take(23).zipWithNext().all { (a, b) -> a <= b })
        assertTrue(frames.drop(22).zipWithNext().all { (a, b) -> a >= b })
    }
}
