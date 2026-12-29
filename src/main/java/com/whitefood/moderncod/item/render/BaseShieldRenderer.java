package com.whitefood.moderncod.item.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.whitefood.moderncod.item.BaseItemShield;
import com.whitefood.moderncod.util.AnimUtils;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public abstract class BaseShieldRenderer<T extends BaseItemShield> extends GeoItemRenderer<T> {
   protected BaseShieldRenderer(GeoModel<T> model) {
      super(model);
   }

   @Override
   public RenderType getRenderType(T animatable, ResourceLocation texture, @Nullable MultiBufferSource buffers, float partialTick) {
      return RenderType.entityTranslucent(texture);
   }

   @Nullable
   private static HumanoidArm armForBone(GeoBone bone) {
      return switch (bone.getName()) {
         case "lefthand_pos" -> HumanoidArm.LEFT;
         case "righthand_pos" -> HumanoidArm.RIGHT;
         default -> null;
      };
   }

   @Override
   public void renderCubesOfBone(PoseStack stack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
      // The hand cubes are placeholders. Keep their transforms, but never draw their geometry.
      if (armForBone(bone) == null) {
         super.renderCubesOfBone(stack, bone, buffer, packedLight, packedOverlay, color);
      }
   }

   @Override
   public void applyRenderLayersForBone(
      PoseStack stack, T animatable, GeoBone bone, RenderType type, MultiBufferSource buffers,
      VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay
   ) {
      super.applyRenderLayersForBone(stack, animatable, bone, type, buffers, buffer, partialTick, packedLight, packedOverlay);

      // GeckoLib calls this hook only on the main pass, with the bone transform already applied.
      HumanoidArm side = armForBone(bone);
      if (side == null || this.renderPerspective == null || !this.renderPerspective.firstPerson()) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      AbstractClientPlayer player = mc.player;
      if (player == null || !(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) {
         return;
      }

      PlayerModel<AbstractClientPlayer> model = renderer.getModel();
      ResourceLocation skin = player.getSkin().texture();
      float alpha = player.isInvisible() ? 0.15F : 1.0F;
      boolean left = side == HumanoidArm.LEFT;
      stack.pushPose();
      try {
         stack.translate(left ? -0.0625F : 0.0625F, 0.125F, 0.0F);
         // Switching render types can finish the shared buffer. Draw the arm before requesting the sleeve.
         AnimUtils.renderPartOverBone(left ? model.leftArm : model.rightArm, bone, stack,
            buffers.getBuffer(RenderType.entitySolid(skin)), packedLight, OverlayTexture.NO_OVERLAY, alpha);
         AnimUtils.renderPartOverBone(left ? model.leftSleeve : model.rightSleeve, bone, stack,
            buffers.getBuffer(RenderType.entityTranslucent(skin)), packedLight, OverlayTexture.NO_OVERLAY, alpha);
      } finally {
         stack.popPose();
      }
   }
}
