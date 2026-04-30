package fr.arnaud.nexus.core;

import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import fr.arnaud.nexus.ability.CoreAbilityRouter;
import fr.arnaud.nexus.ability.impl.DashAbility;
import fr.arnaud.nexus.ability.impl.SwitchStrikeAbility;
import fr.arnaud.nexus.feature.combat.strike.StrikePacketInterceptor;
import fr.arnaud.nexus.feature.combat.strike.StrikeWeaponSwapInterceptor;
import fr.arnaud.nexus.feature.ressource.PlayerStatsManager;
import fr.arnaud.nexus.input.PlayerInputListener;
import fr.arnaud.nexus.input.VoxelTargetResolver;
import fr.arnaud.nexus.input.hover.PlayerMouseMotionListener;
import fr.arnaud.nexus.item.weapon.enchantment.impl.EnchantSwiftnessOnKill;
import fr.arnaud.nexus.item.weapon.generator.EnchantmentPoolService;
import fr.arnaud.nexus.item.weapon.generator.WeaponGenerator;
import fr.arnaud.nexus.item.weapon.level.WeaponUpgradeService;
import fr.arnaud.nexus.item.weapon.system.StatIndexResolver;
import fr.arnaud.nexus.item.weapon.system.WeaponAbilityGuard;
import fr.arnaud.nexus.item.weapon.system.WeaponEquipSystem;
import fr.arnaud.nexus.item.weapon.system.WeaponSwapSystem;
import fr.arnaud.nexus.level.LevelManager;
import fr.arnaud.nexus.level.NewRunService;
import fr.arnaud.nexus.level.NexusWorldLoadSystem;
import fr.arnaud.nexus.spawner.ChestManager;
import fr.arnaud.nexus.spawner.MobSpawnerManager;
import fr.arnaud.nexus.spawner.WaveBarStateProvider;
import fr.arnaud.nexus.tutorial.TutorialInterceptor;
import fr.arnaud.nexus.tutorial.TutorialManager;
import fr.arnaud.nexus.ui.NexusHudSystem;
import fr.arnaud.nexus.ui.hud.WaveBarSystem;
import fr.arnaud.nexus.ui.inventory.InventoryPacketInterceptor;
import fr.arnaud.nexus.ui.inventory.NexusInventoryPage;
import fr.arnaud.nexus.util.PacketDiagnostic;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

public final class Nexus extends JavaPlugin {

    private static Nexus instance;

    private final PacketDiagnostic packetDiagnostic = new PacketDiagnostic();
    private final InventoryPacketInterceptor inventoryPacketInterceptor = new InventoryPacketInterceptor();

    private final PlayerStatsManager playerStatsManager = new PlayerStatsManager();

    private final VoxelTargetResolver voxelTargetResolver = new VoxelTargetResolver();

    private final DashAbility dashAbility = new DashAbility();
    private final SwitchStrikeAbility switchStrikeAbility = new SwitchStrikeAbility();
    private final CoreAbilityRouter coreAbilityRouter = new CoreAbilityRouter(dashAbility);

    private final PlayerInputListener playerInputListener = new PlayerInputListener(coreAbilityRouter);
    private final PlayerMouseMotionListener playerMouseMotionListener = new PlayerMouseMotionListener(voxelTargetResolver);

    private final NexusWorldLoadSystem nexusWorldLoadSystem = new NexusWorldLoadSystem();
    private final LevelManager levelManager = new LevelManager();
    private final MobSpawnerManager mobSpawnerManager = new MobSpawnerManager(new ChestManager());

    private final WaveBarStateProvider waveBarStateProvider = new WaveBarStateProvider();

    private final EnchantmentPoolService enchantmentPoolService = new EnchantmentPoolService();
    private final StatIndexResolver statIndexResolver = new StatIndexResolver();
    private final WeaponEquipSystem weaponEquipSystem = new WeaponEquipSystem();
    private final WeaponGenerator weaponGenerator = new WeaponGenerator(enchantmentPoolService);
    private final WeaponUpgradeService weaponUpgradeService = new WeaponUpgradeService(playerStatsManager);

    private final TutorialInterceptor tutorialInterceptor = new TutorialInterceptor();
    private final TutorialManager tutorialManager = new TutorialManager();

