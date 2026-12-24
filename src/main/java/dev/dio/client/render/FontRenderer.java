/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.render;

import dev.dio.client.ClientAccess;
import dev.dio.client.ClientContext;
import dev.dio.client.modules.client.FontsModule;
import dev.dio.client.modules.player.NameProtectModule;
import dev.dio.client.render.text.LanguageTable;
import dev.dio.client.settings.options.FontsStyleChoice;

import com.mojang.blaze3d.vertex.PoseStack;
import java.awt.Color;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.ARGB;

public final class FontRenderer implements ClientAccess {
   private static final NameProtectModule nameProtect = (NameProtectModule)ClientContext.getModule(NameProtectModule.class);
   public static final FontRenderer INSTANCE = new FontRenderer();
   private AtlasTextRenderer renderer;

   public AtlasTextRenderer createRenderer() {
      FontsModule fonts = FontsModule.INSTANCE;
      return AtlasTextRenderer.create(
         fonts.fontSetting.getValue(),
         fonts.sizeSetting.getValue() * 2,
         fonts.styleSetting.getValue(),
         fonts.getLanguages()
      );
   }

   public int getHeight() {
      if (FontsModule.INSTANCE.isToggled()
         && this.renderer != null) {
         return this.getRenderer().getHeight() - 1;
      } else {
         if (ClientAccess.dioMinecraft.font == null) {
            return 9;
         }
         java.util.Objects.requireNonNull(ClientAccess.dioMinecraft.font);
         return 9;
      }
   }

   public void flush() {
      this.getRenderer().flush();
   }

   public boolean isFontLoading() {
      return FontsModule.INSTANCE.hasReloadCooldown();
   }

   public AtlasTextRenderer getRenderer() {
      if (this.renderer == null) {
         this.renderer = this.createRenderer();
      }

      return this.renderer;
   }

   public static int getZOffset() {
      return 0;
   }

   public static int getTranslate() {
      return FontsModule.INSTANCE
         .translateSetting
         .getValue();
   }

   public static int getShift() {
      return FontsModule.INSTANCE.shiftSetting.getValue();
   }

   public static float getShadowOffset() {
      return FontsModule.INSTANCE.shadowSetting.getValue();
   }

   private FontRenderer() {
   }

   public float getWidth(String text) {
      text = LanguageTable.tr(text);
      if (nameProtect.isToggled()
         && !this.isWorldUnavailable()) {
         text = nameProtect.protectNames(text);
      }

      return FontsModule.INSTANCE.isToggled()
            && this.renderer != null
         ? this.getRenderer().getWidth(text)
         : ClientAccess.dioMinecraft.font.width(text);
   }

   public static String capitalize(Object value) {
      return Character.toUpperCase(value.toString().charAt(0)) + value.toString().toLowerCase().substring(1);
   }

   public static String sanitizeFileName(String name) {
      return name.replaceAll("[^a-zA-Z0-9.\\-]", "_");
   }

   public void drawWithoutShadow(
      PoseStack poses, String text, float x, float y, Color color
   ) {
      this.drawWithoutShadow(
         poses, Component.nullToEmpty(text), x, y, color
      );
   }

   public void setRenderer(AtlasTextRenderer renderer) {
      if (renderer != null) {
         this.renderer = renderer;
      }
   }

   public static boolean containsCharacter(String text, int character) {
      for (int index = 0; index < text.length(); index++) {
         if (text.charAt(index) == character) {
            return true;
         }
      }
      return false;
   }

   public float getWidth(FormattedCharSequence sequence) {
      StringBuilder text = new StringBuilder();
      sequence.accept((index, style, codePoint) -> {
         text.appendCodePoint(codePoint);
         return true;
      });
      return this.getWidth(text.toString());
   }

   public void drawWithShadow(
      PoseStack poses, Component text, float x, float y, int argb
   ) {
      this.drawWithShadow(poses, text, x, y, argb, DisplayMode.NORMAL);
   }

