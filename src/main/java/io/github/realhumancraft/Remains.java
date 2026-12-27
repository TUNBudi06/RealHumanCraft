package io.github.realhumancraft;

import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;

/** A part of a player, who goes on without it. Other creatures leave a copy of themselves, but there is only one of each player. */
final class Remains extends Mob {
    private static final EntityDataAccessor<CompoundTag> OWNER = SynchedEntityData.defineId(Remains.class, EntityDataSerializers.COMPOUND_TAG);
    private GameProfile owner;

    Remains(EntityType<? extends Remains> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, new CompoundTag());
    }

    void setOwner(GameProfile profile) {
        ResolvableProfile.CODEC.encodeStart(NbtOps.INSTANCE, new ResolvableProfile(profile)).ifSuccess(t -> entityData.set(OWNER, (CompoundTag) t));
    }

    /** Whose part this is, with the skin; null if nobody knows. */
    GameProfile owner() {
        if (owner == null) ResolvableProfile.CODEC.parse(NbtOps.INSTANCE, entityData.get(OWNER)).ifSuccess(p -> owner = p.gameProfile());
        return owner;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (OWNER.equals(key)) owner = null;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Owner", entityData.get(OWNER));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(OWNER, tag.getCompound("Owner"));
    }
}
