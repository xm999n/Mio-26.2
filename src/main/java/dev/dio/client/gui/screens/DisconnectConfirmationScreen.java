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

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;

public class DisconnectConfirmationScreen extends ConfirmScreen {
   public DisconnectConfirmationScreen(Runnable confirmationAction) {
      super(
         new ConfirmationCallback(confirmationAction),
         Component.literal(LanguageTable.tr("Confirm Disconnect")),
         Component.literal(LanguageTable.tr("Are you sure that you want to disconnect?")),
         Component.literal(LanguageTable.tr("Yes")),
         Component.literal(LanguageTable.tr("No"))
      );
   }

   private record ConfirmationCallback(Runnable confirmationAction)
      implements BooleanConsumer,
      ClientAccess {
      @Override
      public void accept(boolean confirmed) {
         ClientAccess.dioMinecraft.gui.setScreen(null);
         if (confirmed) {
            this.confirmationAction.run();
         }
      }
   }
}

