/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.modules.combat;


import dev.dio.client.utils.math.MathConstants;
import dev.dio.client.ClientAccess;
import dev.dio.client.ClientContext;
import dev.dio.client.events.PacketEvent;
import dev.dio.client.events.EventHandler;
import dev.dio.client.events.LocalPlayerTickEvent;
import dev.dio.client.events.LocalPlayerPreTickEvent;
import dev.dio.client.utils.movement.MovementPhysics;
import dev.dio.client.managers.RotationManager;
import dev.dio.client.utils.network.PacketSender;
import dev.dio.client.utils.chat.ChatUtils;
import dev.dio.client.utils.combat.BoundingBoxUtils;
import dev.dio.client.utils.world.BlockInteractionUtils;
import dev.dio.client.utils.entity.PlayerStateUtils;
import dev.dio.client.utils.LockUtils;
import dev.dio.client.utils.inventory.InventoryUtils;
import dev.dio.client.utils.world.WorldUtils;
import dev.dio.client.modules.Module;
import dev.dio.client.modules.ModuleCategory;
import dev.dio.client.settings.BooleanSetting;
import dev.dio.client.settings.EnumSetting;
import dev.dio.client.settings.NamedEntry;
import dev.dio.client.settings.RegistrySetSetting;
import dev.dio.client.settings.Setting;
import dev.dio.client.settings.options.ListFilterMode;