    private final NexusHudSystem nexusHudSystem = new NexusHudSystem();
    private final WaveBarSystem waveBarSystem = new WaveBarSystem();

    private final StrikePacketInterceptor strikePacketInterceptor = new StrikePacketInterceptor(playerStatsManager);
    private final StrikeWeaponSwapInterceptor strikeWeaponSwapInterceptor = new StrikeWeaponSwapInterceptor();
    private final WeaponSwapSystem weaponSwapSystem = new WeaponSwapSystem(weaponEquipSystem);
    private final WeaponAbilityGuard weaponAbilityGuard = new WeaponAbilityGuard();

    private final NewRunService newRunService = new NewRunService();

    public Nexus(@NonNullDecl JavaPluginInit init) {
        super(init);
        instance = this;
    }

    @Override
    protected void setup() {
        new NexusInitializer(this).init();
    }

    @Override
    protected void start() {
    }

    @Override
    protected void shutdown() {
        inventoryPacketInterceptor.unregister();
        tutorialInterceptor.unregister();
        strikePacketInterceptor.unregister();
        strikeWeaponSwapInterceptor.unregister();
        weaponSwapSystem.unregister();
        weaponAbilityGuard.unregister();
        NexusInventoryPage.shutdownScheduler();
        EnchantSwiftnessOnKill.INSTANCE.shutdownScheduler();
    }

    public static Nexus get() {
        return instance;
    }

    public PacketDiagnostic getPacketDiagnostic() {
        return packetDiagnostic;
    }

    public InventoryPacketInterceptor getInventoryPacketInterceptor() {
        return inventoryPacketInterceptor;
    }

    public PlayerStatsManager getPlayerStatsManager() {
        return playerStatsManager;
    }

    public VoxelTargetResolver getVoxelTargetResolver() {
        return voxelTargetResolver;
    }

    public DashAbility getDashAbility() {
        return dashAbility;
    }

    public SwitchStrikeAbility getSwitchStrikeAbility() {
        return switchStrikeAbility;
    }

    public CoreAbilityRouter getCoreAbilityRouter() {
        return coreAbilityRouter;
    }

    public PlayerInputListener getPlayerInputListener() {
        return playerInputListener;
    }

    public PlayerMouseMotionListener getPlayerMouseMotionListener() {
        return playerMouseMotionListener;
    }

    public NexusWorldLoadSystem getNexusWorldLoadSystem() {
        return nexusWorldLoadSystem;
    }

    public LevelManager getLevelManager() {
        return levelManager;
    }

    public MobSpawnerManager getMobSpawnerManager() {
        return mobSpawnerManager;
    }

    public WaveBarStateProvider getWaveBarStateProvider() {
        return waveBarStateProvider;
    }

    public EnchantmentPoolService getEnchantmentPoolService() {
        return enchantmentPoolService;
    }

    public StatIndexResolver getStatIndexResolver() {
        return statIndexResolver;
    }

    public WeaponEquipSystem getWeaponEquipSystem() {
        return weaponEquipSystem;
    }

    public WeaponGenerator getWeaponGenerator() {
        return weaponGenerator;
    }

    public WeaponUpgradeService getWeaponUpgradeService() {
        return weaponUpgradeService;
    }

    public TutorialInterceptor getTutorialInterceptor() {
        return tutorialInterceptor;
    }

    public TutorialManager getTutorialManager() {
        return tutorialManager;
    }

    public NexusHudSystem getNexusHudSystem() {
        return nexusHudSystem;
    }

    public WaveBarSystem getWaveBarSystem() {
        return waveBarSystem;
    }

    public StrikePacketInterceptor getStrikePacketInterceptor() {
        return strikePacketInterceptor;
    }

    public StrikeWeaponSwapInterceptor getStrikeWeaponSwapInterceptor() {
        return strikeWeaponSwapInterceptor;
    }

    public WeaponSwapSystem getWeaponSwapSystem() {
        return weaponSwapSystem;
    }

    public WeaponAbilityGuard getWeaponAbilityGuard() {
        return weaponAbilityGuard;
    }

    public NewRunService getNewRunService() {
        return newRunService;
    }
}
