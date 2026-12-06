package com.nitpicky.miasma.client;

import java.util.HashMap;
import java.util.Map;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nitpicky.miasma.MiasmaMod;
import com.nitpicky.miasma.block.LanternBlock;
import com.nitpicky.miasma.miasma.MiasmaCalendar;
import com.nitpicky.miasma.miasma.MiasmaField;
import com.nitpicky.miasma.net.CarryPayload;
import com.nitpicky.miasma.net.SyncPayload;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client side: fog and drifting smoke from the synced densities, the clock and lantern HUD, the lantern drawn overhead. */
public final class ClientMiasma {
    private static SyncPayload last;
    private static int ticksSince = 9999;
    private static float fogK;
    private static final Map<Integer, Boolean> CARRIED = new HashMap<>();
    private static final Vector3f SMOKE = new Vector3f(0.16f, 0.07f, 0.24f);

    private ClientMiasma() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(ClientMiasma::layers);
        NeoForge.EVENT_BUS.addListener(ClientMiasma::tick);
        NeoForge.EVENT_BUS.addListener(ClientMiasma::fog);
        NeoForge.EVENT_BUS.addListener(ClientMiasma::fogColor);
        NeoForge.EVENT_BUS.addListener(ClientMiasma::renderPlayer);
    }

    public static void onSync(SyncPayload p) {
        last = p;
        ticksSince = 0;
    }

    public static void onCarry(CarryPayload p) {
        if (p.carrying()) CARRIED.put(p.entityId(), p.lit());
        else CARRIED.remove(p.entityId());
    }

    private static boolean live() {
        Minecraft mc = Minecraft.getInstance();
        return last != null && ticksSince < 40 && mc.level != null && mc.level.dimension() == Level.OVERWORLD;
    }

    /** Synced density at a block column, or 0 outside the synced window. */
    public static float density(double x, double z) {
        if (last == null) return 0;
        int gx = Math.floorDiv((int) Math.floor(x), MiasmaField.CELL) - last.gx0(), gz = Math.floorDiv((int) Math.floor(z), MiasmaField.CELL) - last.gz0();
        if (gx < 0 || gz < 0 || gx >= last.size() || gz >= last.size()) return 0;
        return (last.grid()[gz * last.size() + gx] & 0xff) / 255f;
    }

    private static long clock() {
        return last == null ? 0 : last.clock() + (long) ticksSince * last.timeScale();
    }

    private static void tick(ClientTickEvent.Post e) {
        ticksSince++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            CARRIED.clear();
            last = null;
        }
        if (!live() || mc.player == null || mc.isPaused()) {
            fogK += (0 - fogK) * 0.1f;
            return;
        }
        Player pl = mc.player;
        float here = density(pl.getX(), pl.getZ());
        float target = here < 0.05f ? 0 : Math.min(1, here * 1.3f);
        fogK += (target - fogK) * 0.08f;
        RandomSource r = pl.getRandom();
        for (int i = 0; i < 24; i++) {
            double x = pl.getX() + (r.nextDouble() - 0.5) * 40, z = pl.getZ() + (r.nextDouble() - 0.5) * 40;
            double y = pl.getY() - 2 + r.nextDouble() * 8;
            float d = density(x, z);
            if (d < 0.12f || r.nextFloat() > d) continue;
            if (!mc.level.getBlockState(BlockPos.containing(x, y, z)).isAir()) continue;
            mc.level.addParticle(new DustParticleOptions(SMOKE, 2.5f + d * 1.5f), x, y, z, 0, 0.002, 0);
            if (r.nextFloat() < 0.15f * d) mc.level.addParticle(ParticleTypes.LARGE_SMOKE, x, y, z, 0, 0.005, 0);
        }
    }

    private static void fog(ViewportEvent.RenderFog e) {
        if (fogK < 0.01f) return;
        float far = e.getFarPlaneDistance();
        float newFar = far + (6f - far) * fogK;
        e.setFarPlaneDistance(newFar);
        e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(), newFar * 0.05f));
        e.setCanceled(true);
    }

    private static void fogColor(ViewportEvent.ComputeFogColor e) {
        if (fogK < 0.01f) return;
        e.setRed(e.getRed() + (0.07f - e.getRed()) * fogK);
        e.setGreen(e.getGreen() + (0.03f - e.getGreen()) * fogK);
        e.setBlue(e.getBlue() + (0.10f - e.getBlue()) * fogK);
    }

    private static void renderPlayer(RenderPlayerEvent.Post e) {
        Boolean lit = CARRIED.get(e.getEntity().getId());
        if (lit == null) return;
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(-0.5, e.getEntity().getBbHeight() + 0.05, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(LanternBlock.lit(lit), ps, e.getMultiBufferSource(),
                lit ? LightTexture.FULL_BRIGHT : e.getPackedLight(), OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }

    private static void layers(RegisterGuiLayersEvent e) {
        e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(MiasmaMod.MODID, "hud"), ClientMiasma::hud);
    }

    private static void hud(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (!live() || mc.options.hideGui || mc.player == null) return;
        Font f = mc.font;
        long t = clock();
        int day = MiasmaCalendar.day(t);
        boolean hard = day >= MiasmaCalendar.CALM_DAYS;
        MiasmaCalendar.Phase ph = MiasmaCalendar.phase(t);
        long left = MiasmaCalendar.ticksToPhaseEnd(t) / 20;
        String season = hard ? "Hard season, day " + (day - MiasmaCalendar.CALM_DAYS + 1) + "/" + MiasmaCalendar.HARD_DAYS
                : "Calm season, day " + (day + 1) + "/" + MiasmaCalendar.CALM_DAYS;
        int x = 6, y = 6;
        g.drawString(f, season, x, y, hard ? 0xffd07a7a : 0xffb8e0a0);
        int phaseCol = ph == MiasmaCalendar.Phase.NIGHT ? 0xffb48cff : ph == MiasmaCalendar.Phase.TWILIGHT ? 0xffd8c08a : 0xffe8f0e8;
        g.drawString(f, ph.label + "  " + left / 60 + ":" + String.format("%02d", left % 60), x, y + 11, phaseCol);
        y += 24;
        if (last.carrying()) {
            float fuel = last.fuel();
            g.fill(x, y, x + 82, y + 7, 0xaa000000);
            g.fill(x + 1, y + 1, x + 1 + (int) (80 * fuel / 100f), y + 6, fuel > 40 ? 0xffffc857 : fuel > 0 ? 0xffff8a3d : 0xff6a4a3a);
            String txt = fuel > 0 ? "Lantern " + Math.round(fuel) + "%" : last.ember() > 0 ? "Ember " + (int) Math.ceil(last.ember()) + "s" : "Lantern out";
            g.drawString(f, txt, x + 88, y, 0xffffe0a0);
            y += 12;
        }
        float d = density(mc.player.getX(), mc.player.getZ());
        if (d > 0.05f) g.drawString(f, "Miasma " + Math.round(d * 100) + "%", x, y, 0xffb48cff);
    }
}
