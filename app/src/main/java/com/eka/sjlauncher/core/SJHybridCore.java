package com.eka.sjlauncher.core;

import android.content.Context;

import com.eka.sjlauncher.JavaRuntimeManager;
import com.eka.sjlauncher.NativeLaunchBridge;
import com.eka.sjlauncher.ForgeLikeInstaller;
import com.eka.sjlauncher.core.modloader.SJModLoaderModule;
import com.eka.sjlauncher.core.controls.SJMojoControlsModule;
import com.eka.sjlauncher.SJCustomControlsOverlay;
import android.app.Activity;
import com.eka.sjlauncher.MinecraftInstancePaths;
import com.eka.sjlauncher.MinecraftLibraryDownloader;
import com.eka.sjlauncher.MinecraftVersionMetadataResolver;
import com.eka.sjlauncher.SJLaunchEngine;
import com.eka.sjlauncher.renderer.renderers.RendererBackend;
import com.eka.sjlauncher.renderer.RendererConfig;
import com.eka.sjlauncher.renderer.RendererLoader;
import com.eka.sjlauncher.renderer.RendererManager;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * Public orchestration facade for SJ Launcher's existing engine modules.
 *
 * This facade intentionally delegates to the launcher's current implementations.
 * It does not create another JVM, duplicate metadata/download logic, or bypass
 * the NativeLaunchBridge -> SJNativeLauncher path.
 */
public final class SJHybridCore {

    public static final String ENGINE_ID = "sj-hybrid-core";
    public static final int API_VERSION = 3;

    private SJHybridCore() {
        // No instances.
    }

    public static String recommendedRuntimeVersion(int requiredJavaMajor, String abi) {
        return JavaRuntimeManager.recommendedVersion(requiredJavaMajor, abi);
    }

    public static int getRuntimeMajorVersion(String selection) {
        return JavaRuntimeManager.getJavaMajorVersion(selection);
    }

    /** Runtime module: resolve the selected compatible runtime. */
    public static File resolveRuntime(Context context, String selection) {
        requireContext(context);
        return JavaRuntimeManager.findRuntimeHome(
                applicationContext(context), selection);
    }

    /** Runtime module: install a selected bundled runtime when required. */
    public static File installRuntime(Context context, String selection)
            throws Exception {
        requireContext(context);
        return JavaRuntimeManager.installRuntime(
                applicationContext(context), selection);
    }

    public static File resolveJavaExecutable(File runtimeHome) {
        return JavaRuntimeManager.findJavaExecutable(runtimeHome);
    }

    public static File resolveJvmLibrary(File runtimeHome) {
        return JavaRuntimeManager.findJvmLibrary(runtimeHome);
    }

    /** Instance module: resolve the selected instance's private game directory. */
    public static File resolveGameDirectory(Context context, JSONObject instance)
            throws IOException {
        requireContext(context);
        return MinecraftInstancePaths.resolveGameDirectory(
                applicationContext(context), instance);
    }

    /** Instance module: resolve the standard paths for an already-resolved game directory. */
    public static MinecraftInstancePaths.Paths resolveInstancePaths(
            File gameDirectory, String versionId) {
        return MinecraftInstancePaths.resolve(gameDirectory, versionId);
    }

    /** Instance module: resolve and validate the selected instance's paths. */
    public static MinecraftInstancePaths.Paths resolveInstancePaths(
            Context context, JSONObject instance, String versionId)
            throws IOException {
        requireContext(context);
        return MinecraftInstancePaths.resolve(
                applicationContext(context), instance, versionId);
    }

    /** Version module: resolve inherited version metadata. */
    public static JSONObject resolveVersionMetadata(
            File versionJson, File versionsDirectory) throws IOException {
        return MinecraftVersionMetadataResolver.resolve(
                versionJson, versionsDirectory);
    }

    /** Libraries module: use the existing secure library downloader. */
    public static MinecraftLibraryDownloader.Result downloadLibraries(
            JSONObject metadata,
            File librariesDirectory,
            MinecraftLibraryDownloader.ProgressListener listener) {
        return MinecraftLibraryDownloader.download(
                metadata, librariesDirectory, listener);
    }

    /** Renderer module: enumerate the backends registered by SJ. */
    public static List<RendererBackend> getRenderers() {
        return RendererManager.getRenderers();
    }

    public static RendererConfig findRenderer(String rendererId) {
        return RendererManager.find(rendererId);
    }

    /** Renderer module: check device capability and packaged native libraries. */
    public static RendererLoader.Result prepareRenderer(
            Context context, String rendererId) {
        requireContext(context);
        return RendererLoader.prepare(applicationContext(context), rendererId);
    }