import dev.dio.mixin.BlockBehaviourAccessor;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class SelfFillModule extends Module {
   protected final Setting<Set<Block>> blocksSetting;
   private final Setting<ListFilterMode> selectionSetting;
   private final Setting<ModeChoice> modeSetting;
   private final Setting<Boolean> rotateSetting;
   protected final Setting<Boolean> attackSetting;
   protected final Setting<Boolean> centerSetting;
   private final Setting<Boolean> alternativeSetting;
   protected final Setting<Boolean> headSetting;
   protected final Setting<Boolean> multiPlaceSetting;
   private final Setting<Boolean> persistentSetting;
   private final Setting<Boolean> jumpDisableSetting;
   private BlockPos obstructionPosition;
   private boolean fillCompleted;
   private boolean skipCenteredTick;

   public double placementBaselineY;

   @Override
   public void onEnable() {
      if (this.isWorldUnavailable()) {
         this.disable();
      } else {
         if (this.centerSetting.getValue()) {
            FeetPlaceModule.centerPlayer();
            this.skipCenteredTick = true;
         }

         LocalPlayer player = ClientAccess.dioMinecraft.player;

         this.placementBaselineY = player.getY();
         this.fillCompleted = false;
      }
   }

   private int findClearVerticalOffset() {
      BlockPos playerPosition = ClientAccess.dioMinecraft.player.blockPosition();
      for (int offsetY = -8; offsetY < 8; offsetY++) {
         if (offsetY == 0 || offsetY == 1) {
            continue;
         }
         BlockPos position = playerPosition.offset(0, offsetY, 0);
         var level = ClientAccess.dioMinecraft.level;
         if (level.getBlockState(position).getCollisionShape(level, position).isEmpty()) {
            return offsetY;
         }
      }
      return 999;
   }

   private InventoryUtils.SwapSlot findFillBlockSlot() {
      Predicate<ItemStack> blockFilter = stack -> {
         if (stack.getItem() instanceof BlockItem blockItem) {
            ListFilterMode selection = this.selectionSetting.getValue();

            Block block = blockItem.getBlock();
            return ListFilterMode.matches(selection, block, this.blocksSetting);
         }

         return false;
      };

      return InventoryUtils.findSwapSlot(blockFilter, this.alternativeSetting.getValue());
   }

   private void executeFill(
      Iterable<BlockPos> positions, int previousSlot, InventoryUtils.SwapSlot fillSlot, int verticalOffset
   ) {
      LocalPlayer inventoryPlayer = ClientAccess.dioMinecraft.player;

      ItemStack fillStack = fillSlot.getStack();

      boolean collidableBlock = this.isCollidableBlock(fillStack);
      boolean clearAbove = true;
      for (BlockPos clearancePosition : positions) {
         int clearanceY = 1;

         while (true) {
            if (clearanceY >= 3) {
               break;
            }

            ClientLevel level = ClientAccess.dioMinecraft.level;
            BlockPos abovePosition = clearancePosition.above(clearanceY);

            BlockState aboveState = level.getBlockState(abovePosition);
            if (!aboveState.canBeReplaced()) {
               clearAbove = false;
               break;
            }

            clearanceY++;
         }
      }

      if (!collidableBlock) {
         clearAbove = true;
      }

      if (clearAbove) {
         if (!fillSlot.hotbar() && fillSlot.hand() != InteractionHand.OFF_HAND
            && inventoryPlayer.containerMenu != inventoryPlayer.inventoryMenu) {
            return;
         }
         InventoryUtils.swapTo(fillSlot);
         try {
            Vec3 placementPosition = inventoryPlayer.position();
            if (collidableBlock) {
               Setting<ModeChoice> modeSettingSnapshot = this.modeSetting;

               for (double jumpOffset : (modeSettingSnapshot.getValue()).jumpOffsets) {
                  double packetX = ClientAccess.dioMinecraft.player.getX();

                  double packetY = ClientAccess.dioMinecraft.player.getY() + jumpOffset;

                  double packetZ = ClientAccess.dioMinecraft.player.getZ();

                  placementPosition = new Vec3(packetX, packetY, packetZ);

                  float packetYaw = ClientAccess.dioMinecraft.player.getYRot();
                  float packetPitch = MathConstants.NINETY_DEGREES;
                  PacketSender.sendPositionRotation(
                     packetX, packetY, packetZ, packetYaw, packetPitch, false
                  );
               }
            }

            LocalPlayer boundsPlayer = ClientAccess.dioMinecraft.player;
            AABB originalBounds = boundsPlayer.getBoundingBox();
            LocalPlayer emptyBoundsPlayer = ClientAccess.dioMinecraft.player;
            double width = originalBounds.getXsize();
            double height = originalBounds.getYsize();
            double depth = originalBounds.getZsize();
            AABB placementBounds = new AABB(-width / 2.0D, 0.0D, -height, width / 2.0D, height, depth / 2.0D)
               .move(placementPosition);
            emptyBoundsPlayer.setBoundingBox(placementBounds);
            try {
               for (BlockPos position : positions) {
                  Direction face = BlockInteractionUtils.findSupportDirection(position);
                  if (this.modeSetting.getValue() == SelfFillModule.ModeChoice.NO_LAG) {
                     InteractionHand placementHand = InteractionHand.MAIN_HAND;
                     boolean placementFlag = false;
                     BlockInteractionUtils.placeBlock(
                        position, null, face, placementFlag, placementHand
                     );
                  } else {
                     InteractionHand placementHand = InteractionHand.MAIN_HAND;
                     boolean placementFlag = false;
                     BlockInteractionUtils.placeBlockIgnoringCrystals(position, face, placementFlag, placementHand);
                  }
               }
            } finally {
               boundsPlayer.setBoundingBox(originalBounds);
            }
            if (collidableBlock) {
               double shiftOffset = verticalOffset;
               this.applyPostFillShift(shiftOffset);
            }
         } finally {
            InventoryUtils.swapBack(previousSlot, fillSlot);
         }
         this.fillCompleted = true;
      }
   }

   @EventHandler
   private void disableAfterJump(LocalPlayerTickEvent event) {
      if (!(ClientAccess.dioMinecraft.player.getY() > this.placementBaselineY)) {
         return;
      }

      if (!this.persistentSetting.getValue()) {
         return;
      }

      if (!this.jumpDisableSetting.getValue()) {
         return;
      }
      if (this.modeSetting.getValue() != SelfFillModule.ModeChoice.NO_LAG) {
         this.toggle();
      }
   }

   private boolean prepareObstruction(BlockPos position) {
      if (!this.attackSetting.getValue()) {
         return false;
      }

      this.obstructionPosition = null;

      Entity obstruction = BlockInteractionUtils.attackCrystalAt(position, 0);

      ItemStack mainHandStack = ClientAccess.dioMinecraft.player.getMainHandItem();

      BlockState state = ClientAccess.dioMinecraft.level.getBlockState(position);
      if (!state.canBeReplaced()) {
         double breakDelta = WorldUtils.getBreakProgress(
            mainHandStack, state, true
         );

         if (breakDelta >= 1.0D) {
            Action startAction = Action.START_DESTROY_BLOCK;
            Direction startFace = Direction.UP;
            PacketSender.sendPlayerAction(startAction, position, startFace);
            Action stopAction = Action.STOP_DESTROY_BLOCK;
            Direction stopFace = Direction.UP;
            PacketSender.sendPlayerAction(stopAction, position, stopFace);

            ClientContext.worldStateManager.destroyBlockPredicted(position);
            this.obstructionPosition = position;
            return this.obstructionPosition != null;
         }
      }

      if (obstruction != null) {
         this.obstructionPosition = obstruction.blockPosition();
      }

      return this.obstructionPosition != null;
   }

   private Iterable<BlockPos> selectFillPositions(Collection<BlockPos> positions) {
      ArrayList<BlockPos> selectedPositions = new ArrayList<>(positions);

      if (!this.multiPlaceSetting.getValue() || this.centerSetting.getValue()) {
         BlockPos nearestPosition = null;
         double nearestDistanceSquared = 999.0D;
         for (BlockPos position : positions) {
            Vec3 playerPosition = ClientAccess.dioMinecraft.player.position();
            Vec3 center = Vec3.atCenterOf(position);
            double distanceSquared = playerPosition.distanceToSqr(center);
            if (distanceSquared < nearestDistanceSquared) {
               nearestPosition = position;
               nearestDistanceSquared = distanceSquared;
            }
         }
         selectedPositions.clear();
         selectedPositions.add(nearestPosition);
      }

      if (this.headSetting.getValue() && this.headSetting.isVisible()) {
         ArrayList<BlockPos> headPositions = new ArrayList<>();
         for (BlockPos position : selectedPositions) {
            headPositions.add(position.above());
         }
         selectedPositions.addAll(headPositions);
      }
      return selectedPositions;
   }

   private boolean isCobwebWhitelisted() {
      Set<Block> blocks = this.blocksSetting.getValue();
      Block cobweb = Blocks.COBWEB;
      return blocks.contains(cobweb) && this.selectionSetting.getValue() == ListFilterMode.WHITELIST;
   }

   private boolean isCollidableBlock(ItemStack stack) {
      if (stack.getItem() instanceof BlockItem blockItem) {
         return ((BlockBehaviourAccessor)blockItem.getBlock()).isCollidable();
      }

      return false;
   }

   private boolean canFillPosition(BlockPos position) {
      ItemStack mainHandStack = ClientAccess.dioMinecraft.player.getMainHandItem();
      ClientLevel collisionLevel = ClientAccess.dioMinecraft.level;
      Class<Player> playerType = Player.class;
      AABB collisionBounds = new AABB(position);
      Predicate<Player> otherPlayers = otherPlayer -> otherPlayer != ClientAccess.dioMinecraft.player;

      List<Player> intersectingPlayers = collisionLevel.getEntitiesOfClass(playerType, collisionBounds, otherPlayers);
      if (!intersectingPlayers.isEmpty()) {
         return false;
      }

      if (!ClientAccess.dioMinecraft.player.onGround()) {
         return false;
      }

      BlockState state = ClientAccess.dioMinecraft.level.getBlockState(position);
      boolean replaceable = state.canBeReplaced();

      if (this.attackSetting.getValue()) {
         double breakDelta = WorldUtils.getBreakProgress(
            mainHandStack, state, true
         );

         if (breakDelta >= 1.0D) {
            replaceable = true;
         }
      }

      if (!replaceable || state.liquid()) {
         return false;
      }
      return BlockInteractionUtils.findSupportDirection(position) != null;
   }

   private void applyPostFillShift(double verticalOffset) {
      if (this.modeSetting.getValue() == SelfFillModule.ModeChoice.NO_LAG) {
         LocalPlayer movementPlayer = ClientAccess.dioMinecraft.player;

         double x = ClientAccess.dioMinecraft.player.getX();

         double y = ClientAccess.dioMinecraft.player.getY();

         y += 1.0D;

         double z = ClientAccess.dioMinecraft.player.getZ();
         movementPlayer.setPos(x, y, z);

         ClientAccess.dioMinecraft.player.setOnGround(true);
      } else {
         if (this.modeSetting.getValue() == SelfFillModule.ModeChoice.PACKET_SHIFT) {
            double packetX = ClientAccess.dioMinecraft.player.getX();

            double packetY = ClientAccess.dioMinecraft.player.getY();

            packetY += 1.15D;

            double packetZ = ClientAccess.dioMinecraft.player.getZ();

            float packetYaw = ClientAccess.dioMinecraft.player.getYRot();
            float packetPitch = MathConstants.NINETY_DEGREES;
            PacketSender.sendPositionRotation(
               packetX, packetY, packetZ, packetYaw, packetPitch, false
            );

            packetX = ClientAccess.dioMinecraft.player.getX();

            packetY = ClientAccess.dioMinecraft.player.getY();

            packetZ = ClientAccess.dioMinecraft.player.getZ();

            packetYaw = ClientAccess.dioMinecraft.player.getYRot();
            packetPitch = MathConstants.NINETY_DEGREES;
            PacketSender.sendPositionRotation(
               packetX, packetY, packetZ, packetYaw, packetPitch, false
            );
         } else {
            double packetX = ClientAccess.dioMinecraft.player.getX();

            double packetY = ClientAccess.dioMinecraft.player.getY() + verticalOffset;

            double packetZ = ClientAccess.dioMinecraft.player.getZ();

            float packetYaw = ClientAccess.dioMinecraft.player.getYRot();
            float packetPitch = MathConstants.NINETY_DEGREES;
            PacketSender.sendPositionRotation(
               packetX, packetY, packetZ, packetYaw, packetPitch, false
            );
         }
      }
   }

   @EventHandler
   private void prepareFillTick(LocalPlayerPreTickEvent event) {
      if (!ClientAccess.dioMinecraft.player.isPassenger()) {
         if (this.skipCenteredTick) {
            this.skipCenteredTick = false;
         } else {
            AABB playerBounds = ClientAccess.dioMinecraft.player.getBoundingBox();
            double cornerInset = -BoundingBoxUtils.blockCornerInset;
            AABB bounds = playerBounds.inflate(cornerInset);
            double minimumY = bounds.minY;
            AABB feetBounds = bounds.setMaxY(minimumY);
            Stream<BlockPos> boundsPositions = BlockPos.betweenClosedStream(feetBounds);
            boolean multiplePositions = boundsPositions.count() != 1L;
            if (multiplePositions) {
               if (MovementPhysics.isLocalPlayerMoving()) {
                  return;
               }
            }

            int verticalOffset = this.findClearVerticalOffset();

            if (verticalOffset != 999) {
               InventoryUtils.SwapSlot fillSlot = this.findFillBlockSlot();

               int previousSlot = ClientAccess.dioMinecraft.player.getInventory().getSelectedSlot();
               if (!fillSlot.isFound()) {
                  String moduleName = this.getDisplayName();
                  MutableComponent message = Component.literal(moduleName);

                  MutableComponent outOfBlocksMessage = message.append(" is out of blocks!");

                  MessageSignature signature = ChatUtils.createSignature(-2);
                  ChatUtils.MessagePriority priority = ChatUtils.MessagePriority.HIGH;
                  ChatUtils.printChat(outOfBlocksMessage, signature, priority);
                  this.disable();
               } else {
                  Set<BlockPos> positions = PlayerStateUtils.getOccupiedBlockPositions(ClientAccess.dioMinecraft.player);
                  Predicate<BlockPos> invalidPosition = positionToCheck -> {
                     return !this.canFillPosition(positionToCheck);
                  };
                  positions.removeIf(invalidPosition);
                  if (!positions.isEmpty()) {
                     for (BlockPos position : positions) {
                        if (this.prepareObstruction(position)) {
                           return;
                        }
                     }

                     float[] initialRotation = new float[2];
                     LocalPlayer yawPlayer = ClientAccess.dioMinecraft.player;
                     initialRotation[0] = yawPlayer.getYRot();
                     initialRotation[1] = MathConstants.NINETY_DEGREES;
                     float[] rotation = initialRotation;
                     if (this.obstructionPosition != null) {
                        if (this.rotateSetting.getValue()) {
                           Vec3 targetCenter = Vec3.atCenterOf(obstructionPosition);

                           rotation = RotationManager.getRotationsToPosition(
                              targetCenter
                           );
                        }
                     }

                     Runnable fillAction = () -> {
                        Iterable<BlockPos> selectedPositions = this.selectFillPositions(positions);
                        this.executeFill(selectedPositions, previousSlot, fillSlot, verticalOffset);
                     };

                     LockUtils.runWithSharedLock(fillAction);

                     if (this.rotateSetting.getValue()) {
                        ClientContext.rotationManager.requestRotation(rotation, 101);
                     }

                     if (this.fillCompleted) {
                        if (!this.persistentSetting.getValue()) {
                           this.fillCompleted = false;
                           this.disable();
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @EventHandler
   private void observePositionCorrection(
      PacketEvent.Receive event
   ) {
      if (event.getPacket() instanceof ClientboundPlayerPositionPacket packet) {
         Vec3 playerPosition = ClientAccess.dioMinecraft.player.position();

         PositionMoveRotation packetChange = packet.change();
         Vec3 packetPosition = packetChange.position();
         double distanceSquared = playerPosition.distanceToSqr(packetPosition);

         if (distanceSquared > 9.0D) {
            PositionMoveRotation baselineChange = packet.change();
            Vec3 baselinePosition = baselineChange.position();
            this.placementBaselineY = baselinePosition.y();
         }
      }
   }

   public SelfFillModule() {
      super("SelfFill", "Places solid blocks inside you blocking your lower hitbox.", ModuleCategory.COMBAT, "burrow");

      this.blocksSetting = this.add(new RegistrySetSetting<>(
         "Blocks", BuiltInRegistries.BLOCK, new Block[]{Blocks.OBSIDIAN, Blocks.ENDER_CHEST}
      ));

      this.selectionSetting = this.add(new EnumSetting<>("Selection", ListFilterMode.WHITELIST));
      this.modeSetting = this.add(new EnumSetting<>("Mode", SelfFillModule.ModeChoice.PLAIN));

      this.rotateSetting = this.add(new BooleanSetting("Rotate", true));
      this.attackSetting = this.add(new BooleanSetting("Attack", true));
      this.centerSetting = this.add(new BooleanSetting("Center", false));
      this.alternativeSetting = this.add(new BooleanSetting("Alternative", false));
      String headKey = "Head";
      this.headSetting = this.add(new BooleanSetting(headKey, false));
      String multiPlaceKey = "MultiPlace";
      Predicate<Object> multiPlaceVisibility = unused -> !this.centerSetting.getValue();
      this.multiPlaceSetting = this.add(new BooleanSetting(multiPlaceKey, true, multiPlaceVisibility));
      Setting<Boolean> registeredPersistent = this.add(new BooleanSetting("Persistent", false).markVisibilityDependency());
      this.persistentSetting = registeredPersistent;
      this.jumpDisableSetting = this.add(new BooleanSetting("JumpDisable", true).dependsOn(registeredPersistent));
      Setting<Boolean> visibilitySetting = this.persistentSetting;
      Predicate<Object> visibilityPredicate = unused -> {
         Setting<ModeChoice> modeSettingSnapshot = this.modeSetting;
         return modeSettingSnapshot.getValue() != SelfFillModule.ModeChoice.NO_LAG;
      };

      visibilitySetting.addVisibilityPredicate(visibilityPredicate);
      visibilitySetting = this.jumpDisableSetting;
      visibilityPredicate = unused -> {
         Setting<ModeChoice> modeSettingSnapshot = this.modeSetting;
         return modeSettingSnapshot.getValue() != SelfFillModule.ModeChoice.NO_LAG;
      };

      visibilitySetting.addVisibilityPredicate(visibilityPredicate);
      visibilitySetting = this.headSetting;
      Predicate<Boolean> headVisibility = unused -> this.isCobwebWhitelisted();
      visibilitySetting.addVisibilityPredicate(headVisibility);
   }

   public enum ModeChoice implements NamedEntry {
      PLAIN("Plain", 0.4, 0.75, 1.01, 1.15),
      PACKET_SHIFT("Shift", 0.4, 0.75, 1.01, 0.99999999),
      NO_LAG("NoLagBack", 0.42, 0.75, 1.0);

      private final String displayName;
      private final double[] jumpOffsets;

      @Override
      public String getName() {
         return this.displayName;
      }

      ModeChoice(String displayName, double... jumpOffsets) {
         this.displayName = displayName;
         this.jumpOffsets = jumpOffsets;
      }
   }
}


