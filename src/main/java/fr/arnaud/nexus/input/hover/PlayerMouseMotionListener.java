package fr.arnaud.nexus.input.hover;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Vector3f;
import com.hypixel.hytale.math.vector.Vector3i;
import com.hypixel.hytale.server.core.entity.Entity;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.player.PlayerMouseMotionEvent;
import com.hypixel.hytale.server.core.modules.entity.EntityModule;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.arnaud.nexus.camera.PlayerCameraComponent;
import fr.arnaud.nexus.core.Nexus;
import fr.arnaud.nexus.feature.combat.HeadLockComponent;
import fr.arnaud.nexus.input.VoxelTargetResolver;
import org.checkerframework.checker.nullness.compatqual.NonNullDecl;

public final class PlayerMouseMotionListener {

    private static final long HOVER_DEBOUNCE_NANOS = 50_000_000L;

    private final VoxelTargetResolver targetResolver;
    private final java.util.concurrent.ConcurrentHashMap<Ref<EntityStore>, MotionSample> recentSamples =
        new java.util.concurrent.ConcurrentHashMap<>();

    public PlayerMouseMotionListener(@NonNullDecl VoxelTargetResolver targetResolver) {
        this.targetResolver = targetResolver;
    }

    public void onMouseMotion(@NonNullDecl PlayerMouseMotionEvent event) {
        Player player = event.getPlayer();
        World world = player.getWorld();
        if (world == null || !isNexusWorld(world)) return;

        Entity targetEntity = event.getTargetEntity();
        Vector3i targetBlock = event.getTargetBlock();
        Ref<EntityStore> ref = player.getReference();
        if (ref == null || !ref.isValid()) return;

        if (isDuplicateRecentSample(ref, targetEntity, targetBlock)) return;

        world.execute(() -> {

            if (ref == null || !ref.isValid()) return;

            Store<EntityStore> store = world.getEntityStore().getStore();
            if (store.isProcessing()) {
                world.execute(() -> applyHoverUpdate(player, world, ref, store, targetEntity, targetBlock));
                return;
            }

            applyHoverUpdate(player, world, ref, store, targetEntity, targetBlock);
        });
    }

    private boolean isDuplicateRecentSample(Ref<EntityStore> ref, Entity targetEntity, Vector3i targetBlock) {
        int entityId = targetEntity != null ? targetEntity.getNetworkId() : Integer.MIN_VALUE;
        int x = targetBlock != null ? targetBlock.getX() : Integer.MIN_VALUE;
        int y = targetBlock != null ? targetBlock.getY() : Integer.MIN_VALUE;
        int z = targetBlock != null ? targetBlock.getZ() : Integer.MIN_VALUE;
        long now = System.nanoTime();

        MotionSample previous = recentSamples.get(ref);
        if (previous != null
            && previous.entityId() == entityId
            && previous.x() == x
            && previous.y() == y
            && previous.z() == z
            && now - previous.nanoTime() < HOVER_DEBOUNCE_NANOS) {
            return true;
        }

        recentSamples.put(ref, new MotionSample(entityId, x, y, z, now));
        return false;
    }

    private static boolean isNexusWorld(World world) {
        World nexusWorld = Nexus.get().getNexusWorldLoadSystem().getNexusWorld();
        return nexusWorld != null && nexusWorld == world;
    }

    public void cleanupPlayer(Ref<EntityStore> ref) {
        recentSamples.remove(ref);
    }

    private record MotionSample(int entityId, int x, int y, int z, long nanoTime) {
    }

    private void applyHoverUpdate(
        Player player, World world,
        Ref<EntityStore> ref, Store<EntityStore> store,
        Entity targetEntity, Vector3i targetBlock
    ) {
        if (!ref.isValid()) return;

        PlayerHoverStateComponent hoverState = store.getComponent(ref, PlayerHoverStateComponent.getComponentType());
        if (hoverState == null) return;

        PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
        if (playerRef == null) return;

        if (targetEntity != null) {
            handleEntityTarget(targetEntity, hoverState, playerRef, ref, store);
        } else if (targetBlock != null) {
            TransformComponent transform = store.getComponent(ref, EntityModule.get().getTransformComponentType());
            PlayerCameraComponent cam = store.getComponent(ref, PlayerCameraComponent.getComponentType());
            if (transform == null) return;
            float camDistance = cam != null ? cam.getEffectiveIsoDistance() : PlayerCameraComponent.ISO_DISTANCE;
            Vector3i resolved = targetResolver.resolve(transform.getPosition(), targetBlock, camDistance, world);
            if (resolved != null) handleBlockTarget(resolved, hoverState, playerRef);
        } else {
            hoverState.clear();
            unlockHead(ref, store);
        }

        store.putComponent(ref, PlayerHoverStateComponent.getComponentType(), hoverState);
    }

    private void handleEntityTarget(
        Entity targetEntity,
        PlayerHoverStateComponent hoverState,
        PlayerRef playerRef,
        Ref<EntityStore> ref,
        Store<EntityStore> store
    ) {

        int entityId = targetEntity.getNetworkId();

        HeadLockComponent lock = store.getComponent(ref, HeadLockComponent.getComponentType());
        if (lock != null && lock.getLockedEntityNetworkId() != entityId) {
            lockHeadOnEntity(targetEntity, ref, store, lock);
        } else if (lock != null && !lock.isActive()) {
            lockHeadOnEntity(targetEntity, ref, store, lock);
        }

        if (hoverState.isHighlightingEntity(entityId)) return;
        //HoverHighlightDispatcher.highlightEntity(targetEntity, playerRef, ref, store);
        hoverState.recordEntity(entityId);
    }

    private static void lockHeadOnEntity(Entity target, Ref<EntityStore> ref,
                                         Store<EntityStore> store, HeadLockComponent lock) {
        lock.lockOnEntity(new Vector3f(Float.NaN, Float.NaN, Float.NaN), 3f, target.getNetworkId());
        store.putComponent(ref, HeadLockComponent.getComponentType(), lock);
    }

    private static void unlockHead(Ref<EntityStore> ref, Store<EntityStore> store) {
        HeadLockComponent lock = store.getComponent(ref, HeadLockComponent.getComponentType());
        if (lock != null && lock.isActive()) {
            lock.unlock();
            store.putComponent(ref, HeadLockComponent.getComponentType(), lock);
        }
    }

    private void handleBlockTarget(
        @NonNullDecl Vector3i block,
        @NonNullDecl PlayerHoverStateComponent hoverState,
        @NonNullDecl PlayerRef playerRef
    ) {
        if (hoverState.isHighlightingBlock(block)) return;

        //HoverHighlightDispatcher.highlightBlock(block, playerRef);
        hoverState.recordBlock(block);
    }
}
