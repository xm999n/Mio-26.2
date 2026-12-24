/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.gui.screens;

import dev.dio.client.ClientAccess;
import dev.dio.client.render.text.LanguageTable;
import dev.dio.mixin.MinecraftAccessor;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class ConfirmGameCloseScreen extends ConfirmScreen {
   public ConfirmGameCloseScreen() {
      super(
         new CloseConfirmationHandler(),
         Component.literal(LanguageTable.tr("Confirm Game Close")),
         Component.literal(LanguageTable.tr("Are you sure that you want to close minecraft?")),
         Component.literal(LanguageTable.tr("Yes")),
         Component.literal(LanguageTable.tr("No"))
      );
   }

   private static final class CloseConfirmationHandler implements BooleanConsumer, ClientAccess {
      @Override
      public void accept(boolean confirmed) {
         if (!((dev.dio.mixin.GuiAccessor)ClientAccess.dioMinecraft.gui).dio$isDisconnecting()) {
            Minecraft client = ClientAccess.dioMinecraft;
            client.gui.setScreen(null);
         }

         if (confirmed) {
            Minecraft client = ClientAccess.dioMinecraft;
            client.stop();
         } else {
            Minecraft client = ClientAccess.dioMinecraft;
            long windowHandle = (client.getWindow()).handle();
            GLFW.glfwSetWindowShouldClose(windowHandle, false);
         }
      }
   }
}

