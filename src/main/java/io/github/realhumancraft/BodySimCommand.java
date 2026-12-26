package io.github.realhumancraft;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import java.nio.ByteBuffer;
import java.util.Locale;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;

/** /bodysim status | bench | engine rust | engine java | ragdoll &lt;mob&gt;. The client adds /bodysim gpu. */
final class BodySimCommand {
    static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext context) {
        dispatcher.register(literal("bodysim").requires(s -> s.hasPermission(2))
                .then(literal("status").executes(c -> status(c.getSource())))
                .then(literal("bench").executes(c -> bench(c.getSource())))
                .then(literal("ragdoll").then(argument("mob", ResourceArgument.resource(context, Registries.ENTITY_TYPE))
                        .suggests(SuggestionProviders.SUMMONABLE_ENTITIES)
                        .executes(c -> ragdoll(c.getSource(), ResourceArgument.getSummonableEntityType(c, "mob").value()))))
                .then(literal("engine")
                        .then(literal("rust").executes(c -> engine(c.getSource(), true)))
                        .then(literal("java").executes(c -> engine(c.getSource(), false)))));
    }

    private static int status(CommandSourceStack source) {
        say(source, "status.engine", engineName(), NativeEngine.PLATFORM);
        if (!Engine.error().isEmpty()) say(source, "status.error", Engine.error());
        say(source, "status.batch", BodyBatch.SERVER.count(), num(BodyBatch.SERVER.micros()));
        say(source, "status.tick", num(source.getServer().getAverageTickTimeNanos() / 1e6));
        var body = source.getEntity() == null ? null : BodyBatch.SERVER.read(source.getEntity());
        if (body != null) say(source, "panel.body", num(body.mass()), num(body.speed()), num(body.momentum()));
        return BodyBatch.SERVER.count();
    }

    /** Puts a creature three blocks ahead and kills it with an ordinary blow from the player. */
    private static int ragdoll(CommandSourceStack source, EntityType<?> type) {
        var level = source.getLevel();
        Vec3 at = source.getPosition().add(Vec3.directionFromRotation(0, source.getRotation().y).scale(3));
        if (!(type.create(level) instanceof LivingEntity victim)) {
            source.sendFailure(Component.translatable("realhumancraft.ragdoll.notAlive"));
            return 0;
        }
        victim.moveTo(at.x, at.y, at.z, source.getRotation().y + 180, 0);
        if (victim instanceof Mob mob) mob.finalizeSpawn(level, level.getCurrentDifficultyAt(victim.blockPosition()), MobSpawnType.COMMAND, null);
        level.addFreshEntityWithPassengers(victim);
        if (victim instanceof EnderDragon) {
            // It ignores blows while it can still fly off to die somewhere else.
            victim.setHealth(0);
            return 1;
        }
        victim.setHealth(1);
        var player = source.getPlayer();
        victim.hurt(player == null ? level.damageSources().generic() : level.damageSources().playerAttack(player), 8);
        if (victim.isAlive()) victim.kill();
        return 1;
    }

    private static int engine(CommandSourceStack source, boolean rust) {
        if (!Engine.select(rust)) {
            source.sendFailure(Component.translatable("realhumancraft.status.error", Engine.error()));
            return 0;
        }
        say(source, "status.engine", engineName(), NativeEngine.PLATFORM);
        return 1;
    }

    private static int bench(CommandSourceStack source) {
        boolean wasRust = Engine.isRust();
        for (int bodies : new int[] {1, 100, 10_000}) {
            ByteBuffer in = Engine.buffer(bodies * Engine.INPUT), out = Engine.buffer(bodies * Engine.OUTPUT);
            for (int i = 0; i < bodies * Engine.INPUT; i++) in.putFloat(i * 4, 0.5f + i % 7);
            String java = num(time(false, in, out, bodies));
            String rust = wasRust ? num(time(true, in, out, bodies)) : "-";
            say(source, "bench", bodies, rust, java);
        }
        Engine.select(wasRust);
        return 1;
    }

    /** Average microseconds per batch, after a warm-up. */
    private static double time(boolean rust, ByteBuffer in, ByteBuffer out, int bodies) {
        Engine.select(rust);
        int runs = Math.max(20, 200_000 / bodies);
        for (int i = 0; i < runs; i++) Engine.step(in, out, bodies);
        long start = System.nanoTime();
        for (int i = 0; i < runs; i++) Engine.step(in, out, bodies);
        return (System.nanoTime() - start) / 1000.0 / runs;
    }

    static Component engineName() {
        return Component.translatable("realhumancraft.engine." + (Engine.isRust() ? "rust" : "java"));
    }

    static String num(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static void say(CommandSourceStack source, String key, Object... args) {
        Component text = Component.translatable("realhumancraft." + key, args);
        source.sendSuccess(() -> text, false);
    }

    private BodySimCommand() {}
}