    /** Mod-loader module: route to the existing loader-specific installer screen. */
    public static void openModLoaderInstaller(Activity activity,
            SJModLoaderModule.Loader loader) {
        SJModLoaderModule.openInstaller(activity, loader);
    }

    /** Prepare vanilla files for a Fabric-family loader profile. */
    public static void prepareModLoaderBase(Context context, String minecraftVersion,
            ForgeLikeInstaller.ProgressListener listener) throws Exception {
        SJModLoaderModule.prepareBaseMinecraft(context, minecraftVersion, listener);
    }

    /** Validate, persist and register a Fabric or Quilt profile in the shared instance store. */
    public static SJModLoaderModule.LoaderProfileResult saveLoaderProfile(
            Context context, SJModLoaderModule.Loader loader,
            String minecraftVersion, String loaderVersion, JSONObject profile)
            throws Exception {
        return SJModLoaderModule.saveMavenLoaderProfile(
                context, loader, minecraftVersion, loaderVersion, profile);
    }

    /** Mod-loader module: execute the existing isolated Forge/NeoForge installer. */
    public static ForgeLikeInstaller.InstallResult installModLoader(
            Context context, ForgeLikeInstaller.Loader loader,
            String minecraftVersion, String loaderVersion,
            ForgeLikeInstaller.ProgressListener listener) throws Exception {
        return SJModLoaderModule.installForgeFamily(context, loader,
                minecraftVersion, loaderVersion, listener);
    }

    /** Mod-loader module: execute OptiFine with its resolved official download URL. */
    public static ForgeLikeInstaller.InstallResult installOptiFine(
            Context context, String minecraftVersion, String optiFineVersion,
            String downloadUrl, ForgeLikeInstaller.ProgressListener listener)
            throws Exception {
        return SJModLoaderModule.installOptiFine(context, minecraftVersion,
                optiFineVersion, downloadUrl, listener);
    }

    /** Mojo-controls module: create the SJ GLFW-backed runtime overlay. */
    public static SJCustomControlsOverlay createControlsOverlay(Context context) {
        return SJMojoControlsModule.createOverlay(context);
    }

    public static void reloadControls(SJCustomControlsOverlay overlay) {
        SJMojoControlsModule.reload(overlay);
    }

    public static void sendControlsGlfwKeyEvent(int keyCode, boolean pressed) {
        SJMojoControlsModule.sendGlfwKeyEvent(keyCode, pressed);
    }

    public static void sendControlsGlfwMouseEvent(int button, boolean pressed) {
        SJMojoControlsModule.sendGlfwMouseEvent(button, pressed);
    }

    public static void setControlsEnabled(SJCustomControlsOverlay overlay,
            boolean enabled) {
        SJMojoControlsModule.setEnabled(overlay, enabled);
    }

    /**
     * Build a Rust contract-v1 snapshot for diagnostics/shadow validation.
     * This does not call Rust and does not modify the Java -> JNI launch path.
     */
    public static SJLaunchContractSnapshot createLaunchContractSnapshot(
            SJLaunchEngine.Config config) {
        return SJLaunchContractAdapter.create(config);
    }

    /**
     * Build a Rust contract-v1 snapshot with a caller-provided correlation ID.
     * Never pass account credentials or access tokens as the request ID.
     */
    public static SJLaunchContractSnapshot createLaunchContractSnapshot(
            SJLaunchEngine.Config config, String requestId) {
        return SJLaunchContractAdapter.create(config, requestId);
    }

    /**
     * Optional Rust shadow validation for diagnostics. This method is never
     * called by launch(); a nonzero result or unavailable Rust library must
     * not block or replace the authoritative Java launch path.
     */
    public static long validateLaunchContractShadow(
            SJLaunchEngine.Config config, String requestId) {
        SJLaunchContractSnapshot snapshot =
                SJLaunchContractAdapter.create(config, requestId);
        return NativeLaunchBridge.validateContractShadow(snapshot);
    }

    /** Validate launch data using the current authoritative launch engine. */
    public static void validate(SJLaunchEngine.Config config) {
        SJLaunchEngine.validate(config);
    }

    /**
     * The single Minecraft launch entry point:
     * SJHybridCore -> SJLaunchEngine -> NativeLaunchBridge -> C++.
     */
    public static int launch(Context context, SJLaunchEngine.Config config) {
        requireContext(context);
        if (config == null) {
            throw new IllegalArgumentException(
                    "Launch configuration is missing.");
        }
        return SJLaunchEngine.launch(applicationContext(context), config);
    }

    private static void requireContext(Context context) {
        if (context == null) {
            throw new IllegalArgumentException(
                    "Android context is missing.");
        }
    }

    private static Context applicationContext(Context context) {
        Context app = context.getApplicationContext();
        return app == null ? context : app;
    }
}
