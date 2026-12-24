/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.gui.components;

import dev.dio.client.gui.panels.Panel;
import dev.dio.client.ClientAccess;
import dev.dio.client.gui.screens.TradeManagerScreen;
import dev.dio.client.gui.screens.TradeEditorScreen;
import dev.dio.client.gui.components.ActionButtonComponent;
import dev.dio.client.gui.CloseState;
import dev.dio.client.gui.components.StringSettingComponent;
import dev.dio.client.settings.Setting;
import dev.dio.client.settings.StringSetting;

public class CreateTradePanel extends Panel implements ClientAccess {
   private final StringSetting nameSetting = new StringSetting("Name", "");
   private final TradeManagerScreen managerScreen;

   public CreateTradePanel(TradeManagerScreen screen) {
      super("Trade");
      this.setX(
         this.getX()
            + this.getWidth()
            + 4
      );
      this.managerScreen = screen;
      this.registerChild(
         new StringSettingComponent(
            this,
            CloseState.ALWAYS_OPEN,
            this.nameSetting
         )
      );
      this.registerChild(
         new ActionButtonComponent(this, "Create", this::createTrade)
      );
   }

   private void createTrade() {
      if (!(this.nameSetting.getValue()).isBlank()) {
         TradeEditorScreen editorScreen = new TradeEditorScreen(
            this.nameSetting.getValue()
         );
         editorScreen.setParentScreen(
            this.managerScreen
         );
         ClientAccess.dioMinecraft.setScreen(editorScreen);
      }
   }

}

