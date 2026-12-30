package com.whitefood.moderncod.networking;

import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.client.killcam.DeathViewController;
import com.whitefood.moderncod.killcam.Replay;
import com.whitefood.moderncod.killcam.Replay.Frame;
import com.whitefood.moderncod.killcam.Replay.Gear;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class KillcamPackets {
    // 32 sets of 8 ASCII identifiers (<= 128 bytes each) + 480 * 52 bytes of poses < 64 KiB.
    private static final int MAX_GEAR = 32;
    private static final int MAX_ID = 128;
    private KillcamPackets() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Start.TYPE, Start.CODEC, (msg, ctx) -> DeathViewController.prepare(ctx.connection(), msg));
        registrar.playToClient(Clip.TYPE, Clip.CODEC, (msg, ctx) -> DeathViewController.receive(ctx.connection(), msg));
    }

    public record Start(long id, UUID victim, ResourceLocation dimension, Frame death) implements CustomPacketPayload {
        static final Type<Start> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ModernCodMod.MODID, "death_start"));
        static final StreamCodec<FriendlyByteBuf, Start> CODEC = StreamCodec.of((buf, msg) -> {
            buf.writeLong(msg.id);
            buf.writeUUID(msg.victim);
            buf.writeResourceLocation(msg.dimension);
            writeGear(buf, msg.death.gear());
            writePose(buf, msg.death);
        }, buf -> new Start(buf.readLong(), buf.readUUID(), buf.readResourceLocation(), readPose(buf, 0, readGear(buf))));

        @Override public Type<Start> type() { return TYPE; }
    }

    /** A null replay is the explicit "third person only" response. */
    public record Clip(long id, Replay replay) implements CustomPacketPayload {
        static final Type<Clip> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ModernCodMod.MODID, "killcam_clip"));
        static final StreamCodec<FriendlyByteBuf, Clip> CODEC = StreamCodec.of(KillcamPackets::encode, KillcamPackets::decode);

        @Override public Type<Clip> type() { return TYPE; }
    }

    private static void encode(FriendlyByteBuf buf, Clip packet) {
        buf.writeLong(packet.id);
        Replay replay = packet.replay;
        if (replay == null) {
            buf.writeByte(0);
            return;
        }
        Set<Gear> distinct = new LinkedHashSet<>();
        replay.shooter().forEach(f -> distinct.add(f.gear()));
        replay.victim().forEach(f -> distinct.add(f.gear()));
        if (distinct.size() > MAX_GEAR) {
            buf.writeByte(0);
            return;
        }
        List<Gear> palette = List.copyOf(distinct);
        buf.writeByte(palette.size());
        palette.forEach(gear -> writeGear(buf, gear));
        buf.writeUtf(replay.killer(), 64);
        buf.writeBoolean(replay.headshot());
        for (List<Frame> frames : List.of(replay.shooter(), replay.victim())) {
            buf.writeByte(frames.size());
            for (Frame frame : frames) {
                buf.writeShort((int) frame.time());
                buf.writeByte(palette.indexOf(frame.gear()));
                writePose(buf, frame);
            }
        }
    }

    private static Clip decode(FriendlyByteBuf buf) {
        long id = buf.readLong();
        int count = buf.readUnsignedByte();
        if (count == 0) return new Clip(id, null);
        if (count > MAX_GEAR) throw new IllegalArgumentException("Oversized killcam palette");
        List<Gear> palette = new ArrayList<>(count);
        for (int i = 0; i < count; i++) palette.add(readGear(buf));
        return new Clip(id, new Replay(buf.readUtf(64), buf.readBoolean(), readFrames(buf, palette), readFrames(buf, palette)));
    }

    private static List<Frame> readFrames(FriendlyByteBuf buf, List<Gear> palette) {
        int count = buf.readUnsignedByte();
        if (count > Replay.MAX_FRAMES) throw new IllegalArgumentException("Oversized killcam track");
        List<Frame> frames = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int time = buf.readUnsignedShort();
            int index = buf.readUnsignedByte();
            if (index >= palette.size()) throw new IllegalArgumentException("Invalid killcam gear");
            frames.add(readPose(buf, time, palette.get(index)));
        }
        return frames;
    }

    private static void writeGear(FriendlyByteBuf buf, Gear gear) {
        for (String id : List.of(gear.hand(), gear.gun(), gear.display(), gear.offhand(),
                gear.head(), gear.chest(), gear.legs(), gear.feet())) {
            buf.writeUtf(id.length() <= MAX_ID ? id : "", MAX_ID);
        }
    }

    private static Gear readGear(FriendlyByteBuf buf) {
        return new Gear(readId(buf), readId(buf), readId(buf), readId(buf), readId(buf), readId(buf), readId(buf), readId(buf));
    }

    private static String readId(FriendlyByteBuf buf) {
        String id = buf.readUtf(MAX_ID);
        return id.isEmpty() || ResourceLocation.tryParse(id) != null ? id : "";
    }

    private static void writePose(FriendlyByteBuf buf, Frame f) {
        buf.writeDouble(f.x()).writeDouble(f.y()).writeDouble(f.z());
        buf.writeFloat(f.eye()).writeFloat(f.yaw()).writeFloat(f.pitch()).writeFloat(f.body());
        buf.writeFloat(f.swing()).writeFloat(f.aim()).writeByte(f.flags());
    }

    private static Frame readPose(FriendlyByteBuf buf, int time, Gear gear) {
        Frame f = new Frame(time, buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(),
            buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readUnsignedByte(), gear);
        if (!Double.isFinite(f.x()) || !Double.isFinite(f.y()) || !Double.isFinite(f.z()) || !Float.isFinite(f.eye())
                || !Float.isFinite(f.yaw()) || !Float.isFinite(f.pitch()) || !Float.isFinite(f.body())
                || !Float.isFinite(f.swing()) || !Float.isFinite(f.aim())) {
            throw new IllegalArgumentException("Invalid killcam coordinates");
        }
        return f;
    }
}
