package eu.faircode.xlua;

import eu.faircode.xlua.x.xlua.hook.AppXpPacket;
import eu.faircode.xlua.x.xlua.hook.IAssignListener;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Exercises listener ownership without touching a real app or assignment bridge. */
public class AppAssignmentListenerSmokeTest {
    @Test public void recycledListenerCannotReceiveCallbacksOrClearNewOwner() {
        AppXpPacket app = new AppXpPacket();
        AtomicInteger oldCalls = new AtomicInteger();
        AtomicInteger newCalls = new AtomicInteger();
        IAssignListener old = (context, group, assigned) -> oldCalls.incrementAndGet();
        IAssignListener replacement = (context, group, assigned) -> newCalls.incrementAndGet();

        app.setListener(old);
        app.setAssigned(null, "group", true);
        app.clearListener(old);
        app.setAssigned(null, "group", false);
        assertEquals(1, oldCalls.get());

        app.setListener(replacement);
        app.clearListener(old);
        app.setAssigned(null, "group", true);
        assertEquals(1, newCalls.get());
        app.clearListener(replacement);
        app.setAssigned(null, "group", false);
        assertEquals(1, newCalls.get());
    }
    @Test public void unchangedRefreshRebindsListenerWhenPacketIdentityChanges() {
        AdapterApp adapter = new AdapterApp(
                InstrumentationRegistry.getInstrumentation().getTargetContext());
        try {
            AppXpPacket first = new AppXpPacket();
            first.packageName = "fixture.app";
            first.uid = 12345;
            AppXpPacket second = new AppXpPacket();
            second.packageName = first.packageName;
            second.uid = first.uid;
            AdapterApp.AppDiffCallback refresh = adapter.new AppDiffCallback(false,
                    Collections.singletonList(first), Collections.singletonList(second));
            assertTrue(refresh.areItemsTheSame(0, 0));
            assertFalse(refresh.areContentsTheSame(0, 0));

            AdapterApp.AppDiffCallback filter = adapter.new AppDiffCallback(false,
                    Collections.singletonList(second), Collections.singletonList(second));
            assertTrue(filter.areContentsTheSame(0, 0));
        } finally {
            adapter.dispose();
        }
    }
}
