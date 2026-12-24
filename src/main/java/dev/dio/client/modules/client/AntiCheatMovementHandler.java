/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.modules.client;

import dev.dio.client.ClientAccess;
import dev.dio.client.ClientContext;
import dev.dio.client.events.PacketEvent;
import dev.dio.client.utils.movement.MovementPhysics;
import dev.dio.client.utils.movement.MovementSpeedTracker;
import dev.dio.client.utils.network.PacketSender;
import dev.dio.client.utils.entity.PlayerStateUtils;
import dev.dio.client.settings.Setting;
import dev.dio.client.settings.options.AntiCheatRotationsChoice;

import dev.dio.mixin.ServerboundMovePlayerPacketAccessor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;

public final class AntiCheatMovementHandler implements ClientAccess {
   private final AntiCheatModule module;

   public AntiCheatMovementHandler(AntiCheatModule antiCheatModule) {
      this.module = antiCheatModule;
   }

   public boolean isBaritoneCompatibilityOverrideActive() {
      return false;
   }

   boolean shouldOffsetPacketYaw(ServerboundMovePlayerPacket packet) {

      if (!MovementPhysics.isLocalPlayerMoving()) {
         MovementSpeedTracker speedTracker = ClientContext.movementSpeedTracker;
         double averageSpeed = speedTracker.getAverageSpeed();
         if (averageSpeed < 5.0D) {
            return false;
         }
      }

      Setting<Boolean> twoBTwoTSetting = this.module.value2b2tSetting;
      Boolean twoBTwoTEnabled = twoBTwoTSetting.getValue();
      if (!twoBTwoTEnabled) {
         return false;
      }

      if (PlayerStateUtils.isFallFlying()) {
         return false;
      }

      if (packet != null) {
         boolean inventoryScreenWithPlayerMenu = ClientAccess.dioMinecraft.screen instanceof AbstractContainerScreen
            && ClientAccess.dioMinecraft.player.containerMenu
               == ClientAccess.dioMinecraft.player.inventoryMenu;
         if (!packet.hasRotation() && !inventoryScreenWithPlayerMenu) {
            return false;
         }
      }

      return this.module.movementYawOffsetEnabled
         || packet == null;
   }

   public void onPacketSend(PacketEvent.Send event) {
      if (event.getPacket() instanceof ServerboundMovePlayerPacket packet && this.shouldOffsetPacketYaw(packet)) {
         ((ServerboundMovePlayerPacketAccessor)packet).setYaw(packet.getYRot(0.0F) + AntiCheatModule.ROTATION_JITTER_STEP);
      }
   }

   public void prepareMovement() {

      if (this.shouldPrepareMovement()) {
         Setting<AntiCheatRotationsChoice> rotationModeSetting = this.module.rotationsSetting;
         if (rotationModeSetting.getValue() == AntiCheatRotationsChoice.SILENT) {
            LocalPlayer playerForX = ClientAccess.dioMinecraft.player;
            double playerX = playerForX.getX();
            LocalPlayer playerForY = ClientAccess.dioMinecraft.player;
            double playerY = playerForY.getY();
            LocalPlayer playerForZ = ClientAccess.dioMinecraft.player;
            double playerZ = playerForZ.getZ();
            LocalPlayer playerForYaw = ClientAccess.dioMinecraft.player;
            float playerYaw = playerForYaw.getYRot();
            LocalPlayer playerForPitch = ClientAccess.dioMinecraft.player;
            float playerPitch = playerForPitch.getXRot();
            LocalPlayer playerForGround = ClientAccess.dioMinecraft.player;
            boolean capturedOnGround = playerForGround.onGround();
            PacketSender.sendPositionRotation(
               playerX, playerY, playerZ, playerYaw, playerPitch, capturedOnGround
            );
         }
      }
   }

   public boolean shouldPrepareMovement() {
      return this.shouldOffsetPacketYaw(null);
   }

}

