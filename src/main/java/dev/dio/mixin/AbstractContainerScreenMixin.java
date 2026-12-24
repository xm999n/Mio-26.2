/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.dio.client.events.AbstractContainerScreenEvent;
import dev.dio.client.events.AbstractContainerScreenRenderTooltipEvent;
import dev.dio.client.modules.misc.ChestSearchBarModule;
import dev.dio.client.ClientAccess;
import dev.dio.client.ClientContext;
import dev.dio.client.utils.inventory.ContainerTooltipComponent;
import dev.dio.client.access.TooltipComponentCapture;
import dev.dio.client.utils.KeyUtils;
import dev.dio.client.utils.inventory.ChestSearchController;
import dev.dio.client.modules.player.InventoryTweaksModule;
import dev.dio.client.modules.render.TooltipsModule;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(AbstractContainerScreen.class)
public class AbstractContainerScreenMixin implements ClientAccess {
   private static final ChestSearchBarModule dio$chestSearchBar = ClientContext.getModule(ChestSearchBarModule.class);
   private static final TooltipsModule dio$tooltips = ClientContext.getModule(TooltipsModule.class);
   private static final InventoryTweaksModule dio$inventoryTweaks = ClientContext.getModule(InventoryTweaksModule.class);
   @Shadow
   @Nullable
   protected Slot hoveredSlot;
   @Unique
   private int dio$mouseX;
   @Unique
   private int dio$mouseY;
   @Unique
   private int dio$tooltipX;
   @Unique
   private int dio$tooltipY;
   @Unique
   private Slot dio$cachedHoveredSlot;
   @Unique
   private MapItemSavedData dio$slotMapData;
   @Unique
   private int dio$slotMapId;
   @Unique
   private final AbstractContainerScreenEvent dio$containerScreenEvent = new AbstractContainerScreenEvent(
      (AbstractContainerScreen)(Object)this
   );

   @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
   public void dio$preventInventoryCloseDuringSearch(
      KeyEvent keyEvent, CallbackInfoReturnable<Boolean> callback
   ) {
      if (dio$chestSearchBar != null
         && dio$chestSearchBar.isToggled()
         && ChestSearchController.searchBox != null
         && ChestSearchController.searchBox.isFocused()
         && ClientAccess.dioMinecraft.options.keyInventory.matches(keyEvent)) {
         callback.setReturnValue(true);
      }
   }

   @Inject(method = "tick", at = @At("HEAD"))
   private void dio$runContainerTickCallback(CallbackInfo callback) {
      this.dio$containerScreenEvent
         .runTickCallback();
   }

   @Inject(method = "extractTooltip", at = @At("HEAD"))
   private void dio$postContainerScreenEvent(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo callback
   ) {
      this.dio$containerScreenEvent
         .setGraphics(graphics);
      this.dio$containerScreenEvent
         .setMouseX(mouseX);
      this.dio$containerScreenEvent
         .setMouseY(mouseY);
      ClientAccess.eventBus.post(
         this.dio$containerScreenEvent
      );
   }

   @Inject(method = "extractContents", at = @At("HEAD"))
   private void dio$captureHoveredSlotAndMouse(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo callback
   ) {
      if (!KeyUtils.isPhysicalKeyDown(342)) {
         this.dio$cachedHoveredSlot = this.hoveredSlot;
      }

      this.dio$mouseX = mouseX;
      this.dio$mouseY = mouseY;
   }

   @Inject(method = "getHoveredSlot", at = @At("HEAD"), cancellable = true)
   private void dio$useInspectedHoveredSlot(
      double mouseX, double mouseY, CallbackInfoReturnable<Slot> callback
   ) {
      if (this.dio$cachedHoveredSlot != null
         && dio$tooltips.shouldInspectContents(
            this.dio$cachedHoveredSlot.getItem()
         )) {
         callback.setReturnValue(this.dio$cachedHoveredSlot);
      }
   }

