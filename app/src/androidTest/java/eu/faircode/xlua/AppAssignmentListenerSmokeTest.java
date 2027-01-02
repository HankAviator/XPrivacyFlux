package eu.faircode.xlua;

import eu.faircode.xlua.x.xlua.hook.AppXpPacket;
import eu.faircode.xlua.x.xlua.hook.IAssignListener;

import org.junit.Test;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.assertEquals;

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
}
