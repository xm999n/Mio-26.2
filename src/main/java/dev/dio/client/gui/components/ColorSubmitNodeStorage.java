/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.gui.components;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState.LeashState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.item.ItemStackRenderState.FoilType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Submit-node storage that replaces every submitted tint with Dio's current
 * ESP/chams colour. 26.2 renders through submit nodes instead of immediate
 * buffer sources, so colouring has to happen on the submitted data.
 */
public class ColorSubmitNodeStorage extends SubmitNodeStorage {
   private int colorArgb;
   private int[] itemTintColors;

   @Override
   public SubmitNodeCollection order(int order) {
      return this.getSubmitsPerOrder().computeIfAbsent(order, ignoredOrder -> new ColorSubmitNodeStorage.ColoredSubmitNodeCollection(this));
   }

   public void setColorArgb(int argb) {
      this.colorArgb = argb;
   }

   private int[] blockTintLayers() {
      return new int[]{this.colorArgb, this.colorArgb, this.colorArgb, this.colorArgb};
   }

   private class ColoredSubmitNodeCollection extends SubmitNodeCollection {
      public ColoredSubmitNodeCollection(SubmitNodeStorage storage) {
         super(storage);
      }

      @Override
      public void submitShadow(PoseStack poseStack, float shadowRadius, List<EntityRenderState.ShadowPiece> shadowPieces) {
      }

      @Override
      public void submitNameTag(
         PoseStack poseStack, Vec3 nameTagAttachment, int offset, Component nameTag, boolean seeThrough, int packedLight, double scale, CameraRenderState cameraState
      ) {
      }

      @Override
      public void submitText(
         PoseStack poseStack, float x, float y, FormattedCharSequence text, boolean dropShadow, DisplayMode displayMode, int packedLight, int color, int backgroundColor, int outlineColor
      ) {
      }

      @Override
      public void submitFlame(PoseStack poseStack, EntityRenderState renderState, Quaternionf rotation) {
      }

      @Override
      public void submitLeash(PoseStack poseStack, LeashState leashState) {
      }

      @Override
      public <S> void submitModel(
         Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int packedLight, int packedOverlay, int tintColor, TextureAtlasSprite sprite, int outlineColor, CrumblingOverlay crumblingOverlay
      ) {
         super.submitModel(
            model,
            state,
            poseStack,
            renderType,
            packedLight,
            packedOverlay,
            ColorSubmitNodeStorage.this.colorArgb,
            sprite,
            0,
            crumblingOverlay
         );
      }

      @Override
      public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState movingBlockState) {
      }

      @Override
      public void submitBlockModel(
         PoseStack poseStack, RenderType renderType, List<BlockStateModelPart> modelParts, int[] tintLayers, int packedLight, int packedOverlay, int outlineColor
      ) {
         super.submitBlockModel(
            poseStack,
            renderType,
            modelParts,
            ColorSubmitNodeStorage.this.blockTintLayers(),
            packedLight,
            packedOverlay,
            outlineColor
         );
      }

      @Override
      public void submitItem(
         PoseStack poseStack, ItemDisplayContext displayContext, int packedLight, int packedOverlay, int outlineColor, int[] tintLayers, List<BakedQuad> quads, FoilType foilType
      ) {
         if (ColorSubmitNodeStorage.this.itemTintColors == null
            || ColorSubmitNodeStorage.this.itemTintColors[0] != ColorSubmitNodeStorage.this.colorArgb) {
            ColorSubmitNodeStorage.this.itemTintColors = new int[]{
               ColorSubmitNodeStorage.this.colorArgb, ColorSubmitNodeStorage.this.colorArgb,
               ColorSubmitNodeStorage.this.colorArgb, ColorSubmitNodeStorage.this.colorArgb
            };
         }

         super.submitItem(
            poseStack,
            displayContext,
            packedLight,
            packedOverlay,
            outlineColor,
            ColorSubmitNodeStorage.this.itemTintColors,
            quads,
            foilType
         );
      }

      @Override
      public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, SubmitNodeCollector.CustomGeometryRenderer renderer) {
      }

      @Override
      public void submitParticleGroup(SubmitNodeCollector.ParticleGroupRenderer particles) {
      }
   }
}




