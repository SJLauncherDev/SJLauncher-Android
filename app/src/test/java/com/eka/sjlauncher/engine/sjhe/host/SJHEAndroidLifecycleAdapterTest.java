package com.eka.sjlauncher.engine.sjhe.host;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class SJHEAndroidLifecycleAdapterTest {
    private static final class RecordingListener
            implements SJHEAndroidLifecycleAdapter.Listener {
        final List<String> events = new ArrayList<>();
        @Override public void onHostStart() { events.add("start"); }
        @Override public void onHostResume() { events.add("resume"); }
        @Override public void onHostPause() { events.add("pause"); }
        @Override public void onHostStop() { events.add("stop"); }
        @Override public void onHostDestroy() { events.add("destroy"); }
    }

    @Test public void lifecycleCallbacksAreOrderedAndDuplicateSafe() {
        RecordingListener listener = new RecordingListener();
        SJHEAndroidLifecycleAdapter adapter = new SJHEAndroidLifecycleAdapter(listener);

        adapter.onStart();
        adapter.onStart();
        adapter.onResume();
        adapter.onResume();
        adapter.onPause();
        adapter.onPause();
        adapter.onStop();
        adapter.onDestroy();
        adapter.onDestroy();

        assertEquals(Arrays.asList("start", "resume", "pause", "stop", "destroy"),
                listener.events);
        assertEquals(SJHEAndroidLifecycleAdapter.State.DESTROYED, adapter.getState());
    }

    @Test public void resumeAfterStopRestartsHostBeforeResume() {
        RecordingListener listener = new RecordingListener();
        SJHEAndroidLifecycleAdapter adapter = new SJHEAndroidLifecycleAdapter(listener);

        adapter.onStart();
        adapter.onStop();
        adapter.onResume();

        assertEquals(Arrays.asList("start", "stop", "start", "resume"), listener.events);
        assertEquals(SJHEAndroidLifecycleAdapter.State.RESUMED, adapter.getState());
    }

    @Test(expected = IllegalStateException.class)
    public void callbacksAfterDestroyAreRejected() {
        SJHEAndroidLifecycleAdapter adapter =
                new SJHEAndroidLifecycleAdapter(new RecordingListener());
        adapter.onDestroy();
        adapter.onResume();
    }
}
