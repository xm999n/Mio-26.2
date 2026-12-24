/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client;

import dev.dio.client.gui.screens.ClickGuiScreen;
import dev.dio.client.gui.screens.HudEditorScreen;
import dev.dio.client.integrations.baritone.BaritoneBridge;
import dev.dio.client.integrations.xaero.WaypointAdapter;
import dev.dio.client.managers.AliasRegistry;
import dev.dio.client.managers.AutoPresetRegistry;
import dev.dio.client.managers.BlockColorRegistry;
import dev.dio.client.managers.ChatFilterRegistry;
import dev.dio.client.managers.CommandRegistry;
import dev.dio.client.managers.ConfigurationManager;
import dev.dio.client.managers.CrystalInteractionManager;
import dev.dio.client.managers.GlintRegistry;
import dev.dio.client.managers.HoleManager;
import dev.dio.client.managers.HudModuleRegistry;
import dev.dio.client.managers.InputOverrideManager;
import dev.dio.client.managers.InventoryStateManager;
import dev.dio.client.managers.KitRegistry;
import dev.dio.client.managers.MacroRegistry;
import dev.dio.client.managers.ModuleRegistry;
import dev.dio.client.managers.MovementPredictionManager;
import dev.dio.client.managers.RotationManager;
import dev.dio.client.managers.ServerStateManager;
import dev.dio.client.managers.ShaderRegistry;
import dev.dio.client.managers.SocialRegistry;
import dev.dio.client.managers.SoundManager;
import dev.dio.client.managers.StashRegistry;
import dev.dio.client.managers.SwingInteractionManager;
import dev.dio.client.managers.TaskScheduler;
import dev.dio.client.managers.TickRateController;
import dev.dio.client.managers.TradeRegistry;
import dev.dio.client.managers.WaypointRegistry;
import dev.dio.client.managers.WorldStateManager;
import dev.dio.client.modules.Module;
import dev.dio.client.render.FeatureBoxRenderer;
import dev.dio.client.render.text.LanguageTable;
import dev.dio.client.utils.FrameTiming;
import dev.dio.client.utils.combat.TotemPopTracker;
import dev.dio.client.utils.entity.PlayerStateTracker;
import dev.dio.client.utils.movement.MovementSpeedTracker;
import dev.dio.client.utils.world.BlockBreakTracker;
import dev.dio.client.utils.world.MapDataCache;
import java.util.Objects;

public final class ClientContext {
   public static TickRateController tickRateController;
   public static ConfigurationManager configurationManager;
   public static RotationManager rotationManager;
   public static volatile ModuleRegistry moduleRegistry;
   public static CommandRegistry commandRegistry;
   public static FrameTiming frameTiming;
   public static ServerStateManager serverStateManager;
   public static SocialRegistry socialRegistry;
   public static WaypointRegistry waypointRegistry;
   public static HoleManager holeManager;
   public static SoundManager soundManager;
   public static MacroRegistry macroRegistry;
   public static InventoryStateManager inventoryStateManager;
   public static MovementPredictionManager movementPredictionManager;
   public static TotemPopTracker totemPopTracker;
   public static MovementSpeedTracker movementSpeedTracker;
   public static PlayerStateTracker playerStateTracker;
   public static FeatureBoxRenderer featureBoxRenderer;
   public static TickRateController.PlayerTicks playerTickController;
   public static StashRegistry stashRegistry;
   public static TaskScheduler taskScheduler;
   public static HudModuleRegistry hudModuleRegistry;
   public static WorldStateManager worldStateManager;
   public static CrystalInteractionManager crystalInteractionManager;
   public static MapDataCache mapDataCache;
   public static KitRegistry kitRegistry;
   public static AliasRegistry aliasRegistry;
   public static ChatFilterRegistry chatFilterRegistry;
   public static GlintRegistry glintRegistry;
   public static BlockBreakTracker blockBreakTracker;
   public static ShaderRegistry shaderRegistry;
   public static TradeRegistry tradeRegistry;
   public static BlockColorRegistry blockColorRegistry;
   public static AutoPresetRegistry autoPresetRegistry;
   public static InputOverrideManager inputOverrides;
   public static LanguageTable languageTable;
   public static SwingInteractionManager swingManager;
   public static BaritoneBridge baritoneBridge;
   public static WaypointAdapter waypointAdapter;
   public static ClickGuiScreen clickGui;
   private static HudEditorScreen hudEditor;

   private ClientContext() {
   }

   public static <T extends Module> T getModule(Class<T> moduleType) {
      Objects.requireNonNull(moduleType, "Module type");
      ModuleRegistry registry = moduleRegistry;
      return registry == null ? null : moduleType.cast(registry.getModule(moduleType));
   }

   public static ClickGuiScreen getClickGui() {
      if (clickGui == null) {
         clickGui = new ClickGuiScreen();
      }

      return clickGui;
   }

   public static HudEditorScreen getHudEditor() {
      if (hudEditor == null) {
         hudEditor = new HudEditorScreen();
      }

      return hudEditor;
   }
}
