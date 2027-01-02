package io.github.realhumancraft;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;

/**
 * A longer day: by default the day lasts an hour and the night half an hour of real time, where the game's are ten
 * minutes each. The game moves the clock on one tick each tick; after it, the clock is set back so that it moves on
 * only its share. What counts game hours, such as a villager's needs, asks {@link #rate} how far a tick goes.
 */
final class Clock {
    /** Game ticks of day and of night. */
    private static final int HALF = 12000;
    private static double carried;

    /** How much of a game tick one tick is now: 1 as in the game, less for a longer day or night. */
    static double rate(ServerLevel level) {
        if (!level.dimensionType().hasFixedTime() && level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) {
            boolean day = level.getDayTime() % 24000 < HALF;
            double minutes = day ? ServerConfig.DAY_MINUTES.get() : ServerConfig.NIGHT_MINUTES.get();
            return Math.min(1, HALF / (minutes * 60 * 20));
        }
        return 1;
    }

    /** After the game has moved the clock on by one: only {@link #rate} of it stays. Once a tick, for the overworld. */
    static void tick(ServerLevel level) {
        double rate = rate(level);
        if (rate >= 1 || level.getServer().isPaused()) return;
        carried += rate;
        long whole = (long) carried;
        carried -= whole;
        // Every level shares the overworld's clock.
        level.setDayTime(level.getDayTime() - 1 + whole);
    }

    private Clock() {}
}
