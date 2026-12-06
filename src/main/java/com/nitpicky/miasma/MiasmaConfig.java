package com.nitpicky.miasma;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config (world/serverconfig/miasma-server.toml). Defaults come from the cave miasma preview. */
public final class MiasmaConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue SPREAD, DAY_CREEP, DAY_RETREAT, HARD_SPREAD, TIDE_RANGE, NIGHT_PUSH, MIASMA_DPS,
            CLEAR_SPEED, TANK, PUSH_DRAIN, MAX_R, MIN_R, SHRINK_AT, GRACE, GRACE_DMG, CARRY_SPEED, RESPAWN_FUEL, CREEP,
            SHRINE_R, SHRINE_REFUEL, SPAWN_RATE, DEPTH_K, TIME_K, SPAWN_MIN_DENSITY, LIGHT_TOL, NIGHT_SPAWN;
    public static final ModConfigSpec.IntValue MAX_MOBS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("miasma");
        SPREAD = b.comment("Night spread speed (blocks/s at full strength)").defineInRange("spread", 1.2, 0, 10);
        DAY_CREEP = b.comment("Share of the night speed at which ground you burned clear refills during the day").defineInRange("dayCreep", 0.1, 0, 1);
        DAY_RETREAT = b.comment("Blocks per minute the edge pulls back while breathing out").defineInRange("dayRetreat", 4.0, 0, 60);
        HARD_SPREAD = b.comment("Night spread multiplier at the heart of the hard season").defineInRange("hardSpread", 1.5, 1, 5);
        TIDE_RANGE = b.comment("How much deeper (in depth units) the miasma sits on the longest day than on the shortest").defineInRange("tideRange", 20.0, 0, 100);
        NIGHT_PUSH = b.comment("How far past the day's tide line a night can spread (times the hard multiplier)").defineInRange("nightPush", 8.0, 0, 100);
        MIASMA_DPS = b.comment("Health per second inside thick miasma").defineInRange("damagePerSecond", 2.0, 0, 40);
        CLEAR_SPEED = b.comment("How fast light burns miasma away (density/s)").defineInRange("clearSpeed", 2.5, 0, 50);
        CREEP = b.comment("Seconds until burned-clear ground is fully open to the miasma again").defineInRange("creepBackSeconds", 20.0, 1, 600);
        b.pop().push("lantern");
        TANK = b.comment("Seconds a full lantern lasts away from a lit shrine").defineInRange("tankSeconds", 240.0, 10, 6000);
        PUSH_DRAIN = b.comment("Extra drain while burning back miasma").defineInRange("pushDrain", 1.0, 0, 20);
        MAX_R = b.defineInRange("maxRadius", 6.0, 1, 32);
        MIN_R = b.defineInRange("minRadius", 2.5, 0.5, 32);
        SHRINK_AT = b.comment("Light starts shrinking below this fuel %").defineInRange("shrinkAt", 40.0, 0, 100);
        GRACE = b.comment("Seconds of ember after the fuel runs out").defineInRange("graceSeconds", 6.0, 0, 60);
        GRACE_DMG = b.comment("Share of the miasma damage taken during the ember").defineInRange("graceDamage", 0.35, 0, 1);
        CARRY_SPEED = b.comment("Movement speed multiplier while carrying the lantern").defineInRange("carrySpeed", 0.9, 0.1, 1);
        RESPAWN_FUEL = b.comment("Fuel % after dying while carrying").defineInRange("respawnFuel", 50.0, 0, 100);
        b.pop().push("shrines");
        SHRINE_R = b.comment("Radius a lit shrine keeps clear").defineInRange("radius", 7.0, 1, 64);
        SHRINE_REFUEL = b.comment("Refuel % per second for a lantern set down inside a lit shrine").defineInRange("refuelPerSecond", 15.0, 0, 100);
        b.pop().push("spawns");
        SPAWN_RATE = b.comment("Base miasma spawns per second near a player").defineInRange("rate", 0.12, 0, 10);
        DEPTH_K = b.comment("Extra rate in the outermost ring (x)").defineInRange("depthScaling", 1.5, 0, 10);
        TIME_K = b.comment("Extra rate per minute away from a lit shrine (x)").defineInRange("timeScaling", 0.5, 0, 10);
        NIGHT_SPAWN = b.comment("Spawn multiplier while breathing in (day is x0.5)").defineInRange("nightMultiplier", 2.0, 0, 10);
        SPAWN_MIN_DENSITY = b.comment("Mobs only spawn where the miasma is at least this thick").defineInRange("minDensity", 0.6, 0, 1);
        MAX_MOBS = b.comment("Max miasma mobs around one player").defineInRange("maxMobs", 8, 0, 64);
        LIGHT_TOL = b.comment("Seconds a miasma mob survives inside lantern or shrine light (big ones twice that)").defineInRange("lightTolerance", 1.5, 0, 60);
        b.pop();
        SPEC = b.build();
    }

    private MiasmaConfig() {}
}
