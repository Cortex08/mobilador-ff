package com.mobilador.ff.domain.engine

import com.mobilador.ff.Assert
import com.mobilador.ff.Before
import com.mobilador.ff.Test
import com.mobilador.ff.domain.model.SessionState

class SessionManagerTest {

    private lateinit var sm: SessionStateMachine

    @Before
    fun setUp() {
        sm = SessionStateMachine()
    }

    // --- SessionStateMachine ---

    @Test
    fun initialStateIsIdle() {
        Assert.assertEquals(SessionState.IDLE, sm.state)
    }

    @Test
    fun canTransitionIdleToDeviceConnected() {
        Assert.assertTrue(sm.canTransition(SessionState.DEVICE_CONNECTED))
    }

    @Test
    fun cannotTransitionIdleToActive() {
        Assert.assertFalse(sm.canTransition(SessionState.ACTIVE))
    }

    @Test
    fun transitionIdleToDeviceConnected() {
        val ok = sm.transitionTo(SessionState.DEVICE_CONNECTED)
        Assert.assertTrue(ok)
        Assert.assertEquals(SessionState.DEVICE_CONNECTED, sm.state)
    }

    @Test
    fun invalidTransitionReturnsFalse() {
        val ok = sm.transitionTo(SessionState.ACTIVE)
        Assert.assertFalse(ok)
        Assert.assertEquals(SessionState.IDLE, sm.state)
    }

    @Test
    fun fullLadderUpToActive() {
        Assert.assertTrue(sm.transitionTo(SessionState.DEVICE_CONNECTED))
        Assert.assertTrue(sm.transitionTo(SessionState.CONFIGURING))
        Assert.assertTrue(sm.transitionTo(SessionState.READY))
        Assert.assertTrue(sm.transitionTo(SessionState.ACTIVE))
        Assert.assertEquals(SessionState.ACTIVE, sm.state)
    }

    @Test
    fun activeCanPause() {
        sm.transitionTo(SessionState.DEVICE_CONNECTED)
        sm.transitionTo(SessionState.CONFIGURING)
        sm.transitionTo(SessionState.READY)
        sm.transitionTo(SessionState.ACTIVE)
        Assert.assertTrue(sm.canTransition(SessionState.PAUSED))
        sm.transitionTo(SessionState.PAUSED)
        Assert.assertEquals(SessionState.PAUSED, sm.state)
    }

    @Test
    fun pausedCanResume() {
        sm.transitionTo(SessionState.DEVICE_CONNECTED)
        sm.transitionTo(SessionState.CONFIGURING)
        sm.transitionTo(SessionState.READY)
        sm.transitionTo(SessionState.ACTIVE)
        sm.transitionTo(SessionState.PAUSED)
        Assert.assertTrue(sm.canTransition(SessionState.ACTIVE))
        sm.transitionTo(SessionState.ACTIVE)
        Assert.assertEquals(SessionState.ACTIVE, sm.state)
    }

    @Test
    fun anyStateCanGoToError() {
        sm.transitionTo(SessionState.DEVICE_CONNECTED)
        Assert.assertTrue(sm.canTransition(SessionState.ERROR))
        sm.transitionTo(SessionState.ERROR)
        Assert.assertEquals(SessionState.ERROR, sm.state)
    }

    @Test
    fun errorCanGoToIdle() {
        sm.transitionTo(SessionState.DEVICE_CONNECTED)
        sm.transitionTo(SessionState.ERROR)
        Assert.assertTrue(sm.canTransition(SessionState.IDLE))
        sm.transitionTo(SessionState.IDLE)
        Assert.assertEquals(SessionState.IDLE, sm.state)
    }

    @Test
    fun readyCanGoToStopped() {
        sm.transitionTo(SessionState.DEVICE_CONNECTED)
        sm.transitionTo(SessionState.CONFIGURING)
        sm.transitionTo(SessionState.READY)
        Assert.assertTrue(sm.canTransition(SessionState.STOPPED))
        sm.transitionTo(SessionState.STOPPED)
        Assert.assertEquals(SessionState.STOPPED, sm.state)
    }

    @Test
    fun stoppedCanGoToIdle() {
        sm.transitionTo(SessionState.DEVICE_CONNECTED)
        sm.transitionTo(SessionState.STOPPED)
        Assert.assertTrue(sm.canTransition(SessionState.IDLE))
    }

    @Test
    fun listenerCalledOnTransition() {
        var received: SessionState? = null
        sm.addListener { _, new -> received = new }
        sm.transitionTo(SessionState.DEVICE_CONNECTED)
        Assert.assertEquals(SessionState.DEVICE_CONNECTED, received)
    }

