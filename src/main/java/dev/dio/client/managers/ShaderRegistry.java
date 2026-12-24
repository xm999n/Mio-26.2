/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.managers;

import dev.dio.client.gui.components.ColorSubmitNodeStorage;
import dev.dio.client.render.BaseShaderPass;
import dev.dio.client.render.BloomMaskPipeline;
import dev.dio.client.render.BloomShaderPass;
import dev.dio.client.render.BlurMaskPipeline;
import dev.dio.client.render.ColorOutlineBufferSource;
import dev.dio.client.render.CustomShaderPass;
import dev.dio.client.render.DepthOfFieldPipeline;
import dev.dio.client.render.DiscardingBufferSource;
import dev.dio.client.render.ESPOutlineShaderPass;
import dev.dio.client.render.GradientShaderPass;
import dev.dio.client.render.GlowyShaderPipeline;
import dev.dio.client.render.NoOpOutlineBufferSource;
import dev.dio.client.render.RainbowShaderPass;
import dev.dio.client.render.ReloadableShaderPass;
import dev.dio.client.render.ShaderPass;
import dev.dio.client.render.SkyboxShaderPass;
import dev.dio.client.render.SolidShaderPass;

import dev.dio.client.ClientAccess;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import com.mojang.blaze3d.pipeline.RenderTarget;


public final class ShaderRegistry implements ClientAccess {
   private static final ColorSubmitNodeStorage submitNodes;
   private static FeatureRenderDispatcher featureDispatcher;
   private static ColorOutlineBufferSource bufferSource;
   private final Object2ObjectOpenHashMap<String, ShaderPass> passes = new Object2ObjectOpenHashMap<>();
   public boolean renderingIntoTarget;
   public boolean renderingHands;

   private static FeatureRenderDispatcher getFeatureDispatcher() {
      if (featureDispatcher == null) {
         var renderBuffers = ClientAccess.dioMinecraft.renderBuffers();
         featureDispatcher = new FeatureRenderDispatcher(
            submitNodes,
            ClientAccess.dioMinecraft.getModelManager(),
            renderBuffers.bufferSource(),
            ClientAccess.dioMinecraft.getAtlasManager(),
            renderBuffers.outlineBufferSource(),
            renderBuffers.crumblingBufferSource(),
            ClientAccess.dioMinecraft.font,
            ClientAccess.dioMinecraft.gameRenderer.getGameRenderState()
         );
      }
      return featureDispatcher;
   }

   

   

   public static ColorSubmitNodeStorage getSubmitNodes() {
      return submitNodes;
   }

   public static ColorOutlineBufferSource getBufferSource() {
      if (bufferSource == null) {
         bufferSource = new ColorOutlineBufferSource();
      }

      return bufferSource;
   }

   public ShaderRegistry() {
      this(ClientAccess.dioMinecraft.getMainRenderTarget());
   }

   public ShaderRegistry(RenderTarget target) {

      this.register("outline", new ESPOutlineShaderPass());

      this.register("solid", new SolidShaderPass());

      this.register("rainbow", new RainbowShaderPass());

      this.register("gradient", new GradientShaderPass());

      this.register("bloom", new BloomShaderPass());

      this.register("custom", new CustomShaderPass());

      this.register("sky", new SkyboxShaderPass());

      this.register("dof", new DepthOfFieldPipeline(target));

      this.register("blur_mask", new BlurMaskPipeline(target));

      this.register("bloom_mask", new BloomMaskPipeline());

      this.register("glowy", new GlowyShaderPipeline());
   }

   static {
      submitNodes = new ColorSubmitNodeStorage();
   }

   public ShaderPass getPass(String id) {
      return this.passes.get(id);
   }

   public void reloadAll() {
      for (ShaderPass pass : this.passes.values()) {
         if (pass instanceof ReloadableShaderPass reloadable) {
            reloadable.reload((BaseShaderPass)pass);
         }
      }
   }

   private void register(String id, ShaderPass pass) {
      this.passes.put(id, pass);
   }

   public void render(String id, Runnable draw) {
      ShaderPass pass = this.getPass(id);
      pass.render(draw);
   }

   public static void finishFeatureRendering() {

      FeatureRenderDispatcher dispatcher = getFeatureDispatcher();
      dispatcher.renderAllFeatures();


   }

   public static void setRenderColor(int color) {

      getBufferSource()
         .setColorArgb(color);
      getSubmitNodes()
         .setColorArgb(color);
   }

}



