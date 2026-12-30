package com.whitefood.moderncod.killcam;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Immutable clip. Times on the wire are milliseconds from the first frame, ending at the fatal hit. */
public record Replay(String killer, boolean headshot, List<Frame> shooter, List<Frame> victim) {
    public static final int WINDOW = 5000;
    // 101 normal samples plus separate shot instants, including high fire rates.
    public static final int MAX_FRAMES = 240;
    public static final int CROUCH = 1, PRONE = 2, HURT = 4, RELOADING = 8, FIRE = 16;

    public Replay {
        shooter = List.copyOf(shooter);
        victim = List.copyOf(victim);
        if (validate(shooter) != validate(victim)) throw new IllegalArgumentException("Different clip lengths");
    }

    private static long validate(List<Frame> frames) {
        if (frames.size() < 2 || frames.size() > MAX_FRAMES || frames.getFirst().time != 0) {
            throw new IllegalArgumentException("Invalid frame count or start");
        }
        long last = -1;
        for (Frame f : frames) {
            if (f.time <= last || f.time > WINDOW) throw new IllegalArgumentException("Invalid clip time");
            last = f.time;
        }
        return last;
    }

    public int duration() {
        return (int) shooter.getLast().time;
    }

    /** Only visible identifiers. No inventory contents or item data components leave the server. */
    public record Gear(String hand, String gun, String display, String offhand, String head,
                       String chest, String legs, String feet) {}

    public record Frame(long time, double x, double y, double z, float eye, float yaw, float pitch,
                        float body, float swing, float aim, int flags, Gear gear) {
        public boolean has(int flag) {
            return (flags & flag) != 0;
        }

        private Frame at(long t, int newFlags) {
            return new Frame(t, x, y, z, eye, yaw, pitch, body, swing, aim, newFlags, gear);
        }

        private double distanceSquared(Frame other) {
            double dx = x - other.x, dy = y - other.y, dz = z - other.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }

    /** One contiguous life. Keep a sample before the left boundary for interpolation. */
    public static final class History {
        private final ArrayDeque<Frame> frames = new ArrayDeque<>();

        public void add(Frame next) {
            Frame last = frames.peekLast();
            if (last != null) {
                if (next.time < last.time || next.time - last.time > 1000 || next.distanceSquared(last) > 64) {
                    frames.clear();
                } else if (next.time == last.time) {
                    frames.removeLast();
                    next = next.at(next.time, next.flags | (last.flags & FIRE));
                }
            }
            frames.addLast(next);
            while (frames.size() > MAX_FRAMES) frames.removeFirst();
            while (frames.size() > 1 && frames.getFirst().time < next.time - WINDOW) {
                Frame first = frames.removeFirst();
                if (frames.getFirst().time > next.time - WINDOW) {
                    frames.addFirst(first);
                    break;
                }
            }
        }

        public List<Frame> snapshot() {
            return List.copyOf(frames);
        }
    }

    /** Both snapshots include the sample taken at death, before any loot drops or teleports. */
    public static Replay create(String killer, boolean headshot, List<Frame> shooter, List<Frame> victim) {
        if (shooter.isEmpty() || victim.isEmpty()) return null;
        long end = victim.getLast().time;
        long start = Math.max(end - WINDOW, Math.max(shooter.getFirst().time, victim.getFirst().time));
        if (start >= end || shooter.getLast().time != end) return null;
        return new Replay(killer, headshot, trim(shooter, start), trim(victim, start));
    }

    private static List<Frame> trim(List<Frame> frames, long start) {
        List<Frame> result = new ArrayList<>();
        Frame first = sample(frames, start);
        result.add(first.at(0, first.flags));
        for (Frame f : frames) {
            if (f.time > start) result.add(f.at(f.time - start, f.flags));
        }
        return result;
    }

    public static Frame sample(List<Frame> frames, long time) {
        int lo = 0, hi = frames.size() - 1;
        while (hi - lo > 1) {
            int mid = (lo + hi) >>> 1;
            if (frames.get(mid).time <= time) lo = mid;
            else hi = mid;
        }
        Frame a = frames.get(lo), b = frames.get(hi);
        if (time <= a.time) return a;
        if (time >= b.time) return b;
        float t = (float) (time - a.time) / (b.time - a.time);
        return new Frame(time, a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t,
            a.eye + (b.eye - a.eye) * t, angle(a.yaw, b.yaw, t), a.pitch + (b.pitch - a.pitch) * t,
            angle(a.body, b.body, t), a.swing + (b.swing - a.swing) * t, a.aim + (b.aim - a.aim) * t,
            a.flags & ~FIRE, a.gear);
    }

    private static float angle(float from, float to, float t) {
        float delta = (to - from) % 360;
        if (delta > 180) delta -= 360;
        if (delta < -180) delta += 360;
        return from + delta * t;
    }
}
