import com.whitefood.moderncod.killcam.Playback;
import com.whitefood.moderncod.killcam.Replay;
import com.whitefood.moderncod.killcam.Replay.Frame;
import com.whitefood.moderncod.killcam.Replay.Gear;
import com.whitefood.moderncod.killcam.Replay.History;
import java.util.List;

import static com.whitefood.moderncod.killcam.Playback.Action.*;

/** Run after compileJava: java -cp build/classes/java/main tools/CheckKillcam.java */
public class CheckKillcam {
    private static final Gear GEAR = new Gear("minecraft:bow", "", "", "", "", "", "", "");

    private static Frame frame(long time, double x, float yaw, int flags) {
        return new Frame(time, x, 64, 0, 1.62f, yaw, 0, yaw, 0, 0, flags, GEAR);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static Replay record(int interval) {
        History shooter = new History(), victim = new History();
        for (int ms = 0; ms < 12000; ms += interval) {
            shooter.add(frame(ms, ms / 1000.0, 179, 0));
            victim.add(frame(ms, 8, 0, 0));
        }
        shooter.add(frame(12000, 12, -179, Replay.FIRE));
        shooter.add(frame(12000, 12, -179, 0));
        victim.add(frame(12000, 8, 0, Replay.HURT));
        Replay result = Replay.create("attacker", true, shooter.snapshot(), victim.snapshot());
        check(result.duration() == 5000 && Math.abs(result.shooter().getFirst().x() - 7) < 1e-5, "window");
        check(result.shooter().getLast().has(Replay.FIRE) && result.victim().getLast().has(Replay.HURT), "fatal samples");
        shooter.add(frame(12050, 13, 0, 0));
        check(result.shooter().getLast().x() == 12, "snapshot should survive later movement");
        return result;
    }

    public static void main(String[] args) {
        Replay clip = record(50);
        check(clip.shooter().size() == 101, "inclusive endpoints");
        check(Math.abs(Replay.sample(clip.shooter(), 4975).yaw()) == 180, "shortest arc");
        check(record(137).shooter().size() < 50, "low TPS uses wall clock");
        History[] match = new History[16];
        for (int i = 0; i < match.length; i++) {
            match[i] = new History();
            for (int ms = 0; ms <= 30000; ms += 10) {
                // 20 ticks per second plus the distinct firing instants of a 1,000 RPM weapon.
                if (ms % 50 == 0 || ms % 60 == 0) {
                    match[i].add(frame(ms, i, 90, ms % 60 == 0 ? Replay.FIRE : 0));
                }
            }
        }
        for (int i = 0; i < match.length; i++) {
            Replay kill = Replay.create("other", false, match[i ^ 1].snapshot(), match[i].snapshot());
            check(kill.duration() == 5000 && kill.shooter().size() <= Replay.MAX_FRAMES, "16 player burst");
            check(kill.shooter().stream().filter(f -> f.has(Replay.FIRE)).count() == 84, "shot timing");
        }
        History shortLife = new History();
        shortLife.add(frame(4300, 1, 0, 0));
        shortLife.add(frame(5000, 2, 0, 0));
        Replay partial = Replay.create("attacker", false, clip.shooter(), shortLife.snapshot());
        check(partial.duration() == 700 && partial.shooter().getFirst().time() == 0, "shared interval");
        shortLife.add(frame(5050, 200, 0, 0));
        check(shortLife.snapshot().size() == 1, "teleport");
        check(Replay.create("attacker", false, shortLife.snapshot(), shortLife.snapshot()) == null, "instant death");
        for (int i = 0; i < 10000; i++) shortLife.add(frame(i, 0, 0, 0));
        check(shortLife.snapshot().size() == Replay.MAX_FRAMES, "bounded storage");
        try {
            new Replay("attacker", false, List.of(frame(0, 0, 0, 0), frame(0, 1, 0, 0)), clip.victim());
            throw new AssertionError("invalid time accepted");
        } catch (IllegalArgumentException expected) {}

        Playback player = new Playback(42, 1000);
        player.receive(41, null);
        player.receive(42, clip);
        player.receive(42, null);
        check(player.tick(2499) == NONE && player.playing() == null, "third person");
        check(player.tick(2500) == NONE && player.playing() == clip, "correct sequence");
        check(player.position(5000) == 2500, "real time");
        player.presented(4999);
        check(player.tick(7500) == NONE, "must show fatal frame");
        player.presented(player.position(7500));
        check(player.tick(7550) == RESPAWN && player.tick(7600) == NONE, "one automatic respawn");
        check(player.tick(12550) == FALLBACK, "manual recovery");
        Playback missing = new Playback(43, 0);
        check(missing.tick(1500) == NONE && missing.tick(2500) == RESPAWN, "missing packet");
        missing.receive(43, clip);
        check(missing.tick(2550) == NONE && missing.playing() == null, "late packet");
        Playback noKiller = new Playback(44, 0);
        noKiller.receive(44, null);
        check(noKiller.tick(1500) == RESPAWN, "environmental damage");
        Playback unloaded = new Playback(45, 0);
        unloaded.receive(45, clip);
        unloaded.tick(1500);
        unloaded.skipUnavailableClip();
        check(unloaded.tick(1550) == RESPAWN, "missing chunks");
        Playback minimized = new Playback(46, 0);
        minimized.receive(46, clip);
        minimized.tick(1500);
        check(minimized.tick(7500) == RESPAWN, "minimized");
        System.out.println("OK: killcam history, interpolation, playback, timeout and respawn");
    }
}
