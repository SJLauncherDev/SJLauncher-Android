package com.eka.sjlauncher.Controls.input.gamepad;

/**
 * Lightweight SJ mapping provider. The active surface bridge reads these maps
 * and dispatches Android/GLFW input without loading the incomplete legacy Mojo
 * controls tree.
 */
public final class GamepadMapStore {
    private static GamepadMap gameMap;
    private static GamepadMap menuMap;
    private GamepadMapStore() {}
    public static synchronized void load() {
        if (gameMap == null) gameMap = GamepadMap.getDefaultGameMap();
        if (menuMap == null) menuMap = GamepadMap.getDefaultMenuMap();
    }
    public static synchronized GamepadMap getGameMap() { load(); return gameMap; }
    public static synchronized GamepadMap getMenuMap() { load(); return menuMap; }
}
