/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.Map;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * Immediate-style sink: every render type gets its own mesh buffer, and
 * {@link #endBatch(RenderType)} uploads and draws the built mesh through
 * {@link MeshDrawContext}.
 */
public final class ImmediateDioBufferSource implements DioBufferSource {
   private final int capacity;
   private final Map<RenderType, MeshBuffer> buffers = new Object2ObjectOpenHashMap<>();

   public ImmediateDioBufferSource() {
      this(1536);
   }

   public ImmediateDioBufferSource(int capacity) {
      this.capacity = capacity;
   }

   @Override
   public VertexConsumer getBuffer(RenderType renderType) {
      return this.buffers.computeIfAbsent(renderType, type -> MeshBuffer.create(this.capacity)
         .setFormat(type.mode(), type.format()));
   }

   @Override
   public void endBatch(RenderType renderType) {
      MeshBuffer buffer = this.buffers.remove(renderType);
      if (buffer != null && buffer.isBuilding()) {
         buffer.draw(renderType);
      }
   }

   @Override
   public void endBatch() {
      for (RenderType renderType : new Object2ObjectOpenHashMap<>(this.buffers).keySet()) {
         this.endBatch(renderType);
      }
   }

   @Override
   public void endBatchAndClean() {
      this.endBatch();
   }
}


