package com.eka.sjlauncher.engine.sjhe;

/** Shared world lifecycle contract; actual world codecs and simulation are separate. */
public interface SJHEWorldService {
    String getGameVersion();
    OperationResult inspectWorld(String worldId);
    OperationResult openWorld(String worldId);
    OperationResult saveWorld();
    OperationResult closeWorld();

    enum OperationResult {
        SUCCESS,
        NOT_IMPLEMENTED,
        WORLD_NOT_FOUND,
        INVALID_STATE,
        IO_ERROR,
        UNSUPPORTED_FORMAT
    }
}