   @ModifyExpressionValue(method = "mouseClicked", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;hasClickedOutside(DDII)Z"))
   public boolean dio$keepInspectedClickInside(boolean originalInside) {
      return (this.dio$cachedHoveredSlot == null
         || !dio$tooltips.shouldInspectContents(this.dio$cachedHoveredSlot.getItem()))
         && originalInside;
   }

   @ModifyArgs(
      method = "mouseClicked",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", ordinal = 1)
   )
   private void dio$useBundleInspectButton(Args arguments) {
      int mouseButton = arguments.<Integer>get(2);
      if (this.dio$cachedHoveredSlot != null
         && dio$tooltips.shouldInspectContents(
            this.dio$cachedHoveredSlot.getItem()
         )
         && mouseButton == 0
         && this.dio$cachedHoveredSlot
            .getItem()
            .is(ItemTags.BUNDLES)) {
         arguments.set(2, 1);
      }
   }

   @ModifyArgs(
      method = "mouseReleased",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", ordinal = 6)
   )
   private void dio$swapBundleReleaseButton(Args arguments) {
      Slot slot = arguments.get(0);
      int mouseButton = arguments.<Integer>get(2);
      if (dio$inventoryTweaks.isToggled()
         && dio$inventoryTweaks.shouldSwapBundleClickButton(
            slot, mouseButton
         )) {
         arguments.set(
            2,
            mouseButton == 0 ? 1 : 0
         );
      }
   }

   @WrapWithCondition(
      method = "extractTooltip",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;IILnet/minecraft/resources/Identifier;)V"
      )
   )
   private boolean dio$renderTooltipWithEvent(
      GuiGraphicsExtractor graphics, Font font, List text, Optional image, int tooltipX, int tooltipY, Identifier background
   ) {
      if (this.dio$cachedHoveredSlot != null
         && dio$tooltips.shouldInspectContents(
            this.dio$cachedHoveredSlot.getItem()
         )) {
         tooltipX = this.dio$tooltipX;
         tooltipY = this.dio$tooltipY;
      } else {
         this.dio$tooltipX = tooltipX;
         this.dio$tooltipY = tooltipY;
      }

      List components = TooltipComponentCapture.captureComponents(graphics, text, image);
      AbstractContainerScreenRenderTooltipEvent event = new AbstractContainerScreenRenderTooltipEvent(
         (Screen)(Object)this,
         components,
         tooltipX,
         tooltipY,
         this.dio$mouseX,
         this.dio$mouseY
      );
      ClientAccess.eventBus
         .post(event);
      if (!event.isCancelled()) {
         ((GuiGraphicsExtractorAccessor)graphics)
            .drawTooltipsHook(
               font,
               event.getTooltipComponents(),
               tooltipX,
               tooltipY,
               DefaultTooltipPositioner.INSTANCE,
               null
            );
      }

      return false;
   }

   @Inject(method = "extractSlot", at = @At("HEAD"))
   private void dio$captureSlotMapData(
      GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo callback
   ) {
      this.dio$slotMapData = null;
      ItemStack stack = slot.getItem();
      if (stack.is(Items.FILLED_MAP)) {
         int mapId = stack.getOrDefault(DataComponents.MAP_ID, new MapId(-1)).id();
         if (mapId != -1) {
            this.dio$slotMapId = mapId;
            this.dio$slotMapData = ClientContext.mapDataCache
               .getMapData(stack, mapId);
         }
      }
   }

   @WrapWithCondition(method = "extractSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;item(Lnet/minecraft/world/item/ItemStack;III)V"))
   private boolean dio$shouldRenderSlotItem(
      GuiGraphicsExtractor graphics, ItemStack stack, int itemX, int itemY, int seed
   ) {
      return !dio$tooltips.isToggled()
         || !dio$tooltips.mapOverlaySetting.getValue()
         || this.dio$slotMapData == null;
   }

   @WrapWithCondition(
      method = "extractSlot",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V")
   )
   private boolean dio$renderMapOverlay(
      GuiGraphicsExtractor graphics, Font font, ItemStack stack, int itemX, int itemY, String countText, @Local(argsOnly = true) Slot slot
   ) {
      if (!dio$tooltips.isToggled() || !dio$tooltips.mapOverlaySetting.getValue() || this.dio$slotMapData == null) {
         return true;
      }
      ContainerTooltipComponent.renderMapOverlay(
         graphics,
         this.dio$slotMapData,
         this.dio$slotMapId,
         itemX,
         itemY
      );
      if (!KeyUtils.isPhysicalKeyDown(342)) {
         graphics.itemDecorations(font, stack, itemX, itemY);
      }

      return false;
   }
}



