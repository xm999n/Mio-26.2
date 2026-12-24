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
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import dev.dio.client.events.CameraSetupEvent;
import dev.dio.client.ClientAccess;
import dev.dio.client.ClientContext;
import dev.dio.client.utils.movement.EntityMotionAccess;
import dev.dio.client.render.RenderUtils;
import dev.dio.client.modules.movement.ElytraFlyModule;
import dev.dio.client.modules.render.FreeLookModule;
import dev.dio.client.modules.player.FreecamModule;
import dev.dio.client.modules.render.NoRenderModule;
import dev.dio.client.modules.render.ViewModelModule;
import dev.dio.client.modules.render.ViewClipModule;
import dev.dio.client.modules.render.ZoomModule;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(Camera.class)
public abstract class CameraMixin {
   private static ViewClipModule viewClip = ClientContext.getModule(ViewClipModule.class);
   private static NoRenderModule noRenderModule = ClientContext.getModule(NoRenderModule.class);
   private static ElytraFlyModule elytrafly = ClientContext.getModule(ElytraFlyModule.class);
   private static FreecamModule freecam = ClientContext.getModule(FreecamModule.class);
   private static FreeLookModule freelook = ClientContext.getModule(FreeLookModule.class);
   private static ZoomModule zoom = ClientContext.getModule(ZoomModule.class);
   private static ViewModelModule viewmodel = ClientContext.getModule(ViewModelModule.class);
   @Final
   @Shadow
   private Vector3f forwards;
   @Final
   @Shadow
   private Vector3f up;
   @Final
   @Shadow
   private Vector3f left;
   @Shadow
   private Vec3 position;
   @Shadow
   private float eyeHeight;
   @Shadow
   private float eyeHeightOld;
   @Shadow
   private float xRot;
   @Shadow
   private float yRot;
   @Shadow
   private Entity entity;
   @Shadow
   @Final
   private EnvironmentAttributeProbe attributeProbe;
   @Shadow
   private Level level;

   @Shadow
   protected void setPosition(Vec3 position) {
   }

   @Shadow
   protected abstract void setRotation(float yaw, float pitch);

   @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;calculateHudFov(F)F"))
   private float applyZoomAndViewModelFov(float originalFov) {
      float zoomScale = 1.0F - zoom.getZoomBlend();
      return viewmodel.isToggled() && viewmodel.viewModelFovSetting.getValue()
         ? (viewmodel.fovAmountSetting.getValue()).intValue() * zoomScale
         : originalFov * zoomScale;
   }

   @Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
   private void applyViewClipAndFreeLookDistance(
      float originalDistance, CallbackInfoReturnable<Float> callback, @Local(argsOnly = true) LocalFloatRef distanceRef
   ) {
      if (viewClip.isToggled()) {
         float cameraDistance = viewClip.getCameraDistance();
         if (freelook.isScrollEnabled()) {
            cameraDistance += freelook.getCameraDistanceOffset();
            cameraDistance = Mth.clamp(cameraDistance, 1.0F, 20.0F);
         }

         callback.setReturnValue(cameraDistance);
         return;
      }
      if (freelook.isScrollEnabled()) {
         distanceRef.set(
            Mth.clamp(
               distanceRef.get()
                  + freelook.getCameraDistanceOffset(),
               1.0F,
               20.0F
            )
         );
      }
   }

   @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
   private void applyLegacySneakingCamera(CallbackInfo callback) {
      if (!noRenderModule.isToggled() || !noRenderModule.newSneakingSetting.getValue() || this.entity == null) {
         return;
      }
      callback.cancel();
      this.eyeHeightOld = this.eyeHeight;
      if (this.entity instanceof Player cameraPlayer) {
         if (cameraPlayer.hasPose(Pose.CROUCHING)) {
            this.eyeHeight = 1.54F;
         } else if (this.eyeHeight < 1.62F && cameraPlayer.hasPose(Pose.STANDING)) {
            float heightDifference = 1.62F - this.eyeHeight;
            heightDifference *= 0.4F;
            this.eyeHeight = 1.62F - heightDifference;
         } else {
            this.eyeHeight = this.eyeHeight + (this.entity.getEyeHeight() - this.eyeHeight) * 0.5F;
         }
      }

      this.attributeProbe.tick(this.level, this.position);
   }

   @Inject(method = "move", at = @At("HEAD"), cancellable = true)
   private void applySmoothViewClipMove(float forward, float vertical, float sideways, CallbackInfo callback) {
      if (viewClip.isToggled() && viewClip.smoothSetting.getValue()) {
         double offsetX = (double)this.forwards.x() * forward + (double)this.up.x() * vertical + (double)this.left.x() * sideways;
         double offsetY = (double)this.forwards.y() * forward + (double)this.up.y() * vertical + (double)this.left.y() * sideways;
         double offsetZ = (double)this.forwards.z() * forward + (double)this.up.z() * vertical + (double)this.left.z() * sideways;
         float blend = viewClip.clipAnimation.updateAndGet();
         this.setPosition(new Vec3(this.position.x + offsetX * blend, this.position.y + offsetY * blend, this.position.z + offsetZ * blend));
         callback.cancel();
      }
   }

   // 1.21 的 Camera.setup(...) 在 26.2 已被 alignWithEntity(float) 取代，
   // 这里挂在其 RETURN 上，等价于旧 setup 注入：先让模块覆盖位置，再覆盖旋转。
   @Inject(method = "alignWithEntity", at = @At("RETURN"))
   private void applyCameraOverrides(float partialTick, CallbackInfo callback) {
      if (this.entity == null) {
         return;
      }

      CameraSetupEvent event = new CameraSetupEvent(
         this.entity,
         partialTick,
         this.position.x,
         this.position.y,
         this.position.z
      );
      ClientAccess.eventBus.post(event);
      Vec3 eventPosition = event.getPosition();
      if (event.isCancelled() && eventPosition != null) {
         this.setPosition(eventPosition);
      }

      float renderPartialTick = RenderUtils.getPartialTick();
      if (freecam.isToggled()) {
         this.setRotation(
            (float)freecam.getInterpolatedYaw(renderPartialTick),
            (float)freecam.getInterpolatedPitch(renderPartialTick)
         );
         return;
      }

      if (elytrafly.isToggled()
         && elytrafly.modeSetting.getValue() == ElytraFlyModule.ModeChoice.BOUNCE
         && elytrafly.pitchLockSetting.getValue()
         && !elytrafly.silentSetting.getValue()) {
         this.setRotation(this.yRot, elytrafly.pitchSetting.getValue());
      }

      if (freelook.isToggled() && this.entity instanceof EntityMotionAccess motionAccess) {
         this.setRotation(motionAccess.getCameraYaw(), motionAccess.getCameraPitch());
      }
   }

   // 26.2 把「失明/黑暗阻挡天空」写进 CameraRenderState.entityRenderState.doesMobEffectBlockSky。
   @Inject(method = "extractRenderState", at = @At("RETURN"))
   private void suppressSkyBlindness(CameraRenderState cameraState, float partialTick, CallbackInfo callback) {
      if (!noRenderModule.isToggled()) {
         return;
      }
      if (!noRenderModule.blindnessSetting.getValue() && !noRenderModule.darknessSetting.getValue()) {
         return;
      }
      if (cameraState.entityRenderState != null) {
         cameraState.entityRenderState.doesMobEffectBlockSky = false;
      }
   }
}
