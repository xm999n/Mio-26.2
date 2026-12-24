/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.modules.misc;


import java.util.function.Predicate;
import dev.dio.client.ClientAccess;
import dev.dio.client.ClientContext;
import dev.dio.client.audio.BuiltinSound;
import dev.dio.client.render.FontRenderer;
import dev.dio.client.audio.SoundClip;
import dev.dio.client.managers.SoundManager;
import dev.dio.client.utils.chat.ChatUtils;
import dev.dio.client.utils.collections.NamedIdentifier;
import dev.dio.client.modules.Module;
import dev.dio.client.modules.ModuleCategory;
import dev.dio.client.settings.BooleanSetting;
import dev.dio.client.settings.EnumSetting;
import dev.dio.client.settings.IdentifierSetting;
import dev.dio.client.settings.NamedEntry;
import dev.dio.client.settings.NumberSetting;
import dev.dio.client.settings.Setting;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import javax.imageio.ImageIO;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public class ExtraScreenshotModule extends Module {
   private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
   public final Setting<ModeChoice> modeSetting;
   public final Setting<Boolean> deleteFileSetting;
   private final Setting<Boolean> soundSetting;
   private final Setting<NamedIdentifier> pathSetting;
   private final Setting<Float> volumeSetting;

   private void playScreenshotSound() {
      Setting<Boolean> soundOption = this.soundSetting;
      Boolean playSound = soundOption.getValue();
      if (playSound) {
         SoundManager soundManagerSnapshot = ClientContext.soundManager;
         Setting<NamedIdentifier> pathOption = this.pathSetting;
         NamedIdentifier soundId = pathOption.getValue();
         SoundClip soundSnapshot = soundManagerSnapshot.getSound(soundId);
         Setting<Float> volumeOption = this.volumeSetting;
         float soundVolume = volumeOption.getValue();
         soundSnapshot.play(soundVolume);
      }
   }

   public boolean isModeNone() {
      return this.modeSetting.getValue() == ExtraScreenshotModule.ModeChoice.NONE;
   }

   public void processScreenshotBytes(byte[] imageBytes) {
      ModeChoice mode = this.modeSetting.getValue();
      try { this.playScreenshotSound(); }
      catch (Exception failure) { LOGGER.warn("Could not play screenshot sound", failure); }
      if (mode == ModeChoice.NONE) return;
      try {
         BufferedImage source = ImageIO.read(new ByteArrayInputStream(imageBytes));
         if (source == null) throw new IOException("Unsupported screenshot format");
         BufferedImage image = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
         Graphics2D graphics = image.createGraphics();
         try { graphics.drawImage(source, 0, 0, null); }
         finally { graphics.dispose(); }
         this.copyImageToClipboard(new ClipboardImage(image));
         ChatUtils.printChat(Component.literal("Copied screenshot to clipboard."), ChatUtils.moduleSignature(this));
      } catch (Exception failure) {
         LOGGER.warn("Screenshot copy failed", failure);
         var message = Component.literal("Failed to copy the screenshot!").withStyle(ChatFormatting.RED);
         ChatUtils.printChat(message, ChatUtils.moduleSignature(this), ChatUtils.MessagePriority.MID);
      }
   }

   @Override
   public String getInfo() {
      Setting<ModeChoice> modeOption = this.modeSetting;
      return FontRenderer.capitalize(modeOption.getValue());
   }

   public boolean shouldDeleteFile() {
      Setting<ModeChoice> modeOption = this.modeSetting;
      if (modeOption.getValue() == ExtraScreenshotModule.ModeChoice.NONE) {
         return false;
      }
      return this.deleteFileSetting.getValue();
   }

   private void copyImageToClipboard(ClipboardImage image) {
      Toolkit toolkit = Toolkit.getDefaultToolkit();
      Clipboard clipboard = toolkit.getSystemClipboard();
      clipboard.setContents(image, null);
   }

   public void processScreenshot(NativeImage image) {
      byte[] imageBytes;
      try {
         try {
            imageBytes = this.encodeScreenshot(image);
            if (imageBytes == null) {
               throw new RuntimeException();
            }
         } catch (Exception encodingFailure) {
            Component message = Component.nullToEmpty("Failed to save the screenshot");
            ChatUtils.printChat(message, ChatUtils.moduleSignature(this), ChatUtils.MessagePriority.MID);
            return;
         }
      } finally {
         if (this.shouldDeleteFile()) {
            image.close();
         }
      }

      ClientAccess.executorService.submit((Runnable)() -> {
         try {
            this.processScreenshotBytes(imageBytes);
         } catch (Exception processingFailure) {
            LOGGER.warn("Could not process screenshot", processingFailure);
         }
      });
   }

   private byte[] encodeScreenshot(NativeImage image) throws IOException {
      try (ByteArrayOutputStream output = new ByteArrayOutputStream();
           WritableByteChannel channel = Channels.newChannel(output)) {
         if (!image.writeToChannel(channel)) throw new IOException("Screenshot encoding failed");
         return output.toByteArray();
      }
   }

   public ExtraScreenshotModule() {
      super("ExtraScreenshot", "Copies your screenshots to the clipboard.", ModuleCategory.MISC, new String[0]);
      this.modeSetting = this.add(new EnumSetting<>("Mode", ModeChoice.COPY));
      Predicate<Object> deleteFile = ignored -> this.modeSetting.getValue() != ModeChoice.NONE;
      this.deleteFileSetting = this.add(new BooleanSetting("DeleteFile", false, deleteFile));
      BooleanSetting sound = new BooleanSetting("Sound", false);
      sound.markVisibilityDependency();
      this.soundSetting = this.add(sound);
      this.pathSetting = this.add(new IdentifierSetting("Path", BuiltinSound.WARNING.getIdentifier()).dependsOn(this.soundSetting));
      this.volumeSetting = this.add(new NumberSetting<>("Volume", 1.0F, 0.0F, 1.0F).dependsOn(this.soundSetting));
   }

   public enum ModeChoice implements NamedEntry {
      NONE("None"),
      COPY("Copy");

      private final String displayName;

      @Override
      public String getName() {
         return this.displayName;
      }

      ModeChoice(String displayName) {
         this.displayName = displayName;
      }
   }
}
