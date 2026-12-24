/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.dio.client.ClientAccess;
import dev.dio.client.events.HudRenderEvent;
import dev.dio.client.modules.player.NameProtectModule;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Shared HUD drawing used by both the screen path and the plain in-game path.
 */
public final class ClientHudRenderer implements ClientAccess {
   public static void render(GuiGraphicsExtractor graphics) {
      if (dioMinecraft.level == null) {
         return;
      }
      boolean wasBypassed = NameProtectModule.replacementBypassed;
      NameProtectModule.replacementBypassed = false;

      PoseStack poses = GuiProjectionUtils.toPoseStack(graphics);
      if (!dioMinecraft.options.hideGui
         && !dioMinecraft.debugEntries.isOverlayVisible()) {
         ClientAccess.eventBus.post(HudRenderEvent.Before.create(poses, graphics, RenderUtils.getPartialTick()));
         ClientAccess.eventBus.post(HudRenderEvent.create(poses, graphics, RenderUtils.getPartialTick()));
      }
      ClientAccess.eventBus.post(HudRenderEvent.Unconditional.create(poses, graphics, RenderUtils.getPartialTick()));
      GuiDrawUtils.flush();

      if (wasBypassed) {
         NameProtectModule.replacementBypassed = true;
      }
   }

   private ClientHudRenderer() {
   }
}
