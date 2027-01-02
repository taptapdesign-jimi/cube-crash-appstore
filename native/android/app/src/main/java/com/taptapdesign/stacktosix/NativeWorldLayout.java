package com.taptapdesign.stacktosix;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class NativeWorldLayout {
    static {
        System.loadLibrary("StackToSixAndroidRuntime");
    }

    private NativeWorldLayout() {}

    record Prepared(JSONObject snapshot, AmbientSession ambient) {}

    static final class AmbientSession implements AutoCloseable {
        private long handle;
        private final int world;

        AmbientSession(long handle, int world) {
            this.handle = handle;
            this.world = world;
        }

        synchronized JSONArray next(double top, double bottom, int mask) throws JSONException {
            if (handle == 0) return null;
            byte[] data = nextAmbient(handle, world, top, bottom, mask);
            return data == null ? null : new JSONArray(new String(data, StandardCharsets.UTF_8));
        }

        @Override public synchronized void close() {
            if (handle == 0) return;
            releaseAmbient(handle);
            handle = 0;
        }
    }

    static Prepared load(Context context, int world, double width, double height,
                           String saveDirectory, int returnBoard)
            throws IOException, JSONException {
        try (InputStream source = context.getAssets().open("world-layout.json")) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int count;
            while ((count = source.read(chunk)) != -1) {
                buffer.write(chunk, 0, count);
            }
            long[] handle = new long[1];
            byte[] result = project(buffer.toByteArray(), world, width, height, saveDirectory, returnBoard, handle);
            if (result == null || handle[0] == 0) throw new IOException("Unable to project the release world layout");
            AmbientSession ambient = new AmbientSession(handle[0], world);
            try {
                return new Prepared(new JSONObject(new String(result, StandardCharsets.UTF_8)), ambient);
            } catch (JSONException invalid) {
                ambient.close();
                throw invalid;
            }
        }
    }

    private static native byte[] project(byte[] authoredLayout, int world, double width, double height,
                                         String saveDirectory, int returnBoard, long[] ambientHandle);

    private static native byte[] nextAmbient(long handle, int world, double top, double bottom, int mask);
    private static native void releaseAmbient(long handle);

    static native long arcadeStage(int columns, long seed, int variant, String saveDirectory,
                                   boolean restarting, boolean tablet);

    static native String journeyBackpack(String saveDirectory, int world);

    static native boolean markJourneyBackpackRead(String saveDirectory, String idsJSON);

    static native String arcadeBox(String saveDirectory);

    static native String arcadeCard(int variant, String saveDirectory);

    static native String developerCommand(String directory, String request);

    static native boolean tutorialFarewell(String saveDirectory, boolean acknowledge);

    static native String completedCounts(String saveDirectory);
}
