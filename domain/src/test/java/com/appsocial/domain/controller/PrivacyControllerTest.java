package com.appsocial.domain.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.appsocial.domain.common.Callback;
import com.appsocial.domain.common.Clock;
import com.appsocial.domain.common.Subscription;
import com.appsocial.domain.model.DeviceCapabilities;
import com.appsocial.domain.model.PrivacyState;
import com.appsocial.domain.model.SensorSample;
import com.appsocial.domain.port.SensorPort;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class PrivacyControllerTest {

    private static final class FakeClock implements Clock {
        long now = 1_000L;

        @Override
        public long nowMillis() {
            return now;
        }
    }

    private static final class FakeSensorPort implements SensorPort {
        Callback<SensorSample> privacyObserver;

        @Override
        public Subscription observePrivacySensors(Callback<SensorSample> observer) {
            this.privacyObserver = observer;
            return () -> this.privacyObserver = null;
        }

        @Override
        public Subscription observeLightSensor(Callback<SensorSample> observer) {
            return Subscription.NO_OP;
        }

        void emit(SensorSample sample) {
            if (privacyObserver != null) {
                privacyObserver.onComplete(sample);
            }
        }
    }

    private static final class FakeScheduler implements PrivacyController.DelayScheduler {
        final List<Runnable> scheduledTasks = new ArrayList<>();

        @Override
        public Subscription schedule(long delayMillis, Runnable task) {
            scheduledTasks.add(task);
            return () -> scheduledTasks.remove(task);
        }

        void runAll() {
            List<Runnable> copy = new ArrayList<>(scheduledTasks);
            scheduledTasks.clear();
            for (Runnable r : copy) {
                r.run();
            }
        }
    }

    @Test
    public void proximityAndFaceDownTriggerImmediateProtection_andDebounceReveal() {
        FakeClock clock = new FakeClock();
        FakeSensorPort sensorPort = new FakeSensorPort();
        FakeScheduler scheduler = new FakeScheduler();
        DeviceCapabilities caps = new DeviceCapabilities(true, true, true, true, true, true);

        PrivacyController controller = new PrivacyController(sensorPort, caps, clock, scheduler, 120L);
        controller.start();

        // Starts PROTECTED until initial safe sample arrives (Section 4.2.4)
        assertEquals(PrivacyState.PROTECTED, controller.getCurrentState());
        assertNull(controller.getCapabilityNotice());

        // First safe reading reveals immediately
        sensorPort.emit(SensorSample.proximity(false, clock.now));
        assertEquals(PrivacyState.VISIBLE, controller.getCurrentState());

        // Proximity covered -> immediate PROTECTED
        clock.now += 10;
        sensorPort.emit(SensorSample.proximity(true, clock.now));
        assertEquals(PrivacyState.PROTECTED, controller.getCurrentState());

        // Proximity uncovered -> still PROTECTED until 120ms elapsed
        clock.now += 20;
        sensorPort.emit(SensorSample.proximity(false, clock.now));
        assertEquals(PrivacyState.PROTECTED, controller.getCurrentState());

        clock.now += 120;
        scheduler.runAll();
        assertEquals(PrivacyState.VISIBLE, controller.getCurrentState());

        // Face-down accelerometer fusion triggers PROTECTED even when proximity is far
        for (int i = 0; i < 6; i++) {
            clock.now += 20;
            sensorPort.emit(SensorSample.accelerometer(0f, 0f, -9.8f, clock.now));
        }
        assertEquals(PrivacyState.PROTECTED, controller.getCurrentState());
    }

    @Test
    public void missingPrivacySensorsDegradeGracefullyWithNoticeAndManualToggle() {
        FakeClock clock = new FakeClock();
        FakeSensorPort sensorPort = new FakeSensorPort();
        DeviceCapabilities noSensors = new DeviceCapabilities(true, false, true, false, false, false);

        PrivacyController controller = new PrivacyController(sensorPort, noSensors, clock, null);
        controller.start();

        assertEquals(PrivacyState.VISIBLE, controller.getCurrentState());
        assertNotNull(controller.getCapabilityNotice());

        controller.setManualProtected(true);
        assertEquals(PrivacyState.PROTECTED, controller.getCurrentState());

        controller.setManualProtected(false);
        clock.now += 200;
        controller.setManualProtected(false);
        assertEquals(PrivacyState.VISIBLE, controller.getCurrentState());

        // ISSUE-04: Leaving screen via stop() resets manual lock so re-entry starts unlocked
        controller.setManualProtected(true);
        assertEquals(PrivacyState.PROTECTED, controller.getCurrentState());
        controller.stop();
        controller.start();
        assertEquals(PrivacyState.VISIBLE, controller.getCurrentState());
    }
}
