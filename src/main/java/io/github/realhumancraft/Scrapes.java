package io.github.realhumancraft;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.tags.ItemTags;

/** The small wounds the world gives along the way, and the marks that blows leave on blocks. */
final class Scrapes {
    /** Health points a scrape counts as, and the fall from which knees and palms are skinned. */
    private static final float SCRAPE = 0.6f, TUMBLE = 2;

    /** After the wound of a blow: what else it did. */
    static void after(LivingEntity body, DamageSource source, float damage) {
        var random = body.getRandom();
        String side = random.nextBoolean() ? "left_" : "right_";
        if (source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH)) scrape(body, side + "shin");
        // Knees and the palms that catch you.
        else if (source.is(DamageTypes.FALL) && damage >= TUMBLE) {
            scrape(body, side + "shin");
            scrape(body, side + "forearm");
        }
        // Splinters and grit fly with every blast.
        else if (source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
            for (var region : new String[] {"chest", side + "upper_arm", "head"}) scrape(body, region);
        }
    }

    private static void scrape(LivingEntity body, String region) {
        Injuries.hit(body, new Injuries.Blow(Injuries.Kind.CUT, SCRAPE * body.getMaxHealth() / 20, region, null, null));
    }

    /** A blade that hits a block, not a creature, leaves a scratch. */
    static void slash(PlayerInteractEvent.LeftClickBlock e) {
        var player = e.getEntity();
        var held = e.getItemStack();
        if (player.level().isClientSide || e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || e.getFace() == null || !(held.is(ItemTags.SWORDS) || held.is(ItemTags.AXES))) return;
        if (player.pick(player.blockInteractionRange(), 0, false) instanceof BlockHitResult hit) scratch(player, hit.getLocation(), Vec3.atLowerCornerOf(e.getFace().getNormal()));
    }

    static void arrow(ProjectileImpactEvent e) {
        if (e.getProjectile() instanceof AbstractArrow arrow && !arrow.level().isClientSide && e.getRayTraceResult() instanceof BlockHitResult hit
                && hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
            scratch(arrow, hit.getLocation(), Vec3.atLowerCornerOf(hit.getDirection().getNormal()));
        }
    }

    private static void scratch(net.minecraft.world.entity.Entity by, Vec3 at, Vec3 out) {
        Splash.send(by, at, out, 0, Splash.SCRATCH);
    }

    private Scrapes() {}
}
