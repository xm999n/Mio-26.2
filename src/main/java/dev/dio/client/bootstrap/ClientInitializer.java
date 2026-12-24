/*
 * ─────────────────────────────────────────────
 * Licensed under the MIT License.
 *
 * Dio is not affiliated with or endorsed by Mio.
 * Provided "as is", without warranty of any kind.
 * ─────────────────────────────────────────────
 */

package dev.dio.client.bootstrap;

import dev.dio.client.ClientAccess;
import dev.dio.client.ClientContext;
import dev.dio.client.DioClient;
import dev.dio.client.events.ClientInitializationEvent;
import dev.dio.client.integrations.baritone.BaritoneAdapter;
import dev.dio.client.integrations.baritone.DisabledBaritoneBridge;
import dev.dio.client.integrations.xaero.DisabledWaypointAdapter;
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
import dev.dio.client.managers.SocialRegistry;
import dev.dio.client.managers.SoundManager;
import dev.dio.client.managers.StashRegistry;
import dev.dio.client.managers.SwingInteractionManager;
import dev.dio.client.managers.TaskScheduler;
import dev.dio.client.managers.TickRateController;
import dev.dio.client.managers.TradeRegistry;
import dev.dio.client.managers.WaypointRegistry;
import dev.dio.client.managers.WorldStateManager;
import dev.dio.client.render.FeatureBoxRenderer;
import dev.dio.client.render.FontSupport;
import dev.dio.client.render.text.LanguageTable;
import dev.dio.client.utils.FrameTiming;
import dev.dio.client.utils.combat.TotemPopTracker;
import dev.dio.client.utils.entity.PlayerStateTracker;
import dev.dio.client.utils.inventory.CustomItemRegistries;
import dev.dio.client.utils.movement.MovementSpeedTracker;
import dev.dio.client.utils.world.BlockBreakTracker;
import dev.dio.client.utils.world.MapDataCache;
import java.util.Locale;
import java.util.Locale.Category;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;

public final class ClientInitializer {
   private boolean managersInitialized;
   private boolean clientInitialized;

   public void initialize() {
      requireEnvironment();
      if (this.managersInitialized) {
         return;
      }
      // Constructors publish services in dependency order before modules bind to them.
      ClientContext.baritoneBridge = FabricLoader.getInstance().isModLoaded("baritone-meteor")
         ? new BaritoneAdapter() : new DisabledBaritoneBridge();
      ClientContext.waypointAdapter = new DisabledWaypointAdapter();
      FontSupport.initialize();
      ClientContext.languageTable = new LanguageTable();
      ClientContext.inputOverrides = new InputOverrideManager();
      ClientContext.blockColorRegistry = new BlockColorRegistry();
      ClientContext.playerStateTracker = new PlayerStateTracker();
      ClientContext.serverStateManager = new ServerStateManager();
      ClientContext.blockBreakTracker = new BlockBreakTracker();
      ClientContext.tickRateController = new TickRateController();
      ClientContext.playerTickController = new TickRateController.PlayerTicks();
      ClientContext.movementPredictionManager = new MovementPredictionManager();
      ClientContext.holeManager = new HoleManager();
      ClientContext.totemPopTracker = new TotemPopTracker();
      ClientContext.movementSpeedTracker = new MovementSpeedTracker();
      ClientContext.rotationManager = new RotationManager();
      ClientContext.waypointRegistry = new WaypointRegistry();
      ClientContext.featureBoxRenderer = new FeatureBoxRenderer();
      ClientContext.taskScheduler = new TaskScheduler();
      ClientContext.moduleRegistry = new ModuleRegistry();
      ClientContext.hudModuleRegistry = new HudModuleRegistry();
      ClientContext.tradeRegistry = new TradeRegistry();
      ClientContext.commandRegistry = new CommandRegistry();
      ClientContext.frameTiming = new FrameTiming();
      ClientContext.macroRegistry = new MacroRegistry();
      ClientContext.socialRegistry = new SocialRegistry();
      ClientContext.soundManager = new SoundManager();
      ClientContext.inventoryStateManager = new InventoryStateManager();
      ClientContext.stashRegistry = new StashRegistry();
      ClientContext.worldStateManager = new WorldStateManager();
      ClientContext.crystalInteractionManager = new CrystalInteractionManager();
      ClientContext.mapDataCache = new MapDataCache();
      ClientContext.kitRegistry = new KitRegistry();
      ClientContext.aliasRegistry = new AliasRegistry();
      ClientContext.chatFilterRegistry = new ChatFilterRegistry();
      ClientContext.glintRegistry = new GlintRegistry();
      ClientContext.autoPresetRegistry = new AutoPresetRegistry();
      ClientContext.swingManager = new SwingInteractionManager();
      Locale.setDefault(Category.FORMAT, Locale.US);
      this.managersInitialized = true;
      DioClient.LOGGER.info("Dio main initialization completed.");
   }

   public void initializeClient() {
      requireEnvironment();
      if (!this.managersInitialized) {
         throw new IllegalStateException("Dio client initialization requires the main phase.");
      }
      if (this.clientInitialized) {
         return;
      }
      ModuleDependencies.bind(ClientContext.moduleRegistry);
      ClientAccess.eventBus.post(new ClientInitializationEvent());
      ClientContext.soundManager.reload();
      ClientContext.configurationManager = new ConfigurationManager();
      ConfigurationManager configuration = ClientContext.configurationManager;
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
      CustomItemRegistries.initialize();
      dev.dio.client.settings.RegistrySetSetting.resolveAllPendingEntries();
   });
      configuration.load();
      this.clientInitialized = true;
      DioClient.LOGGER.info("Dio client initialization completed.");
   }

   private static void requireEnvironment() {
      FabricLoader fabric = FabricLoader.getInstance();
      if (fabric.getEnvironmentType() != EnvType.CLIENT || Runtime.version().feature() < 25) {
         throw new IllegalStateException("Dio requires the Fabric client environment and Java 25 or newer.");
      }
      String minecraft = fabric.getModContainer("minecraft")
         .orElseThrow(() -> new IllegalStateException("Minecraft mod container is missing."))
         .getMetadata().getVersion().getFriendlyString();
      if (!"26.1.2".equals(minecraft)) {
         throw new IllegalStateException("Dio requires Minecraft 26.1.2; found " + minecraft);
      }
   }
}
