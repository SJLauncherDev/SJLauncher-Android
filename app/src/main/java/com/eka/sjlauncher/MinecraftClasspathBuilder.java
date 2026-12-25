package com.eka.sjlauncher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Set;

public final class MinecraftClasspathBuilder {

    private MinecraftClasspathBuilder() {
    }

    public static String build(
            JSONObject metadata,
            File librariesDirectory,
            File clientJar
    ) throws Exception {

        if (metadata == null) {
            throw new IllegalArgumentException(
                    "Minecraft metadata is null.");
        }

        if (librariesDirectory == null || clientJar == null) {
            throw new IllegalArgumentException(
                    "Library or client JAR path is null.");
        }

        if (!librariesDirectory.isDirectory()) {
            throw new IOException(
                    "Libraries directory missing: "
                            + librariesDirectory.getAbsolutePath());
        }

        if (!clientJar.isFile()) {
            throw new IOException(
                    "Minecraft client JAR missing: "
                            + clientJar.getAbsolutePath());
        }

        Set<String> entries = new LinkedHashSet<>();

        JSONArray libraries =
                metadata.optJSONArray("libraries");

        if (libraries != null) {

            for (int i = 0; i < libraries.length(); i++) {

                JSONObject library =
                        libraries.optJSONObject(i);

                if (library == null || !isAllowed(library)) {
                    continue;
                }

                JSONObject downloads =
                        library.optJSONObject("downloads");

                JSONObject artifact = downloads == null
                        ? null
                        : downloads.optJSONObject("artifact");

                JSONObject classifiers = downloads == null
                        ? null
                        : downloads.optJSONObject("classifiers");

                String libraryName =
                        library.optString("name", "unknown library");

                String relativePath = null;

                /*
                 * Only explicitly declared normal artifacts
                 * belong in the Java classpath.
                 */
                if (artifact != null) {

                    relativePath = artifact.optString(
                            "path", "").trim();
                }

                /*
                 * Classifier-only libraries are not normal
                 * Java classpath dependencies.
                 */
                if (relativePath == null
                        || relativePath.isEmpty()) {

                    boolean hasClassifiers =
                            classifiers != null
                                    && classifiers.length() > 0;

                    boolean hasLegacyNatives =
                            library.optJSONObject("natives") != null;

                    if (hasClassifiers || hasLegacyNatives) {
                        continue;
                    }

                    /*
                     * Legacy Fabric lwjgl-platform publishes
                     * no unclassified default JAR.
                     */
                    if (isLwjglPlatform(library)) {

                        android.util.Log.i(
                                "MinecraftClasspathBuilder",
                                "Skipping lwjgl-platform: "
                                        + libraryName
                        );

                        continue;
                    }

                    relativePath = pathFromCoordinate(
                            libraryName
                    );
                }

                if (relativePath == null
                        || relativePath.trim().isEmpty()) {

                    throw new IOException(
                            "Library artifact path missing: "
                                    + libraryName);
                }

                File jar = resolveLibraryFile(
                        librariesDirectory,
                        relativePath
                );

                if (!jar.isFile()) {
                    throw new IOException(
                            "Required library is missing: "
                                    + jar.getAbsolutePath());
                }

                entries.add(jar.getAbsolutePath());
            }
        }

        // Minecraft client JAR must be included.
        entries.add(clientJar.getAbsolutePath());

        return join(entries);
    }

    private static boolean isLwjglPlatform(JSONObject library) {

        if (library == null) {
            return false;
        }

        String coordinate =
                library.optString("name", "").trim();

        if (coordinate.isEmpty()) {
            return false;
        }

        int at = coordinate.lastIndexOf('@');

        if (at >= 0) {
            coordinate = coordinate.substring(0, at);
        }

        String[] parts = coordinate.split(":");

        return parts.length >= 3
                && "org.lwjgl.lwjgl".equals(parts[0])
                && "lwjgl-platform".equals(parts[1]);
    }

    private static File resolveLibraryFile(
            File librariesDirectory,
            String relativePath
    ) throws Exception {

        File jar = new File(
                librariesDirectory,
                relativePath
        );

        String root =
                librariesDirectory.getCanonicalPath()
                        + File.separator;

        String resolved = jar.getCanonicalPath();

        if (!resolved.startsWith(root)) {
            throw new IOException(
                    "Invalid library path: " + relativePath);
        }

        return jar;
    }

    private static boolean isAllowed(JSONObject library) {
        return MinecraftLibraryRules.isAllowed(library);
    }

    private static String pathFromCoordinate(
            String coordinate
    ) {

        if (coordinate == null
                || coordinate.trim().isEmpty()) {
            return null;
        }

        String[] extensionParts =
                coordinate.split("@", 2);

        String[] parts =
                extensionParts[0].split(":");

        if (parts.length < 3 || parts.length > 4) {
            return null;
        }

        String extension = extensionParts.length == 2
                ? extensionParts[1]
                : "jar";

        String groupPath =
                parts[0].replace('.', '/');

        String artifact = parts[1];
        String version = parts[2];

        String classifier = parts.length == 4
                ? "-" + parts[3]
                : "";

        return groupPath + "/"
                + artifact + "/"
                + version + "/"
                + artifact + "-"
                + version
                + classifier
                + "." + extension;
    }

    private static String join(Set<String> entries) {

        StringBuilder result = new StringBuilder();

        for (String entry : entries) {

            if (result.length() > 0) {
                result.append(File.pathSeparator);
            }

            result.append(entry);
        }

        return result.toString();
    }
}
