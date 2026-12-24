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
import dev.dio.client.managers.RotationManager;
import dev.dio.client.utils.world.HoleInfo;
import dev.dio.client.utils.math.Vec3Utils;
import dev.dio.client.settings.NamedEntry;

import java.util.Comparator;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public enum HoleSnapPriorityChoice implements ClientAccess, NamedEntry {
   DISTANCE("Distance", Comparator.comparing((HoleInfo hole) -> {
      BlockPos block = hole.pos();
      Vec3 center = Vec3.atCenterOf(block);
      LocalPlayer capturedPlayer = ClientAccess.dioMinecraft.player;
      Vec3 playerPosition = capturedPlayer.position();
      return Vec3Utils.horizontalDistance(center, playerPosition);
   })),
   CROSSHAIR("Crosshair", Comparator.comparing((HoleInfo hole) -> {
      GameRenderer gameRenderer = ClientAccess.dioMinecraft.gameRenderer;
      Camera camera = gameRenderer.getMainCamera();
      float cameraYaw = camera.yaw();

      BlockPos block = hole.pos();
      Vec3 center = Vec3.atCenterOf(block);

      float targetYaw = RotationManager.getRotationsToPosition(center)[0];
      float yawDifference = Mth.degreesDifferenceAbs(cameraYaw, targetYaw);
      return yawDifference;
   }));

   private final String displayName;
   private final Comparator<HoleInfo> comparator;

   @Override
   public String getName() {
      return this.displayName;
   }

   HoleSnapPriorityChoice(String displayName, Comparator<HoleInfo> comparator) {
      this.displayName = displayName;
      this.comparator = comparator;
   }

   public Comparator<HoleInfo> getComparator() {
      return this.comparator;
   }
}


