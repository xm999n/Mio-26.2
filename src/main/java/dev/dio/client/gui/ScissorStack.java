/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.gui;

import dev.dio.client.ClientAccess;
import dev.dio.client.render.GuiScaleUtils;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.ScissorState;
import java.util.ArrayDeque;
import java.util.Deque;
import org.joml.Vector4d;
import org.joml.Vector4i;

public final class ScissorStack implements ClientAccess {
   private static final Deque<ScissorRegion> regions = new ArrayDeque<>();
   private static boolean emptyClip;

   private ScissorStack() {
   }

   public static boolean isClipEmpty() {
      return emptyClip;
   }

   public static void pop() {
      regions.removeLast();
      if (regions.isEmpty()) {
         emptyClip = false;
         getScissorState().disable();
      } else {
         ScissorRegion previousRegion = regions.getLast();
         apply(previousRegion.framebufferBounds(), previousRegion.empty());
      }
   }

   public static void push(
      int x, int y, int width, int height
   ) {
      ScissorRegion region = ScissorRegion.create(x, y, width, height);
      apply(region.framebufferBounds(), region.empty());
      regions.addLast(region);
   }

   private static ScissorState getScissorState() {
      return RenderSystem.getScissorStateForRenderTypeDraws();
   }

   public static void pushIntersection(
      int x, int y, int width, int height
   ) {
      ScissorRegion previousRegion = regions.peekLast();
      if (previousRegion != null) {
         Vector4i previousBounds = previousRegion.guiBounds();
         int intersectionX = Math.max(previousBounds.x, x);
         int intersectionY = Math.max(previousBounds.y, y);
         int intersectionWidth = Math.min(previousBounds.x + previousBounds.z, x + width) - intersectionX;
         int intersectionHeight = Math.min(previousBounds.y + previousBounds.w, y + height) - intersectionY;
         if (intersectionWidth <= 0 || intersectionHeight <= 0) {
            pushEmpty(intersectionX, intersectionY);
         } else {
            push(intersectionX, intersectionY, intersectionWidth, intersectionHeight);
         }
      } else {
         push(x, y, width, height);
      }
   }

   private static void pushEmpty(int x, int y) {
      ScissorRegion region = new ScissorRegion(
         new Vector4i(x, y, 0, 0), new Vector4i(0, 0, 0, 0), true
      );
      getScissorState().disable();
      emptyClip = true;
      regions.addLast(region);
   }

   private static void apply(Vector4i bounds, boolean empty) {
      emptyClip = empty;
      if (empty) {
         getScissorState().disable();
      } else {
         getScissorState().enable(bounds.x, bounds.y, bounds.z, bounds.w);
      }
   }

   public static void enableFramebufferScissor(
      int x, int y, int width, int height
   ) {
      ScissorRegion region = ScissorRegion.create(x, y, width, height);
      apply(region.framebufferBounds(), region.empty());
   }

   record ScissorRegion(
      Vector4i guiBounds,
      Vector4i framebufferBounds,
      boolean empty
   ) {
      private static final Vector4d framebufferBoundsScratch = new Vector4d();

      public static ScissorStack.ScissorRegion create(
         int x, int y, int width, int height
      ) {
         double framebufferScale = ClientAccess.dioMinecraft.getWindow().getGuiScale() * GuiScaleUtils.getScaleMultiplier();
         float guiHeight = (float)(
            ClientAccess.dioMinecraft.getWindow().getHeight()
               / framebufferScale
         );
         framebufferBoundsScratch.set(x, guiHeight - y - height, width, height)
            .mul(framebufferScale)
            .sub(0.0, 0.0, 0.0, 1.0);

         int targetWidth = ClientAccess.dioMinecraft.getMainRenderTarget().width;
         int targetHeight = ClientAccess.dioMinecraft.getMainRenderTarget().height;
         int x0 = Math.max((int)framebufferBoundsScratch.x, 0);
         int y0 = Math.max((int)framebufferBoundsScratch.y, 0);
         int x1 = Math.min((int)framebufferBoundsScratch.x + (int)framebufferBoundsScratch.z, targetWidth);
         int y1 = Math.min((int)framebufferBoundsScratch.y + (int)framebufferBoundsScratch.w, targetHeight);
         boolean isEmpty = x1 <= x0 || y1 <= y0;
         Vector4i guiBounds = new Vector4i(x, y, width, height);
         Vector4i framebufferBounds = isEmpty
            ? new Vector4i(0, 0, 0, 0)
            : new Vector4i(x0, y0, x1 - x0, y1 - y0);
         return new ScissorStack.ScissorRegion(guiBounds, framebufferBounds, isEmpty);
      }
   }
}
