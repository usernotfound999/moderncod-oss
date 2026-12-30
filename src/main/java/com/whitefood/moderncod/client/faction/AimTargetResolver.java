package com.whitefood.moderncod.client.faction;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class AimTargetResolver {
   private AimTargetResolver() {}

   static Player resolve(ClientLevel level, Camera camera, Matrix4f viewProjection, float partialTick) {
      // Unproject the center of the actual world pass, including FOV/zoom and camera transforms.
      // The ordinary interaction hitResult has a much shorter reach than a scoped sight.
      Matrix4f inverse = new Matrix4f(viewProjection).invert();
      Vector3f near = inverse.transformProject(new Vector3f(0, 0, -1));
      Vector3f axis = inverse.transformProject(new Vector3f(0, 0, 0)).sub(near).normalize();
      if (!near.isFinite() || !axis.isFinite()) return null;
      Vec3 start = camera.getPosition().add(near.x, near.y, near.z);
      Entity viewer = camera.getEntity();
      Player closest = null;
      Vec3 end = null;
      double distance = Double.POSITIVE_INFINITY;
      for (Player player : level.players()) {
         if (player == viewer || player.isSpectator() || !player.isAlive() || !player.isPickable()) continue;
         AABB box = interpolatedBox(player, partialTick);
         double range = start.distanceTo(box.getCenter()) + box.getSize() * 2;
         Vec3 rayEnd = start.add(axis.x * range, axis.y * range, axis.z * range);
         Vec3 hit = box.contains(start) ? start : box.clip(start, rayEnd).orElse(null);
         if (hit != null && start.distanceToSqr(hit) < distance) {
            closest = player;
            end = hit;
            distance = start.distanceToSqr(hit);
         }
      }
      if (closest == null) return null;
      if (level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer))
         .getType() != HitResult.Type.MISS) return null;
      // Players were already tested, including those whose faction is unknown. Don't label through a mob.
      for (Entity entity : level.getEntities(viewer, new AABB(start, end).inflate(1),
         e -> !(e instanceof Player) && e.isPickable() && !e.isSpectator())) {
         AABB box = interpolatedBox(entity, partialTick).inflate(entity.getPickRadius());
         if (box.contains(start) || box.clip(start, end).isPresent()) return null;
      }
      return closest;
   }

   private static AABB interpolatedBox(Entity entity, float partialTick) {
      return entity.getBoundingBox().move(entity.getPosition(partialTick).subtract(entity.position()));
   }
}
