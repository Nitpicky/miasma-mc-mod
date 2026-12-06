package com.nitpicky.miasma.miasma;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.nitpicky.miasma.MiasmaConfig;
import com.nitpicky.miasma.MiasmaMod;
import com.nitpicky.miasma.ModReg;
import com.nitpicky.miasma.block.LanternBlock;
import com.nitpicky.miasma.block.LanternBlockEntity;
import com.nitpicky.miasma.block.ShrineBlock;
import com.nitpicky.miasma.net.CarryPayload;
import com.nitpicky.miasma.net.SyncPayload;
import com.nitpicky.miasma.world.RingBiomeSource;
import com.nitpicky.miasma.world.RingLayout;
import com.nitpicky.miasma.world.ShrineFeature;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server side of the miasma loop. Only runs when the overworld uses the underground world type. */
public final class MiasmaServer {
    public static final String MOB_TAG = "miasma_spawn", BIG_TAG = "miasma_big";
    private static final ResourceLocation CARRY_SLOW = ResourceLocation.fromNamespaceAndPath(MiasmaMod.MODID, "carrying_lantern");
    private static final int GRID = 33; // client snapshot size in cells (about 64 blocks across)

    private static boolean active;
    private static ServerLevel overworld;
    private static MiasmaWorldData data;
    private static int tick;
    private static final Map<BlockPos, LanternBlockEntity> LANTERNS = new HashMap<>();
    private static final Map<UUID, PState> PLAYERS = new HashMap<>();

    private static final class PState {
        BlockPos light;
        float dmg;
        float away;
    }

    private record Light(double x, double y, double z, double r) {}

    private MiasmaServer() {}

    public static void init(IEventBus bus) {
        bus.addListener(MiasmaServer::started);
        bus.addListener(MiasmaServer::stopped);
        bus.addListener(MiasmaServer::serverTick);
        bus.addListener(MiasmaServer::createSpawn);
        bus.addListener(MiasmaServer::breakSpeed);
        bus.addListener(MiasmaServer::rightClickBlock);
        bus.addListener(MiasmaServer::rightClickItem);
        bus.addListener(MiasmaServer::leftClickBlock);
        bus.addListener(MiasmaServer::attack);
        bus.addListener(MiasmaServer::onClone);
        bus.addListener(MiasmaServer::logout);
        bus.addListener(MiasmaServer::startTracking);
    }

    public static boolean active() {
        return active;
    }

    public static MiasmaWorldData data() {
        return data;
    }

    private static boolean isUnderground(ServerLevel level) {
        return level.getChunkSource().getGenerator().getBiomeSource() instanceof RingBiomeSource;
    }

    // ---------------------------------------------------------------- lifecycle
    private static void started(ServerStartedEvent e) {
        overworld = e.getServer().overworld();
        active = isUnderground(overworld);
        data = overworld.getDataStorage().computeIfAbsent(MiasmaWorldData.factory(), MiasmaWorldData.NAME);
        if (active && Boolean.getBoolean("miasma.smoke")) SmokeTest.run(e.getServer(), overworld);
    }

    private static void stopped(ServerStoppedEvent e) {
        active = false;
        overworld = null;
        data = null;
        LANTERNS.clear();
        PLAYERS.clear();
    }

