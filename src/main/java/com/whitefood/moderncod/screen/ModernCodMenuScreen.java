package com.whitefood.moderncod.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Menus with the vanilla blurred background and a content layer below their widgets. */
public abstract class ModernCodMenuScreen extends Screen {
   protected HeaderAndFooterLayout layout;

   protected ModernCodMenuScreen(Component title) {
      super(title);
   }

   @Override
   protected final void init() {
      super.init();
      this.layout = new HeaderAndFooterLayout(this);
      this.layout.addTitleHeader(this.title, this.font);
      // Screen clears the renderable list before rebuilding widgets on resize.
      this.addRenderableOnly(this::renderContent);
      this.initWidgets();
      this.layout.arrangeElements();
      this.layout.visitWidgets(this::addRenderableWidget);
   }

   @Override
   public final void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
      // Screen.render applies the background blur before visiting renderables in order.
      super.render(gui, mouseX, mouseY, partialTick);
   }

   protected FrameLayout centeredContent() {
      return layout.addToContents(new FrameLayout(width, layout.getContentHeight()));
   }

   protected void addDoneButton() {
      layout.addToFooter(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).width(Button.BIG_WIDTH).build());
   }

   protected abstract void initWidgets();

   protected void renderContent(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {}
}
