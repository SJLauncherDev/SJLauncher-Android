package com.eka.sjlauncher.renderer;

import android.content.Context;

import com.eka.sjlauncher.SJLaunchEngine;

import java.io.File;
import java.util.Locale;

/** Validates device requirements and packaged native libraries before launch. */
public final class RendererLoader {
    private RendererLoader() {}

    public static Result prepare(Context context, String rendererId) {
        RendererConfig config = RendererManager.find(rendererId);
        if (config == null) return new Result(false, "Unknown renderer: " + rendererId, -1);

        String normalizedId = SJLaunchEngine.Renderer.normalize(rendererId);
        if (SJLaunchEngine.Renderer.VIRGL.equals(normalizedId)) {
            return new Result(false,
                    "VirGL requires its vtest server thread and host EGL lifecycle; "
                            + "that part is not integrated yet.",
                    -25);
        }
        if (SJLaunchEngine.Renderer.SOFTWARE.equals(normalizedId)) {
            return new Result(false,
                    "Legacy Software has no bundled software OpenGL backend.",
                    -31);
        }
        // These IDs remain recognized for saved settings compatibility, but
        // their native payloads are not part of the pinned Zalith APK bundle.
        // Fail here with an actionable explanation instead of checking for
        // libraries from the retired SJLibraries package.
        if (SJLaunchEngine.Renderer.KRYPTON.equals(normalizedId)) {
            return new Result(false,
                    "Krypton is not available in the current bundled renderer payload. "
                            + "Select GL4ES or another verified renderer.",
                    -32);
        }
        if (SJLaunchEngine.Renderer.MOBILEGLUES.equals(normalizedId)) {
            return new Result(false,
                    "MobileGlues native libraries are not included in the current "
                            + "bundled renderer payload.",
                    -33);
        }
        if (SJLaunchEngine.Renderer.KOPPER_ZINK.equals(normalizedId)) {
            return new Result(false,
                    "Kopper Zink's Mesa EGL/Gallium compatibility payload is not "
                            + "included in the current bundled renderer payload.",
                    -34);
        }

        RendererDetector.DeviceInfo device = RendererDetector.detect(context);
        if (config.minimumGlesMajor > device.getGlesMajor()) {
            return new Result(false, config.displayName + " requires GLES "
                    + config.minimumGlesMajor + "; device reports GLES "
                    + device.getGlesMajor(), -2);
        }
        if (config.requiresVulkan && !device.vulkanFeature) {
            return new Result(false, config.displayName + " requires Vulkan support", -3);
        }

        if (config.hardwareSpecific) {
            String gpuHint = (device.hardware + " "
                    + RendererBridge.nativeGpuHint()).toLowerCase(Locale.ROOT);
            // Identify the physical GPU vendor, not the selected Mesa driver.
            // Driver names alone are not proof that the underlying GPU is Mali/Adreno.
            boolean maliGpu = gpuHint.contains("mali");
            boolean adrenoGpu = gpuHint.contains("adreno");

            boolean freedreno = SJLaunchEngine.Renderer.FREEDRENO.equals(config.id);
            boolean panfrost = SJLaunchEngine.Renderer.PANFROST.equals(config.id);

            // These Gallium drivers are tied to different kernel/userspace GPU
            // stacks. A missing or generic GPU string is not proof of support.
            // Fail closed rather than attempting a native load on unknown hardware.
            if ((freedreno || panfrost) && !maliGpu && !adrenoGpu) {
                return new Result(false,
                        config.displayName + " requires a positively identified "
                                + (freedreno ? "compatible Adreno" : "compatible Mali")
                                + " GPU; detected: "
                                + (gpuHint.trim().isEmpty() ? "unknown GPU" : gpuHint.trim()),
                        -5);
            }
            if (freedreno && !adrenoGpu) {
                return new Result(false,
                        "Freedreno requires a compatible Adreno GPU; detected: "
                                + gpuHint.trim(), -5);
            }
            if (panfrost && !maliGpu) {
                return new Result(false,
                        "Panfrost requires a compatible Mali GPU; detected: "
                                + gpuHint.trim(), -5);
            }
        }

        File nativeDirectory = new File(
                context.getApplicationInfo().nativeLibraryDir == null
                        ? "" : context.getApplicationInfo().nativeLibraryDir);
        String[] requiredLibraries = getRequiredLibraries(config.id);
        for (String library : requiredLibraries) {
            File file = new File(nativeDirectory, library);
            if (!file.isFile() || !file.canRead() || file.length() <= 0L) {
                return new Result(false,
                        config.displayName + " native library is missing: "
                                + file.getAbsolutePath()
                                + ". The selected renderer payload is incomplete in this APK.",
                        -4);
            }
        }

        int nativeStatus = RendererBridge.inspect(config.id);
        if (nativeStatus != 0) {
            return new Result(false, "Native renderer bridge unavailable or rejected ID ("
                    + nativeStatus + ")", nativeStatus);
        }
        return new Result(true, "Device requirements and packaged renderer libraries "
                + "validated. Native activation will run before JVM startup.", 0);
    }

    private static String[] getRequiredLibraries(String rendererId) {
        switch (SJLaunchEngine.Renderer.normalize(rendererId)) {
            case SJLaunchEngine.Renderer.GL4ES:
                return new String[] {"libgl4es_114.so"};
            case SJLaunchEngine.Renderer.KRYPTON:
                return new String[] {"libng_gl4es.so"};
            case SJLaunchEngine.Renderer.MOBILEGLUES:
                return new String[] {"libmobileglues.so"};
            case SJLaunchEngine.Renderer.KOPPER_ZINK:
                // Kept for compatibility with older configurations. The
                // current Zalith APK extraction does not provide this bundle;
                // prepare() rejects Kopper Zink before reaching this check.
                return new String[] {
                        "libEGL_mesa.so", "libgallium_dri.so", "libglxshim.so",
                        "libcutils.so", "libhardware.so"
                };
            case SJLaunchEngine.Renderer.ANGLE:
                return new String[] {"libEGL_angle.so", "libGLESv2_angle.so"};
            case SJLaunchEngine.Renderer.VIRGL:
                return new String[] {
                        "libOSMesa_2121.so", "libvirgl_test_server.so", "libshaderconv.so"
                };
            case SJLaunchEngine.Renderer.FREEDRENO:
                return new String[] {
                        "libOSMesa_8.so", "libvulkan_freedreno.so",
                        "libVkLayer_khronos_timeline_semaphore.so", "libshaderconv.so"
                };
            case SJLaunchEngine.Renderer.PANFROST:
                return new String[] {"libOSMesa_2300d.so", "libshaderconv.so"};
            default:
                return new String[0];
        }
    }

    public static final class Result {
        public final boolean ready;
        public final String message;
        public final int status;
        Result(boolean ready, String message, int status) {
            this.ready = ready; this.message = message; this.status = status;
        }
    }
}
