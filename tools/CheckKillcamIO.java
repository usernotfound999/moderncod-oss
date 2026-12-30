package com.whitefood.moderncod.networking;

import com.whitefood.moderncod.killcam.Replay;
import com.whitefood.moderncod.killcam.Replay.Frame;
import com.whitefood.moderncod.killcam.Replay.Gear;
import com.whitefood.moderncod.networking.KillcamPackets.Clip;
import com.whitefood.moderncod.networking.KillcamPackets.Start;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Run on the NeoForge compile classpath, like CheckFactionIO. */
public class CheckKillcamIO {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static Frame frame(int time, int index) {
        String id = "test:" + "x".repeat(120) + (100 + index);
        Gear gear = new Gear(id, id, id, id, id, id, id, id);
        return new Frame(time, 12.25, 64, -100, 1.62f, -179, 20, -172, 0.5f, 1, Replay.FIRE, gear);
    }

    public static void main(String[] args) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            Start start = new Start(7, UUID.randomUUID(), ResourceLocation.parse("minecraft:overworld"), frame(0, 0));
            Start.CODEC.encode(buf, start);
            check(start.equals(Start.CODEC.decode(buf)) && !buf.isReadable(), "death start");
            var frames = new ArrayList<Frame>();
            for (int i = 0; i < Replay.MAX_FRAMES; i++) frames.add(frame(i * 20, i % 32));
            Clip clip = new Clip(7, new Replay("测试", true, frames, frames));
            Clip.CODEC.encode(buf, clip);
            int bytes = buf.readableBytes();
            check(bytes < 65536, "clip too large");
            check(clip.equals(Clip.CODEC.decode(buf)) && !buf.isReadable(), "clip round trip");
            frames.set(1, frame(20, 32));
            Clip.CODEC.encode(buf, new Clip(8, new Replay("test", false, frames, frames)));
            check(new Clip(8, null).equals(Clip.CODEC.decode(buf)) && !buf.isReadable(), "palette overflow fallback");
            buf.writeLong(9).writeByte(255);
            try {
                Clip.CODEC.decode(buf);
                throw new AssertionError("oversized palette accepted");
            } catch (IllegalArgumentException expected) {}
            System.out.println("OK: killcam start, clip, fallback, limits; worst-case frame/palette payload " + bytes + " bytes");
        } finally {
            buf.release();
        }
    }
}
