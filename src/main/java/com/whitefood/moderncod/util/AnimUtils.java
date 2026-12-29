package com.whitefood.moderncod.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.FastColor;
import software.bernie.geckolib.cache.object.GeoBone;

public class AnimUtils {
   public AnimUtils() {
   }

   public static void renderPartOverBone(
      ModelPart model, GeoBone bone, PoseStack stack, VertexConsumer buffer, int packedLightIn, int packedOverlayIn, float alpha
   ) {
      renderPartOverBone(model, bone, stack, buffer, packedLightIn, packedOverlayIn, 1.0F, 1.0F, 1.0F, alpha);
   }

   public static void renderPartOverBone(
      ModelPart model, GeoBone bone, PoseStack stack, VertexConsumer buffer, int packedLightIn, int packedOverlayIn, float r, float g, float b, float a
   ) {
      PartPose previous = model.storePose();
      try {
         setupModelFromBone(model, bone);
         model.render(stack, buffer, packedLightIn, packedOverlayIn, FastColor.ARGB32.colorFromFloat(a, r, g, b));
      } finally {
         // ModelPart.loadPose also resets scale, which belongs to the shared player model.
         model.setPos(previous.x, previous.y, previous.z);
         model.setRotation(previous.xRot, previous.yRot, previous.zRot);
      }
   }

   public static void setupModelFromBone(ModelPart model, GeoBone bone) {
      model.setPos(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ());
      model.setRotation(0.0F, 0.0F, 0.0F);
   }
}
