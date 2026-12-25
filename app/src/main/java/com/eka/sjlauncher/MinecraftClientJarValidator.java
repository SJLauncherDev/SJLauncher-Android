package com.eka.sjlauncher;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Locale;

public final class MinecraftClientJarValidator {

    private MinecraftClientJarValidator() {
    }

    public static final class ValidationResult {
        public final boolean valid;
        public final String message;
        public final File clientJar;

        ValidationResult(boolean valid, String message, File clientJar) {
            this.valid = valid;
            this.message = message;
            this.clientJar = clientJar;
        }
    }

    /**
     * Checks that the client JAR exists and matches the metadata's
     * expected size and SHA-1 when those values are supplied.
     *
     * This validates the file only. It does not download the JAR.
     */
    public static ValidationResult validate(
            File clientJar,
            JSONObject versionMetadata
    ) {

        if (clientJar == null) {
            return failure("Client JAR path is missing.", null);
        }

        if (!clientJar.isFile()) {
            return failure(
                    "Minecraft client JAR was not found: "
                            + clientJar.getAbsolutePath(),
                    clientJar
            );
        }

        if (clientJar.length() <= 0) {
            return failure("Minecraft client JAR is empty.", clientJar);
        }

        if (versionMetadata == null) {
            return failure("Version metadata is missing.", clientJar);
        }

        JSONObject downloads = versionMetadata.optJSONObject("downloads");
        JSONObject client = downloads == null
                ? null : downloads.optJSONObject("client");

        if (client == null) {
            return failure(
                    "Version metadata has no downloads.client entry.",
                    clientJar
            );
        }

        long expectedSize = client.optLong("size", -1L);

        if (expectedSize >= 0 && clientJar.length() != expectedSize) {
            return failure(
                    "Client JAR size mismatch. Expected "
                            + expectedSize + " bytes, found "
                            + clientJar.length() + " bytes.",
                    clientJar
            );
        }

        String expectedSha1 = client.optString("sha1", "")
                .toLowerCase(Locale.ROOT);

        if (!expectedSha1.isEmpty()) {
            if (!expectedSha1.matches("[0-9a-f]{40}")) {
                return failure(
                        "Version metadata contains an invalid client SHA-1.",
                        clientJar
                );
            }

            try {
                String actualSha1 = sha1(clientJar);

                if (!expectedSha1.equals(actualSha1)) {
                    return failure(
                            "Client JAR SHA-1 does not match the version metadata.",
                            clientJar
                    );
                }
            } catch (IOException e) {
                return failure(
                        "Could not read client JAR: " + e.getMessage(),
                        clientJar
                );
            }
        }

        return new ValidationResult(
                true,
                "Client JAR passed the available metadata checks.",
                clientJar
        );
    }

    private static ValidationResult failure(String message, File file) {
        return new ValidationResult(false, message, file);
    }

    private static String sha1(File file) throws IOException {
        final MessageDigest digest;

        try {
            digest = MessageDigest.getInstance("SHA-1");
        } catch (Exception e) {
            throw new IOException("SHA-1 is unavailable.", e);
        }

        try (InputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[16384];
            int count;

            while ((count = input.read(buffer)) != -1) {
                digest.update(buffer, 0, count);
            }
        }

        byte[] bytes = digest.digest();
        StringBuilder result = new StringBuilder(bytes.length * 2);

        for (byte value : bytes) {
            result.append(String.format(
                    Locale.ROOT, "%02x", value & 0xff
            ));
        }

        return result.toString();
    }
}
