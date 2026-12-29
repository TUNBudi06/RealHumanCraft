package io.github.realhumancraft.mixin;

import io.github.realhumancraft.Health;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Everywhere Minecraft asks how hurt someone is, to decide something: feeding, witches, bars, tails, falls, play-dead.
 * Their own health points are always full, so the body answers. MobEffect stands for regeneration.
 */
@Mixin(targets = "net.minecraft.world.effect.RegenerationMobEffect", value = {AbstractHorse.class, Llama.class, Camel.class, Wolf.class, Cat.class,
        Witch.class, Shulker.class, Axolotl.class, Mob.class, Creeper.class, Player.class, Raid.class, FoodData.class, IronGolem.class,
        WitherBoss.class, EndDragonFight.class})
public abstract class HealthReadMixin {
    @Redirect(method = {"handleEating", "canParent", "mobInteract", "getTailAngle", "getAmbientSound", "aiStep", "performRangedAttack", "hurt",
            "getMaxFallDistance", "attack", "tick", "applyEffectTick", "getHealthOfLivingRaiders", "removeFromRaid", "addWaveMob", "isHurt", "getCrackiness", "customServerAiStep", "isPowered",
            "updateDragon"}, at = @At(value = "INVOKE", target = "getHealth()F"))
    private float rhc$condition(@Coerce LivingEntity body) {
        return Health.number(body);
    }
}
