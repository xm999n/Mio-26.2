/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.gui.screens;

import dev.dio.client.ClientAccess;
import dev.dio.client.ClientContext;
import dev.dio.client.audio.BuiltinSound;
import dev.dio.client.gui.panels.Panel;
import dev.dio.client.gui.components.ButtonComponent;
import dev.dio.client.render.FontRenderer;
import dev.dio.client.managers.ConfigurationManager;
import dev.dio.client.utils.collections.NamedIdentifier;
import dev.dio.client.settings.Setting;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.gui.screens.Screen;

public class SoundSelectionScreen extends ClientScreen {
   private final Setting<dev.dio.client.utils.collections.NamedIdentifier> selectedSetting;
   private final Screen parentScreen;

   public SoundSelectionScreen(Setting<dev.dio.client.utils.collections.NamedIdentifier> selectedSetting, Screen parentScreen) {
      this.selectedSetting = selectedSetting;
      this.parentScreen = parentScreen;
      this.rebuildSoundPanels();
   }

   @Override
   public void closeWithTransition() {
      if (this.parentScreen instanceof ClientScreen clientScreen) {
         clientScreen.open();
      } else {
         ClientAccess.dioMinecraft.setScreen(
            this.parentScreen
         );
      }
   }

   @Override
   public void onFilesDrop(List paths) {
      for (Object pathElement : paths) {
         Path droppedFile = (Path)pathElement;
         if (droppedFile.toFile().getName().endsWith(".ogg")) {
            Path customSoundsDirectory = ConfigurationManager.SOUNDS_DIRECTORY.resolve("custom");
            customSoundsDirectory.toFile().mkdirs();

            try {
               Files.copy(droppedFile, customSoundsDirectory.resolve(droppedFile.getFileName()));
            } catch (IOException exception) {
               exception.printStackTrace();
            }
         }
      }

      ClientContext.soundManager
         .reload();
      this.rebuildSoundPanels();
   }

   private void rebuildSoundPanels() {
      this.getPanels()
         .clear();
      synchronized (ClientContext.soundManager
         .getSoundIds()) {
         AtomicInteger panelIndex = new AtomicInteger(0);
         ClientContext.soundManager
            .getSoundIds()
            .stream()
            .map((java.util.function.Function<dev.dio.client.utils.collections.NamedIdentifier, java.lang.String>)NamedIdentifier::getCategory)
            .filter((java.util.function.Predicate<java.lang.String>)(category -> !category.isEmpty()))
            .distinct()
            .forEach(
               category -> {
                  Panel categoryPanel = new Panel(
                     FontRenderer.capitalize(category)
                  );
                  this.getPanels()
                     .add(categoryPanel);
                  categoryPanel.setX(
                     categoryPanel.getX()
                        + (
                              categoryPanel.getWidth()
                                 + 3
                           )
                           * panelIndex.getAndIncrement()
                  );
               }
            );

         for (Object soundElement : ClientContext.soundManager
            .getSoundIds()) {
            NamedIdentifier soundId = (NamedIdentifier)soundElement;
            for (Panel panel : this.getPanels()) {
               if (panel.getName().equalsIgnoreCase(soundId.getCategory())
                  && !soundId.equals(BuiltinSound.HORROR.getIdentifier()))
                {
                  panel.getChildren()
                     .add(new SoundOptionButton(this, panel, soundId));
                  break;
               }
            }
         }

         for (Panel panel : this.getPanels()) {
            panel.getChildren()
               .sort(
                  Comparator.comparing(
                     child -> child instanceof ButtonComponent button
                        ? button.getLabel()
                        : ""
                  )
               );
         }
      }
   }

   public Setting<dev.dio.client.utils.collections.NamedIdentifier> getSelectedSetting() {
      return this.selectedSetting;
   }

}

