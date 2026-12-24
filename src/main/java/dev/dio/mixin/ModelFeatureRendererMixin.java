/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.mixin;

import dev.dio.client.ClientAccess;
import dev.dio.client.events.EventStage;
import dev.dio.client.events.ModelFeatureRendererRenderModelEvent;
import dev.dio.client.render.EntityChamsRenderer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelFeatureRenderer.class)
public class ModelFeatureRendererMixin {
   @Inject(method = "renderModel", at = @At("HEAD"), cancellable = true)
   private void captureChamsModel(
      SubmitNodeStorage.ModelSubmit<?> submission,
      RenderType renderType,
      VertexConsumer buffer,
      OutlineBufferSource outlineBufferSource,
      MultiBufferSource.BufferSource crumblingBufferSource,
      CallbackInfo callback
   ) {
      if (EntityChamsRenderer.isRenderingEntity()
         && EntityChamsRenderer.captureModel(submission, renderType)) {
         callback.cancel();
      }
   }

   @Inject(method = "renderModel", at = @At("HEAD"))
   private void postBeforeEntityModelRender(
      SubmitNodeStorage.ModelSubmit<?> submission,
      RenderType renderType,
      VertexConsumer buffer,
      OutlineBufferSource outlineBufferSource,
      MultiBufferSource.BufferSource crumblingBufferSource,
      CallbackInfo callback
   ) {
      if (submission.model() instanceof EntityModel entityModel) {
         ModelFeatureRendererRenderModelEvent event = new ModelFeatureRendererRenderModelEvent(entityModel, EventStage.Pre);
         ClientAccess.eventBus.post(event);
      }
   }

   @Inject(method = "renderModel", at = @At("RETURN"))
   private void postAfterEntityModelRender(
      SubmitNodeStorage.ModelSubmit<?> submission,
      RenderType renderType,
      VertexConsumer buffer,
      OutlineBufferSource outlineBufferSource,
      MultiBufferSource.BufferSource crumblingBufferSource,
      CallbackInfo callback
   ) {
      if (submission.model() instanceof EntityModel entityModel) {
         ModelFeatureRendererRenderModelEvent event = new ModelFeatureRendererRenderModelEvent(entityModel, EventStage.Post);
         ClientAccess.eventBus.post(event);
      }
   }
}
