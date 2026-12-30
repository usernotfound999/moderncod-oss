package com.whitefood.moderncod.killcam;

/** Driven by the client clock, independently of player ticks (the dead player gets removed). */
public final class Playback {
    public static final int DEATH_MS = 1500;
    private static final int DATA_TIMEOUT_MS = 1000;
    private static final int RESPAWN_TIMEOUT_MS = 5000;

    public enum Action { NONE, RESPAWN, FALLBACK }

    private final long id;
    private final long start;
    private boolean received;
    private Replay clip;
    private long replayStart = -1;
    private long requested = -1;
    private boolean lastFrameShown;

    public Playback(long id, long start) {
        this.id = id;
        this.start = start;
    }

    public void receive(long sequence, Replay data) {
        if (sequence != id || received || requested >= 0) return;
        received = true;
        clip = data;
    }

    public long elapsed(long now) {
        return Math.max(0, now - start);
    }

    public Replay playing() {
        return replayStart < 0 ? null : clip;
    }

    public int position(long now) {
        return playing() == null ? 0 : (int) Math.clamp(now - replayStart, 0, clip.duration());
    }

    public void presented(int position) {
        if (playing() != null && position == clip.duration()) lastFrameShown = true;
    }

    public void skipUnavailableClip() {
        received = true;
        clip = null;
        replayStart = -1;
    }

    public Action tick(long now) {
        if (requested >= 0) return now - requested >= RESPAWN_TIMEOUT_MS ? Action.FALLBACK : Action.NONE;
        if (elapsed(now) < DEATH_MS || (!received && elapsed(now) < DEATH_MS + DATA_TIMEOUT_MS)) return Action.NONE;
        if (clip != null) {
            if (replayStart < 0) replayStart = now;
            // Minimized windows may never present another frame.
            if (!lastFrameShown && now - replayStart < clip.duration() + DATA_TIMEOUT_MS) return Action.NONE;
        }
        requested = now;
        return Action.RESPAWN;
    }
}