    /** First spawn of a new underground world: put the player in the hub chamber with a lit shrine and a full lantern. */
    private static void createSpawn(LevelEvent.CreateSpawnPosition e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !isUnderground(level)) return;
        ServerLevelData settings = e.getSettings();
        int floor = 57;
        for (int y = 50; y < 90; y++) {
            if (!level.getBlockState(new BlockPos(0, y - 1, 0)).isAir() && level.getBlockState(new BlockPos(0, y, 0)).isAir()
                    && level.getBlockState(new BlockPos(0, y + 1, 0)).isAir()) { floor = y; break; }
        }
        BlockPos spawn = new BlockPos(0, floor, 0);
        settings.setSpawn(spawn, 0f);
        level.getWorldBorder().setCenter(0, 0);
        level.getWorldBorder().setSize(RingLayout.R * 2);
        BlockPos shrine = ShrineFeature.build(level, 6, 0, floor - 1);
        level.setBlock(shrine, ModReg.SHRINE.get().defaultBlockState().setValue(ShrineBlock.LIT, true), 3);
        MiasmaWorldData d = level.getDataStorage().computeIfAbsent(MiasmaWorldData.factory(), MiasmaWorldData.NAME);
        d.lit.put(0, shrine.asLong());
        d.setDirty();
        BlockPos lantern = new BlockPos(-3, floor, 0);
        level.setBlock(lantern, LanternBlock.lit(true), 3);
        if (level.getBlockEntity(lantern) instanceof LanternBlockEntity be) {
            be.fuel = 100;
            be.setChanged();
        }
        e.setCanceled(true);
    }

    public static void trackLantern(LanternBlockEntity be, boolean add) {
        if (add) LANTERNS.put(be.getBlockPos(), be);
        else LANTERNS.remove(be.getBlockPos(), be);
    }

    // ---------------------------------------------------------------- carrying
    public static boolean carrying(Player p) {
        return p.getData(ModReg.CARRYING.get());
    }

    public static boolean pickUp(ServerPlayer p, LanternBlockEntity be) {
        if (carrying(p) || !p.getMainHandItem().isEmpty()) {
            p.displayClientMessage(Component.literal("Empty your hand to lift the lantern."), true);
            return false;
        }
        setCarry(p, true, be.fuel, be.ember);
        p.level().playSound(null, p.blockPosition(), SoundEvents.LANTERN_BREAK, SoundSource.PLAYERS, 0.8f, 1.2f);
        return true;
    }

    public static void setCarry(ServerPlayer p, boolean carry, float fuel, float ember) {
        p.setData(ModReg.CARRYING.get(), carry);
        p.setData(ModReg.FUEL.get(), fuel);
        p.setData(ModReg.EMBER.get(), ember);
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(CARRY_SLOW);
            if (carry) speed.addTransientModifier(new AttributeModifier(CARRY_SLOW, MiasmaConfig.CARRY_SPEED.get() - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if (!carry) clearLight(p);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new CarryPayload(p.getId(), carry, fuel > 0 || ember > 0));
    }

    private static void putDown(ServerPlayer p, BlockPos pos) {
        Level level = p.level();
        if (!level.getBlockState(pos).canBeReplaced() || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
            p.displayClientMessage(Component.literal("No room to set the lantern down there."), true);
            return;
        }
        float fuel = p.getData(ModReg.FUEL.get()), ember = p.getData(ModReg.EMBER.get());
        level.setBlock(pos, LanternBlock.lit(fuel > 0 || ember > 0), 3);
        if (level.getBlockEntity(pos) instanceof LanternBlockEntity be) {
            be.fuel = fuel;
            be.ember = ember;
            be.setChanged();
        }
        level.playSound(null, pos, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS, 1f, 1f);
        setCarry(p, false, 0, 0);
    }

    // Hands full while carrying: no mining, attacking or item use. Using a block face sets the lantern down there.
    private static void rightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!carrying(e.getEntity())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getEntity() instanceof ServerPlayer sp && e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) {
            BlockPos target = e.getLevel().getBlockState(e.getPos()).canBeReplaced() ? e.getPos() : e.getPos().relative(e.getFace() == null ? Direction.UP : e.getFace());
            putDown(sp, target);
        }
    }

    private static void rightClickItem(PlayerInteractEvent.RightClickItem e) {
        if (carrying(e.getEntity())) e.setCanceled(true);
    }

    private static void leftClickBlock(PlayerInteractEvent.LeftClickBlock e) {
        if (carrying(e.getEntity())) e.setCanceled(true);
    }

    private static void attack(AttackEntityEvent e) {
        if (carrying(e.getEntity())) e.setCanceled(true);
    }

    /** Tier rock can't be broken at all without the right pickaxe. */
    private static void breakSpeed(PlayerEvent.BreakSpeed e) {
        BlockState s = e.getState();
        if (carrying(e.getEntity())) { e.setCanceled(true); return; }
        if ((s.is(ModReg.HARDSTONE.get()) || s.is(ModReg.DEEPROCK.get()) || s.is(ModReg.ABYSSAL_ROCK.get())) && !e.getEntity().hasCorrectToolForDrops(s))
            e.setCanceled(true);
    }

    private static void onClone(PlayerEvent.Clone e) {
        if (!e.isWasDeath() || !(e.getEntity() instanceof ServerPlayer np)) return;
        if (e.getOriginal().getData(ModReg.CARRYING.get())) {
            float fuel = (float) (double) MiasmaConfig.RESPAWN_FUEL.get();
            setCarry(np, true, fuel, 0);
        }
    }

    private static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        clearLight(e.getEntity());
        PLAYERS.remove(e.getEntity().getUUID());
    }

    private static void startTracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof Player other && e.getEntity() instanceof ServerPlayer sp && carrying(other))
            PacketDistributor.sendToPlayer(sp, new CarryPayload(other.getId(), true, other.getData(ModReg.FUEL.get()) > 0));
    }

    // ---------------------------------------------------------------- shrines
    private static boolean litWithin(double x, double z, double r) {
        for (var en : data.lit.int2LongEntrySet()) {
            BlockPos p = BlockPos.of(en.getLongValue());
            if (Math.hypot(p.getX() + 0.5 - x, p.getZ() + 0.5 - z) <= r) return true;
        }
        return false;
    }

    private static void tryLight(double x, double y, double z) {
        RingLayout.Shrine s = RingLayout.INSTANCE.nearestShrine(x, z, 7);
        if (s == null || data.lit.containsKey(s.index())) return;
        BlockPos c = BlockPos.containing(x, y, z);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-5, -5, -5), c.offset(5, 5, 5))) {
            BlockState st = overworld.getBlockState(p);
            if (st.is(ModReg.SHRINE.get())) {
                overworld.setBlock(p, st.setValue(ShrineBlock.LIT, true), 3);
                data.lit.put(s.index(), p.asLong());
                data.setDirty();
                overworld.playSound(null, p, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1f, 1f);
                overworld.sendParticles(ParticleTypes.END_ROD, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 30, 0.6, 0.8, 0.6, 0.05);
                for (ServerPlayer pl : overworld.players())
                    if (pl.distanceToSqr(p.getCenter()) < 64 * 64) pl.displayClientMessage(Component.literal("The shrine wakes. The miasma draws back."), true);
                return;
            }
        }
    }

    public static void warpFrom(ServerPlayer p, BlockPos from) {
        if (data == null || data.lit.size() < 2) {
            p.displayClientMessage(Component.literal("No other lit shrine to travel to yet."), true);
            return;
        }
        List<Integer> keys = new ArrayList<>(data.lit.keySet());
        keys.sort(Integer::compare);
        int cur = -1;
        for (int i = 0; i < keys.size(); i++) if (data.lit.get((int) keys.get(i)) == from.asLong()) cur = i;
        int next = keys.get((cur + 1) % keys.size());
        BlockPos to = BlockPos.of(data.lit.get(next));
        p.teleportTo(overworld, to.getX() + 1.5, to.getY(), to.getZ() + 0.5, p.getYRot(), p.getXRot());
        overworld.playSound(null, to, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 0.8f);
        p.displayClientMessage(Component.literal("Shrine " + (keys.indexOf(next) + 1) + " of " + keys.size()), true);
    }

    // ---------------------------------------------------------------- tick
    private static void serverTick(ServerTickEvent.Post e) {
        if (!active || data == null) return;
        data.clock += data.timeScale;
        tick++;
        if (tick % 2 == 0) for (ServerPlayer p : overworld.players()) followLight(p);
        if (tick % 10 == 0) step(e.getServer());
        if (tick % 200 == 0) data.setDirty();
    }

    private static void step(MinecraftServer server) {
        double dt = 0.5;
        long now = data.clock;
        MiasmaField field = data.field;
        List<ServerPlayer> players = overworld.players();

        LongOpenHashSet activeRegions = new LongOpenHashSet(), keep = new LongOpenHashSet();
        for (ServerPlayer p : players) {
            int rx = Math.floorDiv(p.getBlockX(), MiasmaField.REGION_BLOCKS), rz = Math.floorDiv(p.getBlockZ(), MiasmaField.REGION_BLOCKS);
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++) {
                    activeRegions.add(MiasmaField.key(rx + dx, rz + dz));
                    for (int ex = -1; ex <= 1; ex++) for (int ez = -1; ez <= 1; ez++) keep.add(MiasmaField.key(rx + dx + ex, rz + dz + ez));
                }
        }
        field.step(dt * data.timeScale, now, activeRegions);

        // lit shrines hold their ground
        double shrineR = MiasmaConfig.SHRINE_R.get();
        for (var en : data.lit.int2LongEntrySet()) {
            BlockPos sp = BlockPos.of(en.getLongValue());
            for (ServerPlayer p : players)
                if (p.distanceToSqr(sp.getCenter()) < 160 * 160) { field.burn(sp.getX() + 0.5, sp.getZ() + 0.5, shrineR, 3, dt, now); break; }
        }

        // lanterns, placed and carried
        List<Light> lights = new ArrayList<>();
        for (LanternBlockEntity be : new ArrayList<>(LANTERNS.values())) {
            if (be.isRemoved() || be.getLevel() != overworld) continue;
            BlockPos bp = be.getBlockPos();
            boolean inShrine = litWithin(bp.getX() + 0.5, bp.getZ() + 0.5, shrineR);
            float[] fe = lantern(bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5, be.fuel, be.ember, inShrine, true, dt, now, lights);
            boolean wasLit = be.fuel > 0 || be.ember > 0, lit = fe[0] > 0 || fe[1] > 0;
            be.fuel = fe[0];
            be.ember = fe[1];
            be.setChanged();
            if (wasLit != lit && be.getBlockState().is(ModReg.LANTERN.get())) overworld.setBlock(bp, be.getBlockState().setValue(LanternBlock.LIT, lit), 3);
        }
        for (ServerPlayer p : players) {
            if (!carrying(p)) continue;
            float fuel = p.getData(ModReg.FUEL.get()), ember = p.getData(ModReg.EMBER.get());
            boolean inShrine = litWithin(p.getX(), p.getZ(), shrineR);
            float[] fe = lantern(p.getX(), p.getEyeY() + 0.6, p.getZ(), fuel, ember, inShrine, false, dt, now, lights);
            boolean wasLit = fuel > 0 || ember > 0, lit = fe[0] > 0 || fe[1] > 0;
            p.setData(ModReg.FUEL.get(), fe[0]);
            p.setData(ModReg.EMBER.get(), fe[1]);
            if (wasLit != lit) PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new CarryPayload(p.getId(), true, lit));
        }

        // players: damage, spawns, sync
        RandomSource rand = overworld.getRandom();
        for (ServerPlayer p : players) {
            PState st = PLAYERS.computeIfAbsent(p.getUUID(), u -> new PState());
            boolean nearShrine = litWithin(p.getX(), p.getZ(), shrineR + 3);
            st.away = nearShrine ? (float) Math.max(0, st.away - 10 * dt) : (float) (st.away + dt);
            float d = field.density(p.getX(), p.getZ(), now);
            if (!p.isCreative() && !p.isSpectator() && d > 0.2f) {
                double dps = MiasmaConfig.MIASMA_DPS.get() * Math.min(1, (d - 0.2) / 0.6);
                if (carrying(p) && p.getData(ModReg.FUEL.get()) <= 0 && p.getData(ModReg.EMBER.get()) > 0) dps *= MiasmaConfig.GRACE_DMG.get();
                st.dmg += (float) (dps * dt);
                if (st.dmg >= 1) {
                    float amount = (float) Math.floor(st.dmg);
                    st.dmg -= amount;
                    p.hurt(new DamageSource(overworld.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ModReg.MIASMA_DAMAGE)), amount);
                }
            } else st.dmg = 0;
            spawn(p, st, rand, dt, now, lights);
            sync(p, now);
        }
        lightKill(players, lights, dt);
        if (tick % 600 == 0) field.forgetFarRegions(keep);
    }

    /** One lantern step. Returns {fuel, ember}. */
    private static float[] lantern(double x, double y, double z, float fuel, float ember, boolean inShrine, boolean placed, double dt, long now, List<Light> lights) {
        MiasmaField field = data.field;
        if (fuel > 0) {
            double r = MiasmaConfig.MIN_R.get() + (MiasmaConfig.MAX_R.get() - MiasmaConfig.MIN_R.get()) * Math.min(1, fuel / MiasmaConfig.SHRINK_AT.get());
            double removed = field.burn(x, z, r, 1, dt, now);
            lights.add(new Light(x, y, z, r));
            if (!inShrine) fuel -= (float) (100 / MiasmaConfig.TANK.get() * dt + removed * MiasmaConfig.PUSH_DRAIN.get() * 0.08);
            if (fuel <= 0) {
                fuel = 0;
                ember = (float) (double) MiasmaConfig.GRACE.get();
            }
            tryLight(x, y, z);
        } else if (ember > 0) {
            field.burn(x, z, 1.6, 0.6, dt, now);
            lights.add(new Light(x, y, z, 1.6));
            ember = (float) Math.max(0, ember - dt);
            tryLight(x, y, z);
        }
        if (placed && inShrine) {
            fuel = (float) Math.min(100, fuel + MiasmaConfig.SHRINE_REFUEL.get() * dt);
            if (fuel > 0) ember = 0;
        }
        return new float[]{fuel, ember};
    }

    private static void followLight(ServerPlayer p) {
        PState st = PLAYERS.computeIfAbsent(p.getUUID(), u -> new PState());
        boolean lit = carrying(p) && (p.getData(ModReg.FUEL.get()) > 0 || p.getData(ModReg.EMBER.get()) > 0);
        BlockPos target = lit ? BlockPos.containing(p.getX(), p.getEyeY() + 0.7, p.getZ()) : null;
        if (target != null && target.equals(st.light)) return;
        clearLight(p);
        if (target == null) return;
        if (!overworld.getBlockState(target).isAir()) target = target.below();
        if (!overworld.getBlockState(target).isAir()) return;
        int lvl = p.getData(ModReg.FUEL.get()) > 0 ? 15 : 8;
        overworld.setBlock(target, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, lvl), 3);
        st.light = target;
    }

    private static void clearLight(Player p) {
        PState st = PLAYERS.get(p.getUUID());
        if (st == null || st.light == null || overworld == null) return;
        if (overworld.getBlockState(st.light).is(Blocks.LIGHT)) overworld.setBlock(st.light, Blocks.AIR.defaultBlockState(), 3);
        st.light = null;
    }

    // ---------------------------------------------------------------- mobs
    private static final EntityType<?>[][] SMALL = {
            {EntityType.ZOMBIE, EntityType.SKELETON},                       // lush
            {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER},    // dripstone
            {EntityType.ZOMBIE, EntityType.SPIDER, EntityType.CREEPER},     // glowshroom
            {EntityType.DROWNED, EntityType.ZOMBIE},                        // flooded
            {EntityType.SKELETON, EntityType.CREEPER, EntityType.SPIDER},   // geodes
            {EntityType.SPIDER, EntityType.CAVE_SPIDER, EntityType.ZOMBIE}, // rootwood
            {EntityType.HUSK, EntityType.SKELETON, EntityType.ZOMBIE_VILLAGER}, // ruins
            {EntityType.SLIME, EntityType.ZOMBIE, EntityType.SPIDER},       // bog
            {EntityType.MAGMA_CUBE, EntityType.SKELETON, EntityType.BLAZE}, // magma
            {EntityType.SKELETON, EntityType.CREEPER, EntityType.ZOMBIE},   // sculk
            {EntityType.STRAY, EntityType.ZOMBIE},                          // ice
            {EntityType.ZOMBIE}};
    private static final EntityType<?>[] BIG_BY_TIER = {EntityType.WITCH, EntityType.WITCH, EntityType.VINDICATOR, EntityType.RAVAGER, EntityType.RAVAGER};

    private static void spawn(ServerPlayer p, PState st, RandomSource rand, double dt, long now, List<Light> lights) {
        if (p.isSpectator()) return;
        RingLayout.Sample here = RingLayout.INSTANCE.sample(p.getX(), p.getZ());
        double depthFrac = Math.min(3, here.tier()) / 3.0;
        double pressure = 1 + MiasmaConfig.DEPTH_K.get() * depthFrac + MiasmaConfig.TIME_K.get() * st.away / 60.0;
        double hb = MiasmaCalendar.hardBlend(now);
        double phase = switch (MiasmaCalendar.phase(now)) {
            case NIGHT -> MiasmaConfig.NIGHT_SPAWN.get() * (1 + 0.3 * hb);
            case TWILIGHT -> 1;
            case DAY -> 0.5;
        };
        if (rand.nextDouble() > MiasmaConfig.SPAWN_RATE.get() * pressure * phase * dt) return;
        AABB box = p.getBoundingBox().inflate(32);
        if (overworld.getEntitiesOfClass(Mob.class, box, m -> m.getTags().contains(MOB_TAG)).size() >= MiasmaConfig.MAX_MOBS.get()) return;
        for (int attempt = 0; attempt < 6; attempt++) {
            double a = rand.nextDouble() * Math.PI * 2, dist = 8 + rand.nextDouble() * 14;
            double x = p.getX() + Math.cos(a) * dist, z = p.getZ() + Math.sin(a) * dist;
            if (data.field.density(x, z, now) < MiasmaConfig.SPAWN_MIN_DENSITY.get()) continue;
            boolean lit = false;
            for (Light l : lights) if (Math.hypot(l.x - x, l.z - z) < l.r + 2) lit = true;
            if (lit) continue;
            BlockPos pos = null;
            for (int y = p.getBlockY() + 6; y >= p.getBlockY() - 10; y--) {
                BlockPos c = BlockPos.containing(x, y, z);
                if (overworld.getBlockState(c).isAir() && overworld.getBlockState(c.above()).isAir()
                        && overworld.getBlockState(c.below()).isFaceSturdy(overworld, c.below(), Direction.UP)) { pos = c; break; }
            }
            if (pos == null || overworld.getBrightness(LightLayer.BLOCK, pos) > 3) continue;
            int biome = RingLayout.INSTANCE.sample(x, z).biome();
            boolean big = rand.nextDouble() < Math.min(0.5, 0.08 + 0.15 * (pressure - 1));
            EntityType<?> type;
            if (big) type = BIG_BY_TIER[Math.min(4, RingLayout.BIOME_TIER[biome])];
            else {
                EntityType<?>[] l = SMALL[biome];
                type = l[rand.nextInt(l.length)];
            }
            var ent = type.spawn(overworld, pos, MobSpawnType.EVENT);
            if (ent != null) {
                ent.addTag(MOB_TAG);
                if (big) ent.addTag(BIG_TAG);
                overworld.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 12, 0.4, 0.6, 0.4, 0.01);
            }
            return;
        }
    }

    /** Miasma mobs can't stand the light: they burn away after a moment in a lantern's or lit shrine's glow. */
    private static void lightKill(List<ServerPlayer> players, List<Light> lights, double dt) {
        Set<Mob> seen = new HashSet<>();
        double shrineR = MiasmaConfig.SHRINE_R.get();
        for (ServerPlayer p : players)
            seen.addAll(overworld.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48), m -> m.getTags().contains(MOB_TAG)));
        for (Mob m : seen) {
            double gain = 0;
            for (Light l : lights) if (m.distanceToSqr(l.x, l.y, l.z) < (l.r + 0.5) * (l.r + 0.5)) gain = 1;
            if (litWithin(m.getX(), m.getZ(), shrineR)) gain = 1.6;
            var tag = m.getPersistentData();
            float t = tag.getFloat("miasma_light");
            t = gain > 0 ? (float) (t + gain * dt) : Math.max(0, t - (float) dt);
            tag.putFloat("miasma_light", t);
            double tol = MiasmaConfig.LIGHT_TOL.get() * (m.getTags().contains(BIG_TAG) ? 2 : 1);
            if (t >= tol) {
                overworld.sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + m.getBbHeight() / 2, m.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
                overworld.playSound(null, m.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.8f, 0.7f);
                m.discard();
            }
        }
    }

    // ---------------------------------------------------------------- sync
    private static void sync(ServerPlayer p, long now) {
        int gx0 = Math.floorDiv(p.getBlockX(), MiasmaField.CELL) - GRID / 2, gz0 = Math.floorDiv(p.getBlockZ(), MiasmaField.CELL) - GRID / 2;
        PacketDistributor.sendToPlayer(p, new SyncPayload(now, data.timeScale, carrying(p), p.getData(ModReg.FUEL.get()), p.getData(ModReg.EMBER.get()),
                gx0, gz0, GRID, data.field.snapshot(gx0, gz0, GRID, now)));
    }
}
