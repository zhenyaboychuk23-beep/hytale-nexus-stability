package fr.arnaud.nexus.core;

import com.hypixel.hytale.builtin.instances.InstancesPlugin;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.math.vector.Vector3f;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.arnaud.nexus.ability.ActiveCoreComponent;
import fr.arnaud.nexus.camera.CameraPacketBuilder;
import fr.arnaud.nexus.camera.PlayerCameraComponent;
import fr.arnaud.nexus.camera.PlayerOcclusionComponent;
import fr.arnaud.nexus.component.RunSessionComponent;
import fr.arnaud.nexus.feature.combat.HeadLockComponent;
import fr.arnaud.nexus.feature.combat.PlayerBodyStateComponent;
import fr.arnaud.nexus.feature.combat.strike.StrikeComponent;
import fr.arnaud.nexus.feature.movement.PlayerDashComponent;
import fr.arnaud.nexus.input.PlayerCursorTargetComponent;
import fr.arnaud.nexus.input.hover.PlayerHoverStateComponent;
import fr.arnaud.nexus.level.NexusWorldLoadSystem;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class PlayerSessionListener {

    private PlayerSessionListener() {
    }

    public static void onPlayerReady(@NonNullDecl PlayerReadyEvent event) {
        var ref = event.getPlayerRef();
        var store = ref.getStore();
        World currentWorld = store.getExternalData().getWorld();
        if (currentWorld == null) return;

        if (isNexusWorld(currentWorld)) {
            if (store.getComponent(ref, PlayerCameraComponent.getComponentType()) == null) {
                bootstrapComponents(ref, store);
            }
            startNexusUi(ref, store);
            return;
        }

        NexusWorldLoadSystem levelSystem = Nexus.get().getNexusWorldLoadSystem();
        CompletableFuture<World> pending = levelSystem.getPendingNexusWorld();

        if (pending == null) return;
        if (pending.isDone() && pending.join() == null) return;

        UUIDComponent uuidComponent = store.getComponent(ref, UUIDComponent.getComponentType());
        if (uuidComponent == null) return;
        UUID playerUuid = uuidComponent.getUuid();

        TransformComponent transform = store.getComponent(ref, TransformComponent.getComponentType());
        Transform returnLocation = transform != null
            ? new Transform(transform.getPosition().clone(), transform.getRotation().clone())
            : new Transform(new Vector3d(0.5, 80.0, 0.5), new Vector3f(0f, CameraPacketBuilder.ISO_YAW_RAD, 0f));

        pending.thenAccept(nexusWorld -> {
            if (nexusWorld == null) return;
            nexusWorld.execute(() -> {
                EntityStore entityStore = nexusWorld.getEntityStore();
                Store<EntityStore> nexusStore = entityStore.getStore();
                Ref<EntityStore> nexusRef = entityStore.getRefFromUUID(playerUuid);
                if (nexusRef == null || !nexusRef.isValid()) return;

                if (nexusStore.getComponent(nexusRef, PlayerCameraComponent.getComponentType()) == null) {
                    bootstrapComponents(nexusRef, nexusStore);
                }
                startNexusUi(nexusRef, nexusStore);
            });
        });

        currentWorld.execute(() -> {
            InstancesPlugin.teleportPlayerToLoadingInstance(ref, store, pending, returnLocation);
        });
    }

    private static boolean isNexusWorld(@NonNullDecl World world) {
        return world.getName().toLowerCase().contains("nexus");
    }

    private static void startNexusUi(@NonNullDecl Ref<EntityStore> ref,
                                     @NonNullDecl Store<EntityStore> store) {
        Player player = store.getComponent(ref, Player.getComponentType());
        if (player == null) return;

        Nexus nexus = Nexus.get();
        nexus.getNexusHudSystem().onPlayerReady(player, () -> {
            nexus.getWaveBarSystem().onPlayerReady(player);
            nexus.getTutorialManager().onPlayerReady(player);
        });
    }

    private static void bootstrapComponents(@NonNullDecl Ref<EntityStore> ref,
                                            @NonNullDecl Store<EntityStore> store) {
        store.putComponent(ref, HeadLockComponent.getComponentType(), new HeadLockComponent());
        store.putComponent(ref, PlayerCameraComponent.getComponentType(), new PlayerCameraComponent());
        store.putComponent(ref, PlayerBodyStateComponent.getComponentType(), new PlayerBodyStateComponent());
        store.putComponent(ref, PlayerDashComponent.getComponentType(), new PlayerDashComponent());
        store.putComponent(ref, PlayerCursorTargetComponent.getComponentType(), new PlayerCursorTargetComponent());
        store.putComponent(ref, StrikeComponent.getComponentType(), new StrikeComponent());
        store.putComponent(ref, PlayerOcclusionComponent.getComponentType(), new PlayerOcclusionComponent());
        store.putComponent(ref, PlayerHoverStateComponent.getComponentType(), new PlayerHoverStateComponent());

        if (store.getComponent(ref, RunSessionComponent.getComponentType()) == null) {
            store.putComponent(ref, RunSessionComponent.getComponentType(), new RunSessionComponent());
        }

        if (store.getComponent(ref, ActiveCoreComponent.getComponentType()) == null) {
            store.putComponent(ref, ActiveCoreComponent.getComponentType(), new ActiveCoreComponent());
        }

        if (store.getComponent(ref, InventoryComponent.Storage.getComponentType()) == null) {
            store.putComponent(ref, InventoryComponent.Storage.getComponentType(),
                new InventoryComponent.Storage(InventoryComponent.DEFAULT_STORAGE_CAPACITY));
        }
    }
}
