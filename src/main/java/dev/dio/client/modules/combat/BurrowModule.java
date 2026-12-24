/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.modules.combat;

import dev.dio.client.ClientAccess;
import dev.dio.client.ClientContext;
import dev.dio.client.events.EventHandler;
import dev.dio.client.events.LocalPlayerTickEvent;
import dev.dio.client.managers.RotationManager;
import dev.dio.client.modules.Module;
import dev.dio.client.modules.ModuleCategory;
import dev.dio.client.settings.BooleanSetting;
import dev.dio.client.settings.EnumSetting;
import dev.dio.client.settings.NamedEntry;
import dev.dio.client.settings.NumberSetting;
import dev.dio.client.settings.Setting;
import dev.dio.client.utils.ElapsedTimer;
import dev.dio.client.utils.chat.ChatUtils;
import dev.dio.client.utils.entity.PlayerStateUtils;
import dev.dio.client.utils.inventory.InventoryUtils;
import dev.dio.client.utils.movement.MovementPhysics;
import dev.dio.client.utils.network.PacketSender;
import dev.dio.client.utils.world.BlockInteractionUtils;
import dev.dio.client.utils.world.WorldUtils;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BurrowModule extends Module {
   // Stand-in for the desync offset the original client pulled from its AntiCheat module.
   private static final double DESYNC_OFFSET = 0.03D;

   private final Setting<RotateMode> rotateSetting;
   private final Setting<LagMode> lagSetting;
   private final Setting<LagMode> moveLagSetting;
   private final Setting<Boolean> disableSetting;
   private final Setting<Boolean> jumpDisableSetting;
   private final Setting<Integer> delaySetting;
   private final Setting<Integer> webTimeSetting;
   private final Setting<Boolean> enderChestSetting;
   private final Setting<Boolean> antiLagSetting;
   private final Setting<Boolean> singleBlockSetting;
   private final Setting<Boolean> detectMiningSetting;
   private final Setting<Boolean> headFillSetting;
   private final Setting<Boolean> enderChestFillSetting;
   private final Setting<Boolean> usingPauseSetting;
   private final Setting<Boolean> downSetting;
   private final Setting<Boolean> noSelfPositionSetting;
   private final Setting<Boolean> packetPlaceSetting;
   private final Setting<Boolean> airPlaceSetting;
   private final Setting<Boolean> soundSetting;
   private final Setting<Integer> blocksPerSetting;
   private final Setting<Boolean> breakCrystalSetting;
   private final Setting<Boolean> waitSetting;
   private final Setting<Boolean> fakeMoveSetting;
   private final Setting<Boolean> centerSetting;
   private final Setting<Double> preCorrectSetting;
   private final Setting<Double> moveDistanceSetting;
   private final Setting<Double> moveDistanceTwoSetting;
   private final Setting<Double> correctSetting;
   private final Setting<Double> yOffsetSetting;
   private final Setting<Boolean> inventorySetting;
   private final Setting<Double> smartXzSetting;
   private final Setting<Double> smartUpSetting;
   private final Setting<Double> smartDownSetting;
   private final Setting<Double> smartDistanceSetting;

   private final List<BlockPos> placedPositions = new ArrayList<>();
   private final ElapsedTimer fillTimer = new ElapsedTimer();
   private final ElapsedTimer webTimer = new ElapsedTimer();

   private int placedCount;
   private Vec3 rotationOrigin = Vec3.ZERO;

   public BurrowModule() {
      super("Burrow", "Places blocks inside your hitbox so you keep your position.", ModuleCategory.COMBAT);

      this.rotateSetting = this.add(new EnumSetting<>("RotateMode", RotateMode.BYPASS));
      this.lagSetting = this.add(new EnumSetting<>("LagMode", LagMode.TROLL_HACK));
      this.fakeMoveSetting = this.add(new BooleanSetting("FakeMove", true).markVisibilityDependency());
      this.moveLagSetting = this.add(new EnumSetting<>("MoveLagMode", LagMode.SMART)).dependsOn(this.fakeMoveSetting);
      this.disableSetting = this.add(new BooleanSetting("Disable", true));

      Predicate<Boolean> persistentVisibility = unused -> !this.disableSetting.getValue();
      this.jumpDisableSetting = this.add(new BooleanSetting("JumpDisable", true, persistentVisibility));
      this.delaySetting = this.add(new NumberSetting<>(
         "Delay", 500, 0, 1000, unused -> !this.disableSetting.getValue()
      ).withUnit("ms"));

      this.webTimeSetting = this.add(new NumberSetting<>("WebTime", 0, 0, 500).withUnit("ms"));
      this.enderChestSetting = this.add(new BooleanSetting("EnderChest", true));
      this.antiLagSetting = this.add(new BooleanSetting("AntiLag", false));
      this.singleBlockSetting = this.add(new BooleanSetting("SingleBlock", false));
      this.detectMiningSetting = this.add(new BooleanSetting("DetectMining", false));
      this.headFillSetting = this.add(new BooleanSetting("HeadFill", false).markVisibilityDependency());
      this.enderChestFillSetting = this.add(new BooleanSetting("2QE_", false)).dependsOn(this.headFillSetting);
      this.usingPauseSetting = this.add(new BooleanSetting("UsingPause", false));
      this.downSetting = this.add(new BooleanSetting("Down", true));
      this.noSelfPositionSetting = this.add(new BooleanSetting("NoSelfPos", false));
      this.packetPlaceSetting = this.add(new BooleanSetting("PacketPlace", true));
      this.airPlaceSetting = this.add(new BooleanSetting("AirPlace", false));
      this.soundSetting = this.add(new BooleanSetting("Sound", true));
      this.blocksPerSetting = this.add(new NumberSetting<>("BlocksPer", 4, 1, 4));
      this.breakCrystalSetting = this.add(new BooleanSetting("Break", true));
      this.waitSetting = this.add(new BooleanSetting("Wait", true)).dependsOn(this.disableSetting);

      Predicate<Boolean> fakeMoveVisibility = unused -> this.fakeMoveSetting.getValue();
      Predicate<Double> fakeMoveNumberVisibility = unused -> this.fakeMoveSetting.getValue();
      this.centerSetting = this.add(new BooleanSetting("AllowCenter", true, fakeMoveVisibility));
      this.preCorrectSetting = this.add(new NumberSetting<Double>("PreCorrect", 0.25D, 0.0D, 1.0D, fakeMoveNumberVisibility));
      this.moveDistanceSetting = this.add(new NumberSetting<Double>("MoveDis", 0.25D, 0.0D, 1.0D, fakeMoveNumberVisibility));
      this.moveDistanceTwoSetting = this.add(new NumberSetting<Double>("MoveDis2", 0.25D, 0.0D, 1.0D, fakeMoveNumberVisibility));
      this.correctSetting = this.add(new NumberSetting<Double>("Correct", 0.25D, 0.0D, 1.0D, fakeMoveNumberVisibility));
      this.yOffsetSetting = this.add(new NumberSetting<Double>("YOffset", 0.01D, 0.0D, 1.0D, fakeMoveNumberVisibility));

      this.inventorySetting = this.add(new BooleanSetting("InventorySwap", true));

      Predicate<Double> smartVisibility = unused -> this.lagSetting.getValue() == LagMode.SMART
         || this.moveLagSetting.getValue() == LagMode.SMART;
      this.smartXzSetting = this.add(new NumberSetting<>("SmartXZ", 3.0D, 0.0D, 10.0D, smartVisibility).withUnit("m"));
      this.smartUpSetting = this.add(new NumberSetting<>("SmartUp", 3.0D, 0.0D, 10.0D, smartVisibility).withUnit("m"));
      this.smartDownSetting = this.add(new NumberSetting<>("SmartDown", 3.0D, 0.0D, 10.0D, smartVisibility).withUnit("m"));
      this.smartDistanceSetting = this.add(new NumberSetting<>("SmartDistance", 2.0D, 0.0D, 10.0D, smartVisibility).withUnit("m"));
   }

   @Override
   public void onEnable() {
      if (this.isWorldUnavailable()) {
         this.disable();
         return;
      }

      this.placedPositions.clear();
      this.placedCount = 0;
      this.rotationOrigin = ClientAccess.dioMinecraft.player.position();
      this.fillTimer.clear();
      this.webTimer.clear();
   }

   @Override
   public void onDisable() {
      this.placedPositions.clear();
      this.placedCount = 0;
   }

   @EventHandler
   private void onLocalPlayerTick(LocalPlayerTickEvent event) {
      if (this.isWorldUnavailable()) {
         return;
      }

      LocalPlayer player = ClientAccess.dioMinecraft.player;
      if (!player.isAlive()) {
         return;
      }

      if (this.inventorySetting.getValue() && this.isContainerScreenOpen()) {
         return;
      }

      this.slowDownInBlock(player);

      if (!this.disableSetting.getValue() && this.jumpDisableSetting.getValue() && player.input.keyPresses.jump()) {
         this.disable();
         return;
      }

      if (PlayerStateUtils.isInCobweb(player)) {
         this.webTimer.reset();
         return;
      }

      if (this.usingPauseSetting.getValue() && player.isUsingItem()) {
         return;
      }

      if (!this.webTimer.hasElapsed(this.webTimeSetting.getValue())) {
         return;
      }

      if (!this.disableSetting.getValue() && !this.fillTimer.hasElapsed(this.delaySetting.getValue())) {
         return;
      }

      if (!player.onGround()) {
         return;
      }

      BlockPos playerPosition = PlayerStateUtils.getLocalRoundedBlockPosition();
      if (this.antiLagSetting.getValue() && !this.hasCollisionInBox(new AABB(playerPosition.below()))) {
         return;
      }

      if (this.singleBlockSetting.getValue() && player.isInWall()) {
         if (this.disableSetting.getValue()) {
            this.disable();
         }
         return;
      }

      this.placedPositions.clear();
      this.placedCount = 0;

      double offset = this.singleBlockSetting.getValue() ? 0.0D : DESYNC_OFFSET;
      BlockPos feetCornerOne = this.cornerPosition(player, offset, offset, 0.5D);
      BlockPos feetCornerTwo = this.cornerPosition(player, -offset, offset, 0.5D);
      BlockPos feetCornerThree = this.cornerPosition(player, offset, -offset, 0.5D);
      BlockPos feetCornerFour = this.cornerPosition(player, -offset, -offset, 0.5D);
      BlockPos headCornerOne = this.cornerPosition(player, offset, offset, 1.5D);
      BlockPos headCornerTwo = this.cornerPosition(player, -offset, offset, 1.5D);
      BlockPos headCornerThree = this.cornerPosition(player, offset, -offset, 1.5D);
      BlockPos headCornerFour = this.cornerPosition(player, -offset, -offset, 1.5D);
      BlockPos downCornerOne = this.cornerPosition(player, offset, offset, -1.0D);
      BlockPos downCornerTwo = this.cornerPosition(player, -offset, offset, -1.0D);
      BlockPos downCornerThree = this.cornerPosition(player, offset, -offset, -1.0D);
      BlockPos downCornerFour = this.cornerPosition(player, -offset, -offset, -1.0D);

      boolean feetBlocked = !this.canPlace(feetCornerOne)
         && !this.canPlace(feetCornerTwo)
         && !this.canPlace(feetCornerThree)
         && !this.canPlace(feetCornerFour);

      boolean headFillPlacement = feetBlocked
         && this.headFillSetting.getValue()
         && (this.canPlace(headCornerOne) || this.canPlace(headCornerTwo) || this.canPlace(headCornerThree) || this.canPlace(headCornerFour));

      boolean downBlocked = !this.downSetting.getValue()
         || (!this.canPlace(downCornerOne) && !this.canPlace(downCornerTwo) && !this.canPlace(downCornerThree) && !this.canPlace(downCornerFour));

      if (feetBlocked && downBlocked && !headFillPlacement) {
         if (!this.waitSetting.getValue() && this.disableSetting.getValue()) {
            this.disable();
         }
         return;
      }

      BlockPos headPosition = playerPosition.above(2);
      boolean above = headFillPlacement
         || player.isVisuallyCrawling()
         || this.isTrapped(headPosition)
         || this.isTrapped(headPosition.east())
         || this.isTrapped(headPosition.west())
         || this.isTrapped(headPosition.south())
         || this.isTrapped(headPosition.north())
         || this.isTrapped(headPosition.east().south())
         || this.isTrapped(headPosition.west().south())
         || this.isTrapped(headPosition.east().north())
         || this.isTrapped(headPosition.west().north());

      boolean rotate = this.rotateSetting.getValue() == RotateMode.NORMAL;

      this.attackCrystals(feetCornerOne);
      this.attackCrystals(feetCornerTwo);
      this.attackCrystals(feetCornerThree);
      this.attackCrystals(feetCornerFour);

      if (above) {
         if (!this.fakeMoveSetting.getValue()) {
            if (!this.waitSetting.getValue() && this.disableSetting.getValue()) {
               this.disable();
            }
            return;
         }

         if (!this.fakeMove()) {
            return;
         }
      } else {
         double packetX = player.getX();
         double packetY = player.getY();
         double packetZ = player.getZ();
         PacketSender.sendPosition(packetX, packetY + 0.4199999868869781D, packetZ, false);
         PacketSender.sendPosition(packetX, packetY + 0.7531999805212017D, packetZ, false);
         PacketSender.sendPosition(packetX, packetY + 0.9999957640154541D, packetZ, false);
         PacketSender.sendPosition(packetX, packetY + 1.1661092609382138D, packetZ, false);
         this.rotationOrigin = new Vec3(packetX, packetY + 1.1661092609382138D, packetZ);
      }

      this.fillTimer.reset();

      InventoryUtils.SwapSlot blockSlot = this.findBlockSlot();
      if (!blockSlot.isFound()) {
         ChatUtils.printChat(Component.literal(this.getDisplayName() + " is out of blocks!"), ChatUtils.createSignature(-1));
         this.disable();
         return;
      }

      int previousSlot = InventoryUtils.getSelectedSlot();
      InventoryUtils.swapTo(blockSlot);
      try {
         if (this.rotateSetting.getValue() == RotateMode.BYPASS) {
            if (above) {
               float eyeHeight = player.getEyeHeight(player.getPose());
               Vec3 target = this.rotationOrigin.add(0.0D, eyeHeight, 0.0D);
               float[] angles = RotationManager.getRotationsToPosition(target);
               ClientContext.rotationManager.requestRotation(angles, 100, true);
            } else {
               float[] angles = new float[2];
               angles[0] = player.getYRot();
               angles[1] = 90.0F;
               ClientContext.rotationManager.requestRotation(angles, 100, true);
            }
         }

         this.placeBlock(playerPosition, rotate);
         this.placeBlock(feetCornerOne, rotate);
         this.placeBlock(feetCornerTwo, rotate);
         this.placeBlock(feetCornerThree, rotate);
         this.placeBlock(feetCornerFour, rotate);

         if (this.downSetting.getValue()) {
            this.placeBlock(downCornerOne, rotate);
            this.placeBlock(downCornerTwo, rotate);
            this.placeBlock(downCornerThree, rotate);
            this.placeBlock(downCornerFour, rotate);
         }

         if (this.headFillSetting.getValue() && above) {
            InventoryUtils.SwapSlot chestSlot = this.enderChestFillSetting.getValue() ? this.findEnderChestSlot() : null;
            boolean chestSwapped = chestSlot != null && chestSlot.isFound() && !chestSlot.isInHand();

            if (chestSwapped) {
               InventoryUtils.swapTo(chestSlot);
            }

            try {
               this.placeBlock(headCornerOne, rotate);
               this.placeBlock(headCornerTwo, rotate);
               this.placeBlock(headCornerThree, rotate);
               this.placeBlock(headCornerFour, rotate);
            } finally {
               if (chestSwapped) {
                  InventoryUtils.swapTo(blockSlot);
               }
            }
         }
      } finally {
         InventoryUtils.swapBack(previousSlot, blockSlot);
      }

      this.applyLagMode(above ? this.moveLagSetting.getValue() : this.lagSetting.getValue());

      if (this.disableSetting.getValue()) {
         this.disable();
      }
   }

   private void slowDownInBlock(LocalPlayer player) {
      if (!player.isInWall() || !player.hasEffect(MobEffects.SLOW_FALLING)) {
         return;
      }

      if (!MovementPhysics.isLocalPlayerMoving()) {
         return;
      }

      Vec3 motion = player.getDeltaMovement();
      player.setDeltaMovement(motion.x, -0.01D, motion.z);
   }

   private BlockPos cornerPosition(LocalPlayer player, double xOffset, double zOffset, double yOffset) {
      return BlockPos.containing(player.getX() + xOffset, player.getY() + yOffset, player.getZ() + zOffset);
   }

   private boolean isContainerScreenOpen() {
      return ClientAccess.dioMinecraft.gui.screen() != null
         && !(ClientAccess.dioMinecraft.gui.screen() instanceof InventoryScreen);
   }

   private boolean hasCollisionInBox(AABB bounds) {
      Iterator<VoxelShape> collisions = ClientAccess.dioMinecraft.level
         .getBlockCollisions(ClientAccess.dioMinecraft.player, bounds)
         .iterator();
      return collisions.hasNext();
   }

   private boolean isSelfIntersecting(BlockPos position) {
      return ClientAccess.dioMinecraft.player.getBoundingBox().intersects(new AABB(position));
   }

   private boolean isTrapped(BlockPos position) {
      boolean blocked = this.hasCollisionInBox(new AABB(position)) || WorldUtils.getBlock(position) == Blocks.COBWEB;
      return blocked && this.isSelfIntersecting(position.below(2));
   }

   private boolean canMove(BlockPos position) {
      return ClientAccess.dioMinecraft.level.isEmptyBlock(position)
         && ClientAccess.dioMinecraft.level.isEmptyBlock(position.above());
   }

   private boolean canPlace(BlockPos position) {
      if (this.noSelfPositionSetting.getValue() && position.equals(PlayerStateUtils.getLocalRoundedBlockPosition())) {
         return false;
      }

      if (!WorldUtils.isReplaceable(position)) {
         return false;
      }

      if (!this.airPlaceSetting.getValue() && BlockInteractionUtils.findSupportDirection(position) == null) {
         return false;
      }

      if (this.detectMiningSetting.getValue() && ClientContext.blockBreakTracker.getBreakProgress(position) > 0.0F) {
         return false;
      }

      return BlockInteractionUtils.canPlaceAt(position, false, this.breakCrystalSetting.getValue());
   }

   private void attackCrystals(BlockPos position) {
      if (!this.breakCrystalSetting.getValue()) {
         return;
      }

      BlockInteractionUtils.attackCrystalAt(position, 0);
   }

   private void placeBlock(BlockPos position, boolean rotate) {
      if (this.placedCount >= this.blocksPerSetting.getValue()) {
         return;
      }

      if (this.placedPositions.contains(position) || !this.canPlace(position)) {
         return;
      }

      this.placedPositions.add(position);

      Direction direction = BlockInteractionUtils.findSupportDirection(position);
      boolean placingInAir = direction == null;

      if (placingInAir && !this.airPlaceSetting.getValue()) {
         return;
      }

      this.placedCount++;

      Vec3 hitPosition = this.calculateHitPosition(position, direction);
      if (rotate) {
         float eyeHeight = ClientAccess.dioMinecraft.player.getEyeHeight(ClientAccess.dioMinecraft.player.getPose());
         Vec3 eyePosition = this.rotationOrigin.add(0.0D, eyeHeight, 0.0D);
         float[] angles = RotationManager.getRotationsToPosition(eyePosition);
         ClientContext.rotationManager.requestRotation(angles, 100, true);
      }

      this.playPlaceSound(position);

      if (this.packetPlaceSetting.getValue()) {
         BlockInteractionUtils.placeBlockIgnoringCrystals(position, direction, placingInAir, InteractionHand.MAIN_HAND);
      } else {
         BlockInteractionUtils.placeBlock(position, hitPosition, direction, placingInAir, InteractionHand.MAIN_HAND);
      }
   }

   private Vec3 calculateHitPosition(BlockPos position, Direction direction) {
      int stepX = direction == null ? 0 : direction.getStepX();
      int stepY = direction == null ? 0 : direction.getStepY();
      int stepZ = direction == null ? 0 : direction.getStepZ();

      return new Vec3(
         position.getX() + 0.5D + stepX * 0.5D,
         position.getY() + 0.5D + stepY * 0.5D,
         position.getZ() + 0.5D + stepZ * 0.5D
      );
   }

   private void playPlaceSound(BlockPos position) {
      if (!this.soundSetting.getValue()) {
         return;
      }

      ClientAccess.dioMinecraft.level.playLocalSound(position, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F, false);
   }

   private InventoryUtils.SwapSlot findBlockSlot() {
      InventoryUtils.SwapSlot slot = this.findMainHandSwapSlot(Items.CRYING_OBSIDIAN);
      if (slot.isFound()) {
         return slot;
      }

      slot = this.findMainHandSwapSlot(Items.OBSIDIAN);
      if (slot.isFound()) {
         return slot;
      }

      if (this.enderChestSetting.getValue()) {
         return this.findMainHandSwapSlot(Items.ENDER_CHEST);
      }

      return new InventoryUtils.SwapSlot(-1, false, InteractionHand.MAIN_HAND);
   }

   private InventoryUtils.SwapSlot findEnderChestSlot() {
      return this.findMainHandSwapSlot(Items.ENDER_CHEST);
   }

   private InventoryUtils.SwapSlot findMainHandSwapSlot(Item item) {
      InventoryUtils.SwapSlot slot = InventoryUtils.findSwapSlot(item, this.inventorySetting.getValue());
      if (!slot.isFound() || slot.hand() == InteractionHand.OFF_HAND) {
         return new InventoryUtils.SwapSlot(-1, false, InteractionHand.MAIN_HAND);
      }

      return slot;
   }

   private boolean fakeMove() {
      LocalPlayer player = ClientAccess.dioMinecraft.player;
      BlockPos playerPosition = player.blockPosition();
      double[] offsets = new double[]{1.0D, 0.0D, -1.0D};

      ArrayList<BlockPos> candidates = new ArrayList<>();
      for (double xOffset : offsets) {
         for (double zOffset : offsets) {
            candidates.add(BlockPos.containing(player.getX() + xOffset, player.getY(), player.getZ() + zOffset));
         }
      }

      for (BlockPos candidate : candidates) {
         if (!this.isSelfIntersecting(candidate) || WorldUtils.isReplaceable(candidate)) {
            continue;
         }

         if (this.headFillSetting.getValue() && WorldUtils.isReplaceable(candidate.above())) {
            continue;
         }

         this.gotoPos(candidate);
         return true;
      }

      ArrayList<BlockPos> movable = new ArrayList<>();
      for (BlockPos candidate : candidates) {
         if (playerPosition.equals(candidate) || !this.isSelfIntersecting(candidate) || !this.canMove(candidate)) {
            continue;
         }

         movable.add(candidate);
      }

      if (!movable.isEmpty()) {
         this.gotoPos(this.findClosestPosition(movable));
         return true;
      }

      movable.clear();
      for (BlockPos candidate : candidates) {
         if (playerPosition.equals(candidate) || !this.isSelfIntersecting(candidate)) {
            continue;
         }

         movable.add(candidate);
      }

      if (!movable.isEmpty()) {
         this.gotoPos(this.findClosestPosition(movable));
         return true;
      }

      if (!this.centerSetting.getValue()) {
         return false;
      }

      movable.clear();
      movable.add(BlockPos.containing(player.getX() + 1.0D, player.getY(), player.getZ()));
      movable.add(BlockPos.containing(player.getX() - 1.0D, player.getY(), player.getZ()));
      movable.add(BlockPos.containing(player.getX(), player.getY(), player.getZ() - 1.0D));
      movable.add(BlockPos.containing(player.getX(), player.getY(), player.getZ() + 1.0D));

      for (BlockPos candidate : movable) {
         if (!this.canMove(candidate)) {
            continue;
         }

         this.gotoPos(candidate);
         return true;
      }

      if (!this.waitSetting.getValue() && this.disableSetting.getValue()) {
         this.disable();
      }

      return false;
   }

   private BlockPos findClosestPosition(List<BlockPos> positions) {
      LocalPlayer player = ClientAccess.dioMinecraft.player;
      BlockPos closest = null;
      double closestDistance = 10.0D;

      for (BlockPos position : positions) {
         double distance = player.position().distanceToSqr(Vec3.atCenterOf(position).add(0.0D, -0.5D, 0.0D));
         if (closest != null && !(distance < closestDistance)) {
            continue;
         }

         closest = position;
         closestDistance = distance;
      }

      return closest;
   }

   private void gotoPos(BlockPos target) {
      LocalPlayer player = ClientAccess.dioMinecraft.player;
      double targetX = target.getX() + 0.5D;
      double targetZ = target.getZ() + 0.5D;
      double x = player.getX();
      double z = player.getZ();
      double y = player.getY() + this.yOffsetSetting.getValue();

      double xDifference = Math.abs(x - targetX);
      double zDifference = Math.abs(z - targetZ);

      double step = this.preCorrectSetting.getValue();
      if (step > 0.0D) {
         if (xDifference >= step) {
            x = x > targetX ? x - step : x + step;
            PacketSender.sendPosition(x, y, z, false);
         }

         if (zDifference >= step) {
            z = z > targetZ ? z - step : z + step;
            PacketSender.sendPosition(x, y, z, false);
         }
      }

      xDifference = Math.abs(x - targetX);
      zDifference = Math.abs(z - targetZ);

      step = this.moveDistanceSetting.getValue();
      if (step > 0.0D) {
         while (xDifference > step) {
            x = x > targetX ? x - step : x + step;
            PacketSender.sendPosition(x, y, z, false);
            xDifference = Math.abs(x - targetX);
         }

         while (zDifference > step) {
            z = z > targetZ ? z - step : z + step;
            PacketSender.sendPosition(x, y, z, false);
            zDifference = Math.abs(z - targetZ);
         }
      }

      step = this.moveDistanceTwoSetting.getValue();
      if (step > 0.0D) {
         while (xDifference > step) {
            x = x > targetX ? x - step : x + step;
            PacketSender.sendPosition(x, y, z, false);
            xDifference = Math.abs(x - targetX);
         }

         while (zDifference > step) {
            z = z > targetZ ? z - step : z + step;
            PacketSender.sendPosition(x, y, z, false);
            zDifference = Math.abs(z - targetZ);
         }
      }

      step = this.correctSetting.getValue();
      if (step > 0.0D) {
         if (xDifference >= step) {
            x = x > targetX ? x - step : x + step;
            PacketSender.sendPosition(x, y, z, false);
         }

         if (zDifference >= step) {
            z = z > targetZ ? z - step : z + step;
            PacketSender.sendPosition(x, y, z, false);
         }
      }

      this.rotationOrigin = new Vec3(x, y, z);
   }

   private void applyLagMode(LagMode mode) {
      LocalPlayer player = ClientAccess.dioMinecraft.player;
      double x = player.getX();
      double y = player.getY();
      double z = player.getZ();

      switch (mode) {
         case SMART -> this.moveToSmartPosition();
         case INVALID -> {
            for (int count = 0; count < 20; count++) {
               PacketSender.sendPosition(x, y + 1337.0D, z, false);
            }
         }
         case TROLL_HACK -> PacketSender.sendPosition(x, y + 2.3400880035762786D, z, false);
         case TO_VOID -> PacketSender.sendPosition(x, -70.0D, z, false);
         case TO_VOID_2 -> PacketSender.sendPosition(x, -7.0D, z, false);
         case NORMAL -> PacketSender.sendPosition(x, y + 1.9D, z, false);
         case ROTATION -> {
            PacketSender.sendRotation(-180.0F, -90.0F, false);
            PacketSender.sendRotation(180.0F, 90.0F, false);
         }
         case FLY -> {
            PacketSender.sendPosition(x, y + 1.16610926093821D, z, false);
            PacketSender.sendPosition(x, y + 1.170005801788139D, z, false);
            PacketSender.sendPosition(x, y + 1.2426308013947485D, z, false);
            PacketSender.sendPosition(x, y + 2.3400880035762786D, z, false);
            PacketSender.sendPosition(x, y + 2.640088003576279D, z, false);
         }
         case GLIDE -> {
            PacketSender.sendPosition(x, y + 1.1001D, z, false);
            PacketSender.sendPosition(x, y + 1.0605D, z, false);
            PacketSender.sendPosition(x, y + 1.0802D, z, false);
            PacketSender.sendPosition(x, y + 1.1127D, z, false);
         }
      }
   }

   private void moveToSmartPosition() {
      LocalPlayer player = ClientAccess.dioMinecraft.player;
      Vec3 origin = player.position();
      double xRange = this.smartXzSetting.getValue();
      double upRange = this.smartUpSetting.getValue();
      double downRange = this.smartDownSetting.getValue();
      double minimumDistance = this.smartDistanceSetting.getValue();

      ArrayList<BlockPos> candidates = new ArrayList<>();
      for (double x = origin.x - xRange; x < origin.x + xRange; x += 1.0D) {
         for (double z = origin.z - xRange; z < origin.z + xRange; z += 1.0D) {
            for (double y = origin.y - downRange; y < origin.y + upRange; y += 1.0D) {
               candidates.add(BlockPos.containing(x, y, z));
            }
         }
      }

      BlockPos bestPosition = null;
      double bestDistance = 0.0D;

      for (BlockPos candidate : candidates) {
         Vec3 samplePosition = Vec3.atCenterOf(candidate).add(0.0D, -0.5D, 0.0D);
         double distance = Mth.sqrt((float)player.distanceToSqr(samplePosition));

         if (!this.canMove(candidate) || distance < minimumDistance) {
            continue;
         }

         if (bestPosition != null && !(player.distanceToSqr(Vec3.atCenterOf(candidate)) < bestDistance)) {
            continue;
         }

         bestPosition = candidate;
         bestDistance = player.distanceToSqr(Vec3.atCenterOf(candidate));
      }

      if (bestPosition == null) {
         return;
      }

      PacketSender.sendPosition(bestPosition.getX() + 0.5D, bestPosition.getY(), bestPosition.getZ() + 0.5D, false);
   }

   public enum RotateMode implements NamedEntry {
      BYPASS("Bypass"),
      NORMAL("Normal"),
      NONE("None");

      private final String displayName;

      RotateMode(String displayName) {
         this.displayName = displayName;
      }

      @Override
      public String getName() {
         return this.displayName;
      }
   }

   public enum LagMode implements NamedEntry {
      SMART("Smart"),
      INVALID("Invalid"),
      TROLL_HACK("TrollHack"),
      TO_VOID("ToVoid"),
      TO_VOID_2("ToVoid2"),
      NORMAL("Normal"),
      ROTATION("Rotation"),
      FLY("Fly"),
      GLIDE("Glide");

      private final String displayName;

      LagMode(String displayName) {
         this.displayName = displayName;
      }

      @Override
      public String getName() {
         return this.displayName;
      }
   }
}