    @Test
    fun listenerNotCalledOnInvalidTransition() {
        var called = false
        sm.addListener { _, _ -> called = true }
        sm.transitionTo(SessionState.ACTIVE) // invalid from IDLE
        Assert.assertFalse(called)
    }

    // --- SessionCoordinator ---

    @Test
    fun coordinatorStartsIdle() {
        val coord = SessionCoordinator()
        Assert.assertEquals(SessionState.IDLE, coord.state)
    }

    @Test
    fun onDevicesChangedWithUsableGoesToDeviceConnected() {
        val coord = SessionCoordinator()
        coord.onDevicesChanged(hasUsablePeripheral = true)
        Assert.assertEquals(SessionState.DEVICE_CONNECTED, coord.state)
    }

    @Test
    fun onDevicesChangedWithNoneStaysIdle() {
        val coord = SessionCoordinator()
        coord.onDevicesChanged(hasUsablePeripheral = false)
        Assert.assertEquals(SessionState.IDLE, coord.state)
    }

    @Test
    fun onProfileReadyGoesToConfiguring() {
        val coord = SessionCoordinator()
        coord.onDevicesChanged(hasUsablePeripheral = true)
        coord.onProfileReady(true)
        Assert.assertEquals(SessionState.CONFIGURING, coord.state)
    }

    @Test
    fun onServiceAvailabilityGoesToReady() {
        val coord = SessionCoordinator()
        coord.onDevicesChanged(hasUsablePeripheral = true)
        coord.onProfileReady(true)
        coord.onServiceAvailability(available = true)
        Assert.assertEquals(SessionState.READY, coord.state)
    }

    @Test
    fun startGoesToActive() {
        val coord = SessionCoordinator()
        coord.onDevicesChanged(hasUsablePeripheral = true)
        coord.onProfileReady(true)
        coord.onServiceAvailability(available = true)
        val ok = coord.start()
        Assert.assertTrue("start ok", ok)
        Assert.assertEquals(SessionState.ACTIVE, coord.state)
    }

    @Test
    fun pauseAndResume() {
        val coord = SessionCoordinator()
        coord.onDevicesChanged(hasUsablePeripheral = true)
        coord.onProfileReady(true)
        coord.onServiceAvailability(available = true)
        coord.start()
        coord.pause()
        Assert.assertEquals(SessionState.PAUSED, coord.state)
        coord.resume()
        Assert.assertEquals(SessionState.ACTIVE, coord.state)
    }

    @Test
    fun stopGoesToIdleViaReconcile() {
        val coord = SessionCoordinator()
        coord.onDevicesChanged(hasUsablePeripheral = true)
        coord.onProfileReady(true)
        coord.onServiceAvailability(available = true)
        coord.start()
        val ok = coord.stop(SessionEndReason.USER_STOPPED)
        Assert.assertTrue("stop ok", ok)
        // stop() faz STOPPED → IDLE → reconcile sobe de volta para READY
        // porque as condições (device, profile, service) continuam atendidas
        Assert.assertEquals(SessionState.READY, coord.state)
    }

    @Test
    fun failGoesToError() {
        val coord = SessionCoordinator()
        coord.onDevicesChanged(hasUsablePeripheral = true)
        coord.fail("teste de erro")
        Assert.assertEquals(SessionState.ERROR, coord.state)
    }

    @Test
    fun acknowledgeErrorReconciles() {
        val coord = SessionCoordinator()
        coord.onDevicesChanged(hasUsablePeripheral = true)
        coord.fail("teste")
        coord.acknowledgeError()
        // Após reconhecer erro: IDLE → reconcile com deviceConnected = true → DEVICE_CONNECTED
        Assert.assertEquals(SessionState.DEVICE_CONNECTED, coord.state)
    }

    @Test
    fun deviceDisconnectDuringActivePauses() {
        val coord = SessionCoordinator()
        coord.onDevicesChanged(hasUsablePeripheral = true)
        coord.onProfileReady(true)
        coord.onServiceAvailability(available = true)
        coord.start()
        Assert.assertEquals(SessionState.ACTIVE, coord.state)
        // Dispositivo desconecta → PAUSED
        coord.onDevicesChanged(hasUsablePeripheral = false)
        Assert.assertEquals(SessionState.PAUSED, coord.state)
    }

    @Test
    fun autoResumeOnReconnect() {
        val coord = SessionCoordinator(autoResumeOnReconnect = true)
        coord.onDevicesChanged(hasUsablePeripheral = true)
        coord.onProfileReady(true)
        coord.onServiceAvailability(available = true)
        coord.start()
        coord.onDevicesChanged(hasUsablePeripheral = false) // pausa
        Assert.assertEquals(SessionState.PAUSED, coord.state)
        coord.onDevicesChanged(hasUsablePeripheral = true) // reconecta → retoma
        Assert.assertEquals(SessionState.ACTIVE, coord.state)
    }
}
