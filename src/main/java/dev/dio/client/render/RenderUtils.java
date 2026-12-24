/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.render;

import java.util.Optional;
import org.joml.Vector4f;

import dev.dio.client.render.MeshDrawContext;

import com.mojang.blaze3d.vertex.VertexFormat;

import dev.dio.client.ClientAccess;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.AutoStorageIndexBuffer;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.dio.mixin.GameRendererAccessor;
import java.awt.Color;
import java.util.OptionalInt;
import net.minecraft.client.Camera;
import net.minecraft.client.gui.Font.DisplayMode;


import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL32C;

public final class RenderUtils implements ClientAccess {
   public static final RenderUtils INSTANCE = new RenderUtils();
   public static final Matrix4f WORLD_PROJECTION_MATRIX = new Matrix4f();
   private static final int[] renderColor = new int[4];
   private static final DioBufferSource ENTITY_BUFFERS = new ImmediateDioBufferSource(786432);
   private static final net.minecraft.client.renderer.SubmitNodeStorage ENTITY_SUBMIT_NODES = new net.minecraft.client.renderer.SubmitNodeStorage();
   private static float partialTick;
   private static boolean inverseViewBobbing;
   private static net.minecraft.client.renderer.feature.FeatureRenderDispatcher entityFeatureDispatcher;

   public static void setColorAlpha(int alpha) {
      setColorComponents(
         renderColor[0],
         renderColor[1],
         renderColor[2],
         alpha
      );
   }

   public static net.minecraft.client.renderer.SubmitNodeStorage getSubmitNodeStorage() {
      return ENTITY_SUBMIT_NODES;
   }

   public static DioBufferSource getEntityBuffers() {
      return ENTITY_BUFFERS;
   }

   public static void setLineSmoothing(boolean enabled) {
      if (enabled) {
         GL32C.glEnable(GL32C.GL_LINE_SMOOTH);
      } else {
         GL32C.glDisable(GL32C.GL_LINE_SMOOTH);
      }
   }

   public static void setPartialTick(float framePartialTick) {
      partialTick = framePartialTick;
   }

   private RenderUtils() {
   }

   public static float getPartialTick() {
      return partialTick;
   }

   public static void setLineWidth(float width) {
      GL32C.glLineWidth(width);
   }

   public void renderEntity(
      Entity entity, float partialTick, PoseStack poses, DioBufferSource buffers
   ) {
      EntityRenderDispatcher dispatcher = ClientAccess.dioMinecraft.getEntityRenderDispatcher();
      Vec3 cameraPosition = ClientAccess.dioMinecraft.gameRenderer
         .getMainCamera()
         .position();
      double entityX = Mth.lerp(partialTick, entity.xOld, entity.getX());
      double entityY = Mth.lerp(partialTick, entity.yOld, entity.getY());
      double entityZ = Mth.lerp(partialTick, entity.zOld, entity.getZ());
      EntityRenderState renderState = dispatcher.extractEntity(entity, partialTick);
      CameraRenderState cameraRenderState = ClientAccess.dioMinecraft.gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
      dispatcher.submit(
         renderState,
         cameraRenderState,
         entityX - cameraPosition.x,
         entityY - cameraPosition.y,
         entityZ - cameraPosition.z,
         poses,
         RenderUtils.getSubmitNodeStorage()
      );
   }

   public static void clearColor(RenderTarget target, Color color) {
      int clearColor = ARGB.color(0, color.getRed(), color.getGreen(), color.getBlue());
      RenderSystem.getDevice().createCommandEncoder().clearColorTexture(target.getColorTexture(), clearColor);
   }

   public static void clearColor(RenderTarget target) {
      clearColor(target, Color.white);
   }

   public static void translateToCamera(PoseStack poses, Vec3 position) {
      Vec3 cameraPosition = ClientAccess.dioMinecraft.gameRenderer
         .getMainCamera()
         .position();
      double relativeX = position.x - cameraPosition.x;
      double relativeY = position.y - cameraPosition.y;
      double relativeZ = position.z - cameraPosition.z;
      poses.translate(relativeX, relativeY, relativeZ);
   }

   public void drawRectOutline(
      PoseStack poses, float left, float top, float right, float bottom, Color color
   ) {
      if (right < left) {
         float previousLeft = left;
         left = right;
         right = previousLeft;
      }

      if (bottom < top) {
         float previousTop = top;
         top = bottom;
         bottom = previousTop;
      }

      this.drawHorizontalLine(poses, left, right, top, color);
      this.drawVerticalLine(poses, right, top, bottom, color);
      this.drawHorizontalLine(poses, left, right, bottom, color);
      this.drawVerticalLine(poses, left, top, bottom, color);
   }

