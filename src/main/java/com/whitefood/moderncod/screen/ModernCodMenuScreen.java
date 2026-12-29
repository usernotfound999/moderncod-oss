package com.whitefood.moderncod.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Menus with the vanilla blurred background and a content layer below their widgets. */
public abstract class ModernCodMenuScreen extends Screen {
   protected ModernCodMenuScreen(Component title) {
      super(title);
   }

   @Override
   protected final void init() {
      super.init();
      this.calculateLayout();
      // Screen clears the renderable list before rebuilding widgets on resize.
      this.addRenderableOnly(this::renderContent);
      this.initWidgets();
   }

   @Override
   public final void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
      // Screen.render applies the background blur before visiting renderables in order.
      super.render(gui, mouseX, mouseY, partialTick);
   }

   protected abstract void calculateLayout();

   protected abstract void initWidgets();

   protected abstract void renderContent(GuiGraphics gui, int mouseX, int mouseY, float partialTick);
}
