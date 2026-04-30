package fr.arnaud.nexus.spawner;

import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.math.vector.Vector3f;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.RespawnSystems;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.arnaud.nexus.camera.CameraPacketBuilder;
import fr.arnaud.nexus.component.RunSessionComponent;
import fr.arnaud.nexus.core.Nexus;
import fr.arnaud.nexus.level.LevelConfig;
import fr.arnaud.nexus.level.LevelProgressComponent;

public final class PlayerRespawnSystem extends RespawnSystems.OnRespawnSystem {

    @Override
    public Query<EntityStore> getQuery() {
        return Player.getComponentType();
    }

    @Override
    public void onComponentAdded(Ref<EntityStore> ref, DeathComponent component, Store<EntityStore> store, CommandBuffer<EntityStore> commandBuffer) {
        if (!isNexusWorld(store)) return;

        RunSessionComponent session = store.getComponent(ref, RunSessionComponent.getComponentType());
        if (session == null) return;

        session.incrementDeathCount();
        session.setEssenceDustSnapshot(
            Nexus.get().getPlayerStatsManager().getEssenceDust(ref, store)
        );

        commandBuffer.putComponent(ref, RunSessionComponent.getComponentType(), session);
    }

    @Override
    public void onComponentRemoved(Ref<EntityStore> ref, DeathComponent component,
                                   Store<EntityStore> store, CommandBuffer<EntityStore> commandBuffer) {
        if (!isNexusWorld(store)) return;

        commandBuffer.run(s -> {
            if (!isNexusWorld(s)) return;

            RunSessionComponent session = s.getComponent(ref, RunSessionComponent.getComponentType());
            if (session == null) return;

            LevelProgressComponent progress = s.getComponent(ref, LevelProgressComponent.getComponentType());
            Vector3d respawnPos = resolveRespawnPosition(progress);

            s.addComponent(ref, Teleport.getComponentType(),
                Teleport.createForPlayer(new Transform(respawnPos, new Vector3f(0f, CameraPacketBuilder.ISO_YAW_RAD, 0f))));

            Nexus.get().getPlayerStatsManager().setEssenceDust(ref, s, session.getEssenceDustSnapshot());
        });
    }


    private boolean isNexusWorld(Store<EntityStore> store) {
        if (store == null || store.getExternalData() == null || store.getExternalData().getWorld() == null) {
            return false;
        }
        return store.getExternalData().getWorld().getName().toLowerCase().contains("nexus");
    }

    private Vector3d resolveRespawnPosition(LevelProgressComponent progress) {
        if (progress != null && progress.hasCheckpoint()) {
            return new Vector3d(progress.checkpointX, progress.checkpointY, progress.checkpointZ);
        }

        LevelConfig config = Nexus.get().getLevelManager().getCurrentConfig();
        if (config != null) {
            LevelConfig.Position spawn = config.getSpawnPoint();
            return new Vector3d(spawn.getX(), spawn.getY(), spawn.getZ());
        }

        return new Vector3d(0.5, 80.0, 0.5);
    }


}