   protected void drawHorizontalLine(
      PoseStack poses, float left, float right, float y, Color color
   ) {
      if (right < left) {
         float previousLeft = left;
         left = right;
         right = previousLeft;
      }

      this.fillRect(
         poses, left, y, right + 1.0F, y + 1.0F, color
      );
   }

   public static void applyInverseViewBobbing(PoseStack poses, float partialTick) {
      inverseViewBobbing = true;
      if (ClientAccess.dioMinecraft.options.bobView().get()) {
         ((GameRendererAccessor)ClientAccess.dioMinecraft.gameRenderer)
            .dio$bobView(ClientAccess.dioMinecraft.gameRenderer.getGameRenderState().levelRenderState.cameraRenderState, poses);
      }

      inverseViewBobbing = false;
   }

   public static void blitToMain(RenderTarget target, RenderPipeline pipeline) {
      blitToMain(target, pipeline, FilterMode.NEAREST);
   }

   public static void blitToMain(RenderTarget target, RenderPipeline pipeline, FilterMode filter) {
      AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
      GpuBuffer indexBuffer = indices.getBuffer(6);
      GpuTextureView outputTexture = ClientAccess.dioMinecraft.getMainRenderTarget().getColorTextureView();

      try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Blit render target", outputTexture, OptionalInt.empty())) {
         renderPass.setPipeline(pipeline);
         RenderSystem.bindDefaultUniforms(renderPass);
         renderPass.setIndexBuffer(indexBuffer, indices.type());
         renderPass.bindTexture("InSampler", target.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(filter));
         renderPass.drawIndexed(6, 1, 0, 0);
      }
   }

   public void drawWorldText(
      PoseStack poses, String text, Vec3 position, double scale, Color color, boolean shadow
   ) {
      this.drawWorldText(poses, text, position, 0.0F, 0.0F, scale, color, shadow);
   }

   public void drawWorldTexture(
      PoseStack poses, Vec3 position, float width, float height, double scale, Color color, Identifier texture
   ) {
      poses.pushPose();
      translateToCamera(poses, position);
      poses.mulPose(
         ClientAccess.dioMinecraft.getEntityRenderDispatcher().camera.rotation()
      );
      poses.scale(0.025F * (float)scale, -0.025F * (float)scale, 1.0F);
      int halfWidth = (int)(width / 2.0F);
      GuiDrawUtils.drawTexture(
         poses, texture, -halfWidth, -halfWidth, 0.0F, 0.0F, (int)width, (int)height, (int)width, (int)height, color.hashCode()
      );
      getEntityBuffers().endBatch();
      poses.popPose();
   }

   public void drawWorldRect(
      PoseStack poses, Vec3 position, float offsetX, float offsetY, float width, float height, double scale, Color color
   ) {
      poses.pushPose();
      translateToCamera(poses, position);
      poses.mulPose(
         ClientAccess.dioMinecraft.getEntityRenderDispatcher().camera.rotation()
      );
      poses.translate(offsetX, offsetY, 0.0F);
      poses.scale(0.025F * (float)scale, -0.025F * (float)scale, (float)(0.025F * scale));
      int halfWidth = (int)(width / 2.0F);
      this.fillRect(
         poses, -halfWidth, 0.0F, (int)(width - halfWidth), (int)height, color
      );
      poses.popPose();
   }

   public void fillRect(
      PoseStack poses, float left, float top, float right, float bottom, int z, int color
   ) {
      if (left < right) {
         float previousLeft = left;
         left = right;
         right = previousLeft;
      }

      if (top < bottom) {
         float previousTop = top;
         top = bottom;
         bottom = previousTop;
      }

      BufferBuilder vertices = MeshBuffer.create().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
      vertices.addVertex(poses.last().pose(), left, bottom, z).setColor(color);
      vertices.addVertex(poses.last().pose(), right, bottom, z).setColor(color);
      vertices.addVertex(poses.last().pose(), right, top, z).setColor(color);
      vertices.addVertex(poses.last().pose(), left, top, z).setColor(color);
      MeshDrawContext.setRenderType(ClientRenderTypes.gui());
      MeshDrawContext.draw(vertices);
   }

   public void fillRect(
      PoseStack poses, float left, float top, float right, float bottom, int color
   ) {
      this.fillRect(poses, left, top, right, bottom, 0, color);
   }

   public void drawWorldText(
      PoseStack poses, String text, Vec3 position, float offsetX, float offsetY, float textX, float textY, double scale, Color color, boolean shadow
   ) {
      poses.pushPose();
      translateToCamera(poses, position);
      poses.mulPose(
         ClientAccess.dioMinecraft.getEntityRenderDispatcher().camera.rotation()
      );
      poses.translate(offsetX, offsetY, 0.0F);
      poses.scale(0.025F * (float)scale, -0.025F * (float)scale, (float)(0.025F * scale));
      if (shadow) {
         FontRenderer.INSTANCE
            .drawWithShadow(poses, text, textX, textY, color, DisplayMode.SEE_THROUGH);
      } else {
         FontRenderer.INSTANCE
            .drawWithoutShadow(poses, text, textX, textY, color.hashCode(), DisplayMode.SEE_THROUGH);
      }

      poses.popPose();
   }

   public void drawWorldText(
      PoseStack poses, String text, Vec3 position, float offsetX, float offsetY, double scale, Color color, boolean shadow
   ) {
      this.drawWorldText(
         poses,
         text,
         position,
         offsetX,
         offsetY,
         -FontRenderer.INSTANCE
               .getWidth(text)
            / 2.0F,
         0.0F,
         scale,
         color,
         shadow
      );
   }

   public void addWorldLine(
      PoseStack poses, BufferBuilder vertices, Vec3 from, Vec3 to, float width, int startColor, int endColor
   ) {
      Vec3 cameraPosition = ClientAccess.dioMinecraft.getEntityRenderDispatcher()
         .camera
         .position();
      float fromX = (float)(from.x() - cameraPosition.x());
      float fromY = (float)(from.y() - cameraPosition.y());
      float fromZ = (float)(from.z() - cameraPosition.z());
      float toX = (float)(to.x() - cameraPosition.x());
      float toY = (float)(to.y() - cameraPosition.y());
      float toZ = (float)(to.z() - cameraPosition.z());
      VertexGeometry.appendLine(vertices, poses.last(), fromX, fromY, fromZ, toX, toY, toZ, width, startColor, endColor);
   }

   public void fillRect(
      PoseStack poses, float left, float top, float right, float bottom, Color color
   ) {
      this.fillRect(poses, left, top, right, bottom, color.hashCode());
   }

   public static void setRenderColor(
      float red, float green, float blue, float alpha
   ) {
      renderColor[0] = (int)(red * 255.0F);
      renderColor[1] = (int)(green * 255.0F);
      renderColor[2] = (int)(blue * 255.0F);
      renderColor[3] = (int)(alpha * 255.0F);
   }

   public static void clearDepth(RenderTarget target) {
      RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(target.getDepthTexture(), 1.0);
   }

   protected void drawVerticalLine(
      PoseStack poses, float x, float top, float bottom, Color color
   ) {
      if (bottom < top) {
         float previousTop = top;
         top = bottom;
         bottom = previousTop;
      }

      this.fillRect(
         poses, x, top + 1.0F, x + 1.0F, bottom, color
      );
   }

   public void flushEntities() {
      if (entityFeatureDispatcher == null) {
         var renderBuffers = ClientAccess.dioMinecraft.renderBuffers();
         entityFeatureDispatcher = new net.minecraft.client.renderer.feature.FeatureRenderDispatcher(
            ENTITY_SUBMIT_NODES,
            ClientAccess.dioMinecraft.getModelManager(),
            renderBuffers.bufferSource(),
            ClientAccess.dioMinecraft.getAtlasManager(),
            renderBuffers.outlineBufferSource(),
            renderBuffers.crumblingBufferSource(),
            ClientAccess.dioMinecraft.font,
            ClientAccess.dioMinecraft.gameRenderer.getGameRenderState()
         );
      }
      entityFeatureDispatcher.renderAllFeatures();

      ENTITY_BUFFERS.endBatch();
   }

   public static int[] getRenderColor() {
      return renderColor;
   }

   public static void setColorComponents(
      int red, int green, int blue, int alpha
   ) {
      renderColor[0] = red;
      renderColor[1] = green;
      renderColor[2] = blue;
      renderColor[3] = alpha;
   }

   public static void applyCameraRotation(PoseStack poses) {
      Camera camera = ClientAccess.dioMinecraft.gameRenderer.getMainCamera();
      poses.mulPose(Axis.XP.rotationDegrees(camera.xRot()));
      poses.mulPose(Axis.YP.rotationDegrees(camera.yRot() + 180.0F));
   }

   public static void applyCameraRotation(Matrix4f matrix) {
      Camera camera = ClientAccess.dioMinecraft.gameRenderer.getMainCamera();
      matrix.rotate(Axis.XP.rotationDegrees(camera.xRot()));
      matrix.rotate(Axis.YP.rotationDegrees(camera.yRot() + 180.0F));
   }

   public static void blitToMain(RenderTarget target) {
      blitToMain(
         target, ClientRenderPipelines.BLIT_TRANSLUCENT
      );
   }

   public static void setColorAlpha(float alpha) {
      setColorComponents(
         renderColor[0],
         renderColor[1],
         renderColor[2],
         (int)(alpha * 255.0F)
      );
   }

   public static boolean isInverseViewBobbing() {
      return inverseViewBobbing;
   }

}
















