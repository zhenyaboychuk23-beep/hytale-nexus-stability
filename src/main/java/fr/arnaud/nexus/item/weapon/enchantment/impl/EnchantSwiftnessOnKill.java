package fr.arnaud.nexus.item.weapon.enchantment.impl;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.arnaud.nexus.core.Nexus;
import fr.arnaud.nexus.feature.ressource.PlayerStatsManager;
import fr.arnaud.nexus.item.weapon.enchantment.EnchantmentDefinition;
import fr.arnaud.nexus.item.weapon.enchantment.EnchantmentRegistry;
import fr.arnaud.nexus.item.weapon.enchantment.EnchantmentStatDefinition;
import fr.arnaud.nexus.item.weapon.enchantment.event.EnchantEffectHandler;
import fr.arnaud.nexus.item.weapon.enchantment.event.NexusEnchantEvent;

import java.util.Map;
import java.util.concurrent.*;

public final class EnchantSwiftnessOnKill implements EnchantEffectHandler {

    public static final EnchantSwiftnessOnKill INSTANCE = new EnchantSwiftnessOnKill();
    private static final String ENCHANT_ID = "Enchant_SwiftnessOnKill";

    private final Map<Ref<EntityStore>, ScheduledFuture<?>> pendingRemovals = new ConcurrentHashMap<>();
    private final Map<Ref<EntityStore>, Float> activeBonuses = new ConcurrentHashMap<>();
    private static volatile ScheduledExecutorService scheduler = createScheduler();

    private EnchantSwiftnessOnKill() {
    }

    private static ScheduledExecutorService createScheduler() {
        return Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "nexus-swiftness-on-kill");
            thread.setDaemon(true);
            return thread;
        });
    }

    private static ScheduledExecutorService scheduler() {
        ScheduledExecutorService current = scheduler;
        if (current == null || current.isShutdown() || current.isTerminated()) {
            synchronized (EnchantSwiftnessOnKill.class) {
                current = scheduler;
                if (current == null || current.isShutdown() || current.isTerminated()) {
                    scheduler = current = createScheduler();
                }
            }
        }
        return current;
    }

    @Override
    public void onKill(NexusEnchantEvent event, int enchantLevel) {
        EnchantmentDefinition def = EnchantmentRegistry.get().getDefinition(ENCHANT_ID);
        if (def == null) return;

        EnchantmentStatDefinition speedStat = def.getStat("PredatorSpeedBonus");
        EnchantmentStatDefinition durationStat = def.getStat("PredatorDuration");
        if (speedStat == null || durationStat == null) return;

        float speedBonus = (float) speedStat.getValue(enchantLevel);
        float duration = (float) durationStat.getValue(enchantLevel);

        PlayerStatsManager psm = Nexus.get().getPlayerStatsManager();
        if (!psm.isReady()) return;

        Ref<EntityStore> attackerRef = event.attacker();
        Store<EntityStore> store = event.store();

        ScheduledFuture<?> existing = pendingRemovals.remove(attackerRef);
        if (existing != null) existing.cancel(false);

        psm.setTemporaryMovementSpeedBonus(attackerRef, store, speedBonus);
        activeBonuses.put(attackerRef, speedBonus);

        ScheduledFuture<?> future = scheduler().schedule(() -> {
                if (store.getExternalData() == null || store.getExternalData().getWorld() == null) return;
                store.getExternalData().getWorld().execute(() -> {
                    if (!attackerRef.isValid()) return;
                    Float bonus = activeBonuses.remove(attackerRef);
                    pendingRemovals.remove(attackerRef);
                    if (bonus == null || bonus == 0f) return;
                    psm.clearTemporaryMovementSpeedBonus(attackerRef, store);
                });
            },
            (long) (duration * 1000), TimeUnit.MILLISECONDS
        );

        pendingRemovals.put(attackerRef, future);
    }

    public void cleanupPlayer(Ref<EntityStore> ref, Store<EntityStore> store) {
        ScheduledFuture<?> pending = pendingRemovals.remove(ref);
        if (pending != null) pending.cancel(false);
        activeBonuses.remove(ref);

        PlayerStatsManager psm = Nexus.get() != null ? Nexus.get().getPlayerStatsManager() : null;
        if (psm != null && psm.isReady()) {
            psm.clearTemporaryMovementSpeedBonus(ref, store);
        }
    }

    public void shutdownScheduler() {
        for (ScheduledFuture<?> pending : pendingRemovals.values()) {
            pending.cancel(false);
        }
        pendingRemovals.clear();
        activeBonuses.clear();

        ScheduledExecutorService current = scheduler;
        if (current != null) current.shutdownNow();
    }
}
