/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.modules.misc;

import dev.dio.client.ClientAccess;
import dev.dio.client.events.CameraSetupEvent;
import dev.dio.client.events.ScreenChangeEvent;
import dev.dio.client.events.EventHandler;
import dev.dio.client.modules.Module;
import dev.dio.client.modules.ModuleCategory;

import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class HeavenModule extends Module {
   private long deathTimeMillis;

   @EventHandler
   private void onCameraSetupEvent(CameraSetupEvent event) {
      if (!(ClientAccess.dioMinecraft.screen instanceof DeathScreen)) {
         return;
      }
      long elapsedSinceDeath = System.currentTimeMillis() - this.deathTimeMillis;

      float clampedElapsed = (float)Mth.clamp(elapsedSinceDeath, 0L, 10000L);

      float riseProgress = clampedElapsed / 10000.0F;
      Vec3 capturedPosition = event.getPosition();

      double riseOffset = riseProgress * 400.0F;
      Vec3 position = capturedPosition.add(0.0D, riseOffset, 0.0D);
      Axis yAxis = Axis.Y;
      double capturedY = position.y;

      double heightLimit = 400.0D;
      double clampedY = Math.min(capturedY, heightLimit);
      position = position.with(yAxis, clampedY);
      event.setPosition(position);
      event.cancel();
   }

   @EventHandler
   private void onScreenChange(ScreenChangeEvent.AfterInit event) {
      if (event.getNewScreen() instanceof DeathScreen) {
         this.deathTimeMillis = System.currentTimeMillis();
      }
   }

   public HeavenModule() {
      super("Heaven", "Brings you to heaven after you die.", ModuleCategory.MISC, new String[0]);
   }

}

