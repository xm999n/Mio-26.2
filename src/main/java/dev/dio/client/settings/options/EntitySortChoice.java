/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.settings.options;

import dev.dio.client.ClientAccess;
import dev.dio.client.utils.entity.EntityUtils;
import dev.dio.client.managers.RotationManager;
import dev.dio.client.settings.NamedEntry;
import java.util.Comparator;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

public enum EntitySortChoice implements NamedEntry {
   DISTANCE("Distance", Comparator.comparingDouble((Entity entity) -> {
      LocalPlayer player = ClientAccess.dioMinecraft.player;
      float distance = entity.distanceTo(player);
      return distance;
   })),
   CROSSHAIR("Crosshair", Comparator.comparingDouble((Entity entity) -> {
      GameRenderer renderer = ClientAccess.dioMinecraft.gameRenderer;
      Camera camera = renderer.getMainCamera();
      float cameraYaw = camera.yaw();
      float targetYaw = RotationManager.getRotationsToEntity(entity)[0];
      return Mth.degreesDifferenceAbs(cameraYaw, targetYaw);
   })),
   HEALTH("Health", Comparator.comparingDouble(EntityUtils::getHealthWithAbsorption));

   private final String name;
   private final Comparator<Entity> comparator;

   EntitySortChoice(String name, Comparator<Entity> comparator) {
      this.name = name;
      this.comparator = comparator;
   }

   @Override
   public String getName() {
      return this.name;
   }

   public Comparator<Entity> getComparator() {
      return this.comparator;
   }

}

