package com.mobilador.ff.domain.engine

import com.mobilador.ff.Assert
import com.mobilador.ff.Before
import com.mobilador.ff.Test
import com.mobilador.ff.domain.model.NormalizedPoint

class StrokeTrackerTest {

    private lateinit var tracker: StrokeTracker

    @Before
    fun setUp() {
        tracker = StrokeTracker()
    }

    @Test
    fun emptyTrackerHasNoPending() {
        Assert.assertFalse(tracker.hasPending())
        Assert.assertEquals(0, tracker.activeCount)
        Assert.assertTrue(tracker.nextFrame().isEmpty())
    }

    @Test
    fun beginCreatesOneSegment() {
        tracker.apply(GestureCommand.Begin("s1", NormalizedPoint(0.5f, 0.5f)))
        Assert.assertTrue(tracker.hasPending())
        Assert.assertEquals(1, tracker.activeCount)
    }

    @Test
    fun firstFrameIsNotContinuation() {
        tracker.apply(GestureCommand.Begin("s1", NormalizedPoint(0.3f, 0.4f)))
        val frame = tracker.nextFrame()
        Assert.assertEquals(1, frame.size)
        val seg = frame[0]
        Assert.assertEquals("s1", seg.strokeId)
        Assert.assertFalse("primeiro quadro não é continuation", seg.continuation)
        Assert.assertTrue("sem end: willContinue", seg.willContinue)
    }

    @Test
    fun secondFrameIsContinuation() {
        tracker.apply(GestureCommand.Begin("s1", NormalizedPoint(0.3f, 0.4f)))
        tracker.nextFrame() // primeiro quadro
        tracker.apply(GestureCommand.Move("s1", NormalizedPoint(0.5f, 0.6f)))
        val frame2 = tracker.nextFrame()
        Assert.assertEquals(1, frame2.size)
        Assert.assertTrue("segundo quadro é continuation", frame2[0].continuation)
    }

    @Test
    fun endMarksNotWillContinueAndRemoves() {
        tracker.apply(GestureCommand.Begin("s1", NormalizedPoint(0.3f, 0.4f)))
        tracker.apply(GestureCommand.End("s1"))
        val frame = tracker.nextFrame()
        Assert.assertEquals(1, frame.size)
        Assert.assertFalse("end: not willContinue", frame[0].willContinue)
        // Depois do nextFrame que despachou o End, o stroke some
        Assert.assertEquals(0, tracker.activeCount)
        Assert.assertFalse(tracker.hasPending())
    }

    @Test
    fun cancelBeforeDispatchRemovesStroke() {
        tracker.apply(GestureCommand.Begin("s1", NormalizedPoint(0.3f, 0.4f)))
        tracker.apply(GestureCommand.Cancel("s1"))
        // Nunca chegou à tela, então some sem quadro
        Assert.assertEquals(0, tracker.activeCount)
        Assert.assertFalse(tracker.hasPending())
    }

    @Test
    fun cancelAfterDispatchLiftsAtLastPoint() {
        tracker.apply(GestureCommand.Begin("s1", NormalizedPoint(0.3f, 0.4f)))
        tracker.nextFrame() // despacha, agora last != null
        tracker.apply(GestureCommand.Move("s1", NormalizedPoint(0.9f, 0.9f))) // move pendente
        tracker.apply(GestureCommand.Cancel("s1"))
        // Deve levantar onde estava (0.3, 0.4), não em (0.9, 0.9)
        val frame = tracker.nextFrame()
        Assert.assertEquals(1, frame.size)
        Assert.assertFalse("cancel: not willContinue", frame[0].willContinue)
        // O destino deve ser o last (0.3, 0.4) do primeiro quadro
        Assert.assertEquals(0.3f, frame[0].to.x)
        Assert.assertEquals(0.4f, frame[0].to.y)
    }

    @Test
    fun multipleStrokesInOneFrame() {
        tracker.apply(GestureCommand.Begin("s1", NormalizedPoint(0.1f, 0.1f)))
        tracker.apply(GestureCommand.Begin("s2", NormalizedPoint(0.9f, 0.9f)))
        val frame = tracker.nextFrame()
        Assert.assertEquals(2, frame.size)
    }

    @Test
    fun maxStrokesDropsExcess() {
        val small = StrokeTracker(maxStrokes = 2)
        small.apply(GestureCommand.Begin("s1", NormalizedPoint(0.1f, 0.1f)))
        small.apply(GestureCommand.Begin("s2", NormalizedPoint(0.5f, 0.5f)))
        small.apply(GestureCommand.Begin("s3", NormalizedPoint(0.9f, 0.9f))) // excesso
        Assert.assertEquals(2, small.activeCount)
        Assert.assertEquals(1, small.droppedStrokes)
    }

    @Test
    fun onFrameCancelledResetsLastKeepsPending() {
        tracker.apply(GestureCommand.Begin("s1", NormalizedPoint(0.3f, 0.4f)))
        tracker.nextFrame() // despacha
        tracker.apply(GestureCommand.Move("s1", NormalizedPoint(0.6f, 0.7f)))
        tracker.onFrameCancelled()
        // Deve recomeçar como se fosse o primeiro quadro (continuation = false)
        val frame = tracker.nextFrame()
        Assert.assertEquals(1, frame.size)
        Assert.assertFalse("após cancel de frame: not continuation", frame[0].continuation)
        Assert.assertTrue(tracker.hasPending())
    }

    @Test
    fun clearRemovesEverything() {
        tracker.apply(GestureCommand.Begin("s1", NormalizedPoint(0.3f, 0.4f)))
        tracker.apply(GestureCommand.Begin("s2", NormalizedPoint(0.6f, 0.7f)))
        tracker.clear()
        Assert.assertEquals(0, tracker.activeCount)
        Assert.assertFalse(tracker.hasPending())
    }

    @Test
    fun moveOnUnknownStrokeIgnored() {
        tracker.apply(GestureCommand.Move("unknown", NormalizedPoint(0.5f, 0.5f)))
        Assert.assertEquals(0, tracker.activeCount)
    }

    @Test
    fun endOnUnknownStrokeIgnored() {
        tracker.apply(GestureCommand.End("unknown"))
        Assert.assertEquals(0, tracker.activeCount)
    }

    @Test
    fun duplicateBeginIgnored() {
        tracker.apply(GestureCommand.Begin("s1", NormalizedPoint(0.3f, 0.4f)))
        tracker.apply(GestureCommand.Begin("s1", NormalizedPoint(0.9f, 0.9f)))
        Assert.assertEquals(1, tracker.activeCount)
    }

    @Test
    fun moveAfterEndIgnored() {
        tracker.apply(GestureCommand.Begin("s1", NormalizedPoint(0.3f, 0.4f)))
        tracker.apply(GestureCommand.End("s1"))
        tracker.apply(GestureCommand.Move("s1", NormalizedPoint(0.9f, 0.9f)))
        val frame = tracker.nextFrame()
        Assert.assertEquals(1, frame.size) // only the ending segment
        Assert.assertFalse(frame[0].willContinue)
    }
}
