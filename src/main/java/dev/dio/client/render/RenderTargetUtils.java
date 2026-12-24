/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.render;

import dev.dio.client.ClientAccess;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.dio.mixin.MinecraftAccessor;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.apache.commons.io.IOUtils;

public final class RenderTargetUtils implements ClientAccess {
   private static RenderTarget savedMainRenderTarget;

   public static void popFramebuffer() {
      ((LevelRendererFramebufferAccess)ClientAccess.dioMinecraft.levelRenderer).dio$popFramebuffer();
   }

   public static void restoreRenderTargets() {
      popFramebuffer();
      if (savedMainRenderTarget != null) {
         setMainRenderTarget(
            savedMainRenderTarget
         );
         savedMainRenderTarget = null;
      }
   }

   private RenderTargetUtils() {
      throw new AssertionError();
   }

   public static void pushFramebuffer(RenderTarget target) {
      ((LevelRendererFramebufferAccess)ClientAccess.dioMinecraft.levelRenderer)
         .dio$pushFramebuffer(target);
   }

   public static void overrideRenderTargets(RenderTarget target) {
      savedMainRenderTarget = ClientAccess.dioMinecraft.getMainRenderTarget();
      pushFramebuffer(target);
      setMainRenderTarget(target);
   }

   public static void setMainRenderTarget(RenderTarget target) {
      ((MinecraftAccessor)ClientAccess.dioMinecraft).dio$setMainRenderTarget(target);
   }

   public static String readShaderSource(String resourcePath) {
      try {
         InputStream stream = BaseShaderPass.class.getResourceAsStream("/assets/dio/shaders/" + resourcePath);
         assert stream != null;
         return IOUtils.toString(stream, StandardCharsets.UTF_8);
      } catch (IOException | AssertionError failure) {
         failure.printStackTrace();
         return "";
      }
   }
}

