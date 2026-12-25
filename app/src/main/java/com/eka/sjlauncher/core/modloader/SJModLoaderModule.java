package com.eka.sjlauncher.core.modloader;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.charset.StandardCharsets;

import com.eka.sjlauncher.FabricInstallActivity;
import com.eka.sjlauncher.ForgeInstallActivity;
import com.eka.sjlauncher.ForgeLikeInstaller;
import com.eka.sjlauncher.NeoForgeInstallActivity;
import com.eka.sjlauncher.OptiFineInstallActivity;
import com.eka.sjlauncher.QuiltInstallActivity;

/**
 * Mod-loader orchestration boundary.
 *
 * Loader-specific metadata/UI stays in its existing screen; the actual
 * Forge-family installation remains in ForgeLikeInstaller, which owns the
 * isolated installer process and profile validation.
 */
public final class SJModLoaderModule {
    public enum Loader {
        FABRIC, FORGE, NEOFORGE, OPTIFINE, QUILT
    }


    public static final class LoaderProfileResult {
        public final String instanceName;
        public final String profileId;
        public final File profileJson;

        LoaderProfileResult(String instanceName, String profileId, File profileJson) {
            this.instanceName = instanceName;
            this.profileId = profileId;
            this.profileJson = profileJson;
        }
    }

    /** Prepare the vanilla base version before installing a Fabric-family profile. */
    public static void prepareBaseMinecraft(Context context, String minecraftVersion,
            ForgeLikeInstaller.ProgressListener listener) throws Exception {
        if (context == null) throw new IllegalArgumentException("Context is required.");
        ForgeLikeInstaller.prepareBaseMinecraft(
                context.getApplicationContext(), minecraftVersion, listener);
    }

    /**
     * Persist and register a Fabric/Quilt/Legacy Fabric profile through the
     * common instance store. Network metadata retrieval remains in the UI
     * workflow; this method owns profile validation and durable registration.
     */
    public static synchronized LoaderProfileResult saveMavenLoaderProfile(Context context,
            Loader loader, String minecraftVersion, String loaderVersion,
            JSONObject profile) throws Exception {
        if (context == null || loader == null || profile == null) {
            throw new IllegalArgumentException("Loader profile arguments are missing.");
        }
        if (loader != Loader.FABRIC && loader != Loader.QUILT) {
            throw new IllegalArgumentException("Only Fabric-family JSON profiles are supported.");
        }
        String mc = cleanVersion(minecraftVersion, "Minecraft version");
        String lv = cleanVersion(loaderVersion, "Loader version");
        String prefix = loader == Loader.QUILT ? "quilt-loader-" : "fabric-loader-";
        String profileId = profile.optString("id", "").trim();
        if (profileId.isEmpty()) profileId = prefix + lv + "-" + mc;
        com.eka.sjlauncher.MinecraftInstanceStore.validateProfileId(profileId);
        profile.put("id", profileId);
        profile.put("inheritsFrom", mc);

        Context app = context.getApplicationContext();
        if (app == null) app = context;
        File gameDir = new File(app.getFilesDir(), ".minecraft").getCanonicalFile();
        File versionsDir = new File(gameDir, "versions").getCanonicalFile();
        File profileDir = new File(versionsDir, profileId).getCanonicalFile();
        if (!profileDir.getPath().startsWith(versionsDir.getPath() + File.separator)) {
            throw new java.io.IOException("Loader profile path escapes versions directory.");
        }
        if (!profileDir.isDirectory() && !profileDir.mkdirs()) {
            throw new java.io.IOException("Cannot create loader profile directory: "
                    + profileDir.getAbsolutePath());
        }
        File profileFile = new File(profileDir, profileId + ".json");
        File temporary = new File(profileDir, profileId + ".json.tmp");
        try (FileOutputStream output = new FileOutputStream(temporary)) {
            output.write(profile.toString(2).getBytes(StandardCharsets.UTF_8));
            output.flush();
            output.getFD().sync();
        }
        try {
            // Replace the profile in one filesystem operation. Deleting the
            // previous JSON before rename could leave an installed instance
            // with no launch profile if the final rename failed.
            Files.move(temporary.toPath(), profileFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
            Files.move(temporary.toPath(), profileFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
        } finally {
            if (temporary.exists() && !temporary.delete()) {
                android.util.Log.w("SJModLoaderModule",
                        "Could not remove temporary loader profile: "
                                + temporary.getAbsolutePath());
            }
        }

        String type = loader == Loader.QUILT ? "Quilt" : "Fabric";
        String instanceName = type + " " + mc;
        JSONObject instance = new JSONObject();
        instance.put("name", instanceName);
        instance.put("version", profileId);
        instance.put("instance_version", mc);
        instance.put("type", type);
        instance.put("loader_version", lv);
        instance.put("profile_json", profileFile.getCanonicalPath());
        com.eka.sjlauncher.MinecraftInstanceStore.saveJavaInstance(app, instance);
        return new LoaderProfileResult(instanceName, profileId, profileFile);
    }

    private static String cleanVersion(String value, String label) {
        String cleaned = value == null ? "" : value.trim();
        if (!cleaned.matches("[A-Za-z0-9._-]+")
                || ".".equals(cleaned) || "..".equals(cleaned)) {
            throw new IllegalArgumentException(label + " is invalid.");
        }
        return cleaned;
    }

    private SJModLoaderModule() { }

    public static void openInstaller(Activity activity, Loader loader) {
        if (activity == null || loader == null) {
            throw new IllegalArgumentException("Activity and mod-loader are required.");
        }
        Class<?> screen;
        switch (loader) {
            case FABRIC: screen = FabricInstallActivity.class; break;
            case FORGE: screen = ForgeInstallActivity.class; break;
            case NEOFORGE: screen = NeoForgeInstallActivity.class; break;
            case OPTIFINE: screen = OptiFineInstallActivity.class; break;
            case QUILT: screen = QuiltInstallActivity.class; break;
            default: throw new IllegalArgumentException("Unsupported mod-loader: " + loader);
        }
        activity.startActivity(new Intent(activity, screen));
    }

    public static ForgeLikeInstaller.InstallResult installForgeFamily(
            Context context,
            ForgeLikeInstaller.Loader loader,
            String minecraftVersion,
            String loaderVersion,
            ForgeLikeInstaller.ProgressListener listener) throws Exception {
        if (context == null || loader == null) {
            throw new IllegalArgumentException("Context and mod-loader are required.");
        }
        if (loader == ForgeLikeInstaller.Loader.OPTIFINE) {
            throw new IllegalArgumentException(
                    "Use installOptiFine() so its official download URL is preserved.");
        }
        return ForgeLikeInstaller.install(
                context.getApplicationContext(), loader,
                minecraftVersion, loaderVersion, listener);
    }

    public static ForgeLikeInstaller.InstallResult installOptiFine(
            Context context,
            String minecraftVersion,
            String optiFineVersion,
            String downloadUrl,
            ForgeLikeInstaller.ProgressListener listener) throws Exception {
        if (context == null) {
            throw new IllegalArgumentException("Context is required.");
        }
        return ForgeLikeInstaller.installOptiFine(
                context.getApplicationContext(), minecraftVersion,
                optiFineVersion, downloadUrl, listener);
    }
}
