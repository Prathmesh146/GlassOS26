package com.glassos26.launcher.widgets

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusTimerStateMachineTest {

    @Test
    fun initialState_isFocusIdle25Minutes() {
        val machine = FocusTimerStateMachine()
        assertEquals(FocusPhase.FOCUS, machine.state.phase)
        assertEquals(TimerStatus.IDLE, machine.state.status)
        assertEquals(25 * 60 * 1000L, machine.state.remainingMs)
        assertEquals(0, machine.state.completedSessions)
        assertEquals("25:00", FocusTimerStateMachine.formatTime(machine.state.remainingMs))
    }

    @Test
    fun startPauseReset_transitionsCorrectly() {
        val machine = FocusTimerStateMachine()

        machine.start()
        assertEquals(TimerStatus.RUNNING, machine.state.status)

        machine.onTick(10 * 60 * 1000L)
        assertEquals("10:00", FocusTimerStateMachine.formatTime(machine.state.remainingMs))

        machine.pause()
        assertEquals(TimerStatus.PAUSED, machine.state.status)
        assertEquals(10 * 60 * 1000L, machine.state.remainingMs)

        machine.start()
        assertEquals(TimerStatus.RUNNING, machine.state.status)

        machine.reset()
        assertEquals(TimerStatus.IDLE, machine.state.status)
        assertEquals(FocusPhase.FOCUS.durationMs, machine.state.remainingMs)
    }

    @Test
    fun onFinish_transitionsFocusToBreakAndIncrementsSessions() {
        val machine = FocusTimerStateMachine()
        machine.start()
        machine.onFinish()

        assertEquals(FocusPhase.BREAK, machine.state.phase)
        assertEquals(TimerStatus.IDLE, machine.state.status)
        assertEquals(FocusPhase.BREAK.durationMs, machine.state.remainingMs)
        assertEquals(1, machine.state.completedSessions)
        assertEquals("05:00", FocusTimerStateMachine.formatTime(machine.state.remainingMs))

        machine.start()
        machine.onFinish()

        assertEquals(FocusPhase.FOCUS, machine.state.phase)
        assertEquals(TimerStatus.IDLE, machine.state.status)
        assertEquals(FocusPhase.FOCUS.durationMs, machine.state.remainingMs)
        assertEquals(1, machine.state.completedSessions)
    }

    @Test
    fun togglePhase_switchesBetweenFocusAndBreak() {
        val machine = FocusTimerStateMachine()
        machine.togglePhase()
        assertEquals(FocusPhase.BREAK, machine.state.phase)
        assertEquals("05:00", FocusTimerStateMachine.formatTime(machine.state.remainingMs))

        machine.togglePhase()
        assertEquals(FocusPhase.FOCUS, machine.state.phase)
        assertEquals("25:00", FocusTimerStateMachine.formatTime(machine.state.remainingMs))
    }
}
