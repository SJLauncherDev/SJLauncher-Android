package com.eka.sjlauncher;

import android.content.Context;
import android.system.Os;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;

public final class HorizonSessionWriter {

    private HorizonSessionWriter() {
    }

    public static File write(
            Context context,
            String accountId,
            String username,
            String uuid,
            String xuid
    ) throws IOException {

        if (context == null
                || accountId == null
                || accountId.trim().isEmpty()
                || username == null
                || username.trim().isEmpty()
                || uuid == null
                || uuid.trim().isEmpty()) {
            throw new IOException("Minecraft account information is incomplete.");
        }

        // Retrieve the existing encrypted Minecraft access token.
        String accessToken;

try {
    accessToken = SecureTokenStore.get(
            context,
            accountId.trim()
    );
} catch (Exception error) {
    throw new IOException(
            "Unable to retrieve Minecraft access token.",
            error
    );
}

        if (accessToken == null || accessToken.trim().isEmpty()) {
            throw new IOException("Minecraft access token is unavailable. Please sign in again.");
        }

        File directory = new File(
                new File(context.getFilesDir(), "horizon"),
                "host-sessions"
        );

        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Cannot create Horizon session directory.");
        }

        byte[] random = new byte[12];
        new SecureRandom().nextBytes(random);

        StringBuilder filename = new StringBuilder("session-");
        for (byte value : random) {
            filename.append(
                    String.format(Locale.ROOT, "%02x", value & 0xff)
            );
        }
        filename.append(".json");

        File sessionFile = new File(directory, filename.toString());

        JSONObject session = new JSONObject();

        try {
            session.put("name", username.trim());
            session.put("uuid", uuid.trim());
            session.put("access_token", accessToken);
            session.put("user_type", "msa");

            if (xuid != null && !xuid.trim().isEmpty()) {
                session.put("xuid", xuid.trim());
            }

        } catch (JSONException error) {
            throw new IOException("Could not create Horizon session data.", error);
        }

        if (!sessionFile.createNewFile()) {
            throw new IOException("Could not create a unique Horizon session file.");
        }

        try {
            // The Horizon engine requires owner-only session file permissions.
            Os.chmod(sessionFile.getAbsolutePath(), 0600);

            byte[] data = session.toString().getBytes(StandardCharsets.UTF_8);

            try (FileOutputStream output = new FileOutputStream(sessionFile)) {
                output.write(data);
                output.flush();
                output.getFD().sync();
            }

            return sessionFile;

        } catch (Throwable error) {
            // Remove an incomplete session file.
            //noinspection ResultOfMethodCallIgnored
            sessionFile.delete();

            if (error instanceof IOException) {
                throw (IOException) error;
            }

            throw new IOException("Could not securely write Horizon session.", error);
        }
    }
}
