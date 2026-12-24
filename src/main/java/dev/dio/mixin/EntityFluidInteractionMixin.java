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
import dev.dio.client.ClientContext;
import dev.dio.client.modules.movement.VelocityModule;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityFluidInteraction.class)
public class EntityFluidInteractionMixin {
   private static final VelocityModule velocityModule = ClientContext.getModule(VelocityModule.class);

   @ModifyExpressionValue(
      method = "update",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/level/material/FluidState;getFlow(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/Vec3;"
      )
   )
   private Vec3 modifyFluidPush(Vec3 originalPush) {
      return velocityModule.isToggled()
            && velocityModule.liquidsSetting.getValue()
         ? Vec3.ZERO
         : originalPush;
   }
}
