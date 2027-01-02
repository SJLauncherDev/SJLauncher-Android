package com.eka.sjlauncher.engine.sjhe.core;

/** Backend-neutral lifecycle states and legal transitions for one game session. */
public enum SJHESessionState {
    CREATED, PREPARING, RUNNING, PAUSED, STOPPING, STOPPED, FAILED;

    public boolean canTransitionTo(SJHESessionState next) {
        if (next == null || this == next) return false;
        switch (this) {
            case CREATED: return next == PREPARING || next == STOPPED || next == FAILED;
            case PREPARING: return next == RUNNING || next == STOPPING || next == FAILED;
            case RUNNING: return next == PAUSED || next == STOPPING || next == FAILED;
            case PAUSED: return next == RUNNING || next == STOPPING || next == FAILED;
            case STOPPING: return next == STOPPED || next == FAILED;
            case STOPPED:
            case FAILED:
            default: return false;
        }
    }
}
