/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.ScissorState;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import dev.dio.client.gui.ScissorStack;
import net.minecraft.client.renderer.rendertype.RenderType;

public final class MeshDrawContext {
   private static final MeshBuffer SHARED_BUFFER = MeshBuffer.create();
   private static RenderType currentRenderType;

   public static RenderType getRenderType() {
      return currentRenderType;
   }

   public static void draw(MeshData mesh) {
      RenderSystem.assertOnRenderThread();
      RenderType renderType = getRenderType();
      if (renderType == null || mesh == null) {
         if (mesh != null) {
            mesh.close();
         }
         return;
      }

      MeshData.DrawState state = mesh.drawState();
      if (state.indexCount() <= 0) {
         mesh.close();
         return;
      }

      ScissorState scissor = RenderSystem.getScissorStateForRenderTypeDraws();
      boolean worldDraw = ClientRenderTypes.isWorldRenderType(renderType);
      boolean scissorEnabled = scissor.enabled();
      int scissorX = scissor.x();
      int scissorY = scissor.y();
      int scissorWidth = scissor.width();
      int scissorHeight = scissor.height();

      if (!worldDraw
         && (ScissorStack.isClipEmpty() || scissorEnabled && (scissorWidth <= 0 || scissorHeight <= 0))) {
         mesh.close();
         return;
      }

      // 世界几何不继承 GUI 裁剪：否则上一帧 HUD 遗留的 scissor 会把 ESP / Chams 裁掉
      if (worldDraw && scissorEnabled) {
         scissor.disable();
      }

      try {
         renderType.draw(mesh);
      } finally {
         if (worldDraw && scissorEnabled) {
            scissor.enable(scissorX, scissorY, scissorWidth, scissorHeight);
         }
      }
   }

   public static void setRenderType(RenderType renderType) {
      currentRenderType = renderType;
   }

   public static void draw(BufferBuilder builder) {
      draw(builder.buildOrThrow());
   }

   public static MeshBuffer getBuffer() {
      return SHARED_BUFFER;
   }
}
