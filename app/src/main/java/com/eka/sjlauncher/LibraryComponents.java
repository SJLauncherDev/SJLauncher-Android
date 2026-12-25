package com.eka.sjlauncher;

public class LibraryComponents {

    private final String groupId;
    private final String artifactId;
    private final String version;
    private final String classifier;
    private final String extension;

    public LibraryComponents(
            String groupId,
            String artifactId,
            String version,
            String classifier,
            String extension) {

        if (groupId == null || groupId.isEmpty()
                || artifactId == null || artifactId.isEmpty()
                || version == null || version.isEmpty()) {
            throw new IllegalArgumentException(
                    "Invalid library components");
        }

        this.groupId = groupId;
        this.artifactId = artifactId;
        this.version = version;
        this.classifier = classifier;
        this.extension = extension == null || extension.isEmpty()
                ? "jar" : extension;
    }

    public String getGroupId() {
        return groupId;
    }

    public String getArtifactId() {
        return artifactId;
    }

    public String getVersion() {
        return version;
    }

    public String getClassifier() {
        return classifier;
    }

    public String getExtension() {
        return extension;
    }

    public String getDescriptor() {

        String result = groupId + ":"
                + artifactId + ":"
                + version;

        if (classifier != null && !classifier.isEmpty()) {
            result += ":" + classifier;
        }

        if (!"jar".equals(extension)) {
            result += "@" + extension;
        }

        return result;
    }

    public String toPath() {

        String fileName = artifactId + "-" + version;

        if (classifier != null && !classifier.isEmpty()) {
            fileName += "-" + classifier;
        }

        fileName += "." + extension;

        return groupId.replace('.', '/')
                + "/" + artifactId
                + "/" + version
                + "/" + fileName;
    }

    public static LibraryComponents fromDescriptor(
            String descriptor) {

        if (descriptor == null || descriptor.isEmpty()) {
            throw new IllegalArgumentException(
                    "Descriptor cannot be empty");
        }

        String[] parts = descriptor.split(":", 4);

        if (parts.length != 3 && parts.length != 4) {
            throw new IllegalArgumentException(
                    "Artifact name is malformed");
        }

        String extension = "jar";

        int last = parts.length - 1;

        String[] extensionParts =
                parts[last].split("@", -1);

        if (extensionParts.length == 2) {

            if (extensionParts[1].isEmpty()) {
                throw new IllegalArgumentException(
                        "Invalid extension");
            }

            parts[last] = extensionParts[0];
            extension = extensionParts[1];

        } else if (extensionParts.length > 2) {

            throw new IllegalArgumentException(
                    "Artifact name is malformed");
        }

        return new LibraryComponents(
                parts[0].replace('\\', '/'),
                parts[1],
                parts[2],
                parts.length == 4 ? parts[3] : null,
                extension
        );
    }

    @Override
    public String toString() {
        return getDescriptor();
    }
}