   public void drawWithShadow(
      PoseStack poses, Component text, float x, float y, int argb, DisplayMode displayMode
   ) {
      if (ARGB.alpha(argb) == 0) {
         return;
      }
      text = LanguageTable.localize(text);
      if (FontsModule.INSTANCE.isToggled()) {
         this.getRenderer()
            .draw(
               poses, text.getVisualOrderText(), x, y, argb, true
            );
      } else {
         this.drawVanilla(poses, text, x, y, argb, true, displayMode);
      }
   }

   public void drawWithoutShadow(
      PoseStack poses, Component text, float x, float y, Color color
   ) {
      this.drawWithoutShadow(poses, text, x, y, color.hashCode(), DisplayMode.NORMAL);
   }

   public void drawWithoutShadow(
      PoseStack poses, String text, float x, float y, int argb, DisplayMode displayMode
   ) {
      this.drawWithoutShadow(poses, Component.nullToEmpty(text), x, y, argb, displayMode);
   }

   public void drawWithoutShadow(
      PoseStack poses, Component text, float x, float y, int argb, DisplayMode displayMode
   ) {
      if (ARGB.alpha(argb) == 0) {
         return;
      }
      text = LanguageTable.localize(text);
      if (FontsModule.INSTANCE.isToggled()) {
         this.getRenderer()
            .draw(
               poses, text.getVisualOrderText(), x, y, argb, false
            );
      } else {
         this.drawVanilla(poses, text, x, y, argb, false, displayMode);
      }
   }

   private void drawVanilla(PoseStack poses, Component text, float x, float y, int argb, boolean shadow, DisplayMode displayMode) {
      net.minecraft.client.gui.Font.PreparedText prepared = ClientAccess.dioMinecraft.font.prepareText(
         text.getVisualOrderText(), x, y, argb, shadow, false, 0
      );
      ImmediateDioBufferSource buffers = new ImmediateDioBufferSource(2048);
      prepared.visit(new net.minecraft.client.gui.Font.GlyphVisitor() {
         @Override
         public void acceptGlyph(net.minecraft.client.gui.font.TextRenderable.Styled renderable) {
            net.minecraft.client.renderer.rendertype.RenderType renderType = renderable.renderType(displayMode);
            renderable.render(poses.last().pose(), buffers.getBuffer(renderType), 15728880, false);
         }
      });
      buffers.endBatch();
   }
   public float getWidth(Component component) {
      return this.getWidth(LanguageTable.localize(component).getString());
   }

   public void drawWithShadow(
      PoseStack poses, Component text, float x, float y, float scale, Color color
   ) {
      poses.pushPose();
      try {
         poses.scale(scale, scale, scale);
         this.drawWithShadow(poses, text, x / scale, y / scale, color);
      } finally {
         poses.popPose();
      }
   }

   public void drawWithShadow(
      PoseStack poses, String text, float x, float y, float scale, Color color
   ) {
      this.drawWithShadow(
         poses, Component.nullToEmpty(text), x, y, scale, color
      );
   }

   public void drawWithShadow(
      PoseStack poses, Component text, float x, float y, Color color
   ) {
      this.drawWithShadow(poses, text, x, y, color.hashCode());
   }

   public void drawWithShadow(
      PoseStack poses, Component text, float x, float y, Color color, DisplayMode displayMode
   ) {
      this.drawWithShadow(poses, text, x, y, color.hashCode(), displayMode);
   }

   public void drawWithShadow(
      PoseStack poses, String text, float x, float y, Color color, DisplayMode displayMode
   ) {
      this.drawWithShadow(poses, Component.nullToEmpty(text), x, y, color.hashCode(), displayMode);
   }

   public void drawWithShadow(
      PoseStack poses, String text, float x, float y, Color color
   ) {
      this.drawWithShadow(
         poses, Component.nullToEmpty(text), x, y, color
      );
   }

   public static String capitalizeWords(Object value) {
      StringBuilder result = new StringBuilder();
      String text = value.toString();

      for (String word : text.split(" ")) {
         result.append(capitalize(word));
         result.append(" ");
      }

      result.deleteCharAt(Math.max(result.length() - 1, 0));
      return result.toString();
   }
}


