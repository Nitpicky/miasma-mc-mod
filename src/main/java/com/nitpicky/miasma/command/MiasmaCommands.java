package com.nitpicky.miasma.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.nitpicky.miasma.miasma.MiasmaCalendar;
import com.nitpicky.miasma.miasma.MiasmaField;
import com.nitpicky.miasma.miasma.MiasmaServer;
import com.nitpicky.miasma.miasma.MiasmaWorldData;
import com.nitpicky.miasma.world.RingLayout;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /miasma: clock and testing helpers. */
public final class MiasmaCommands {
    private MiasmaCommands() {}

    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("miasma")
                .executes(MiasmaCommands::info)
                .then(Commands.literal("here").executes(MiasmaCommands::here))
                .then(Commands.literal("skip").requires(s -> s.hasPermission(2)).executes(c -> {
                    MiasmaWorldData d = data(c);
                    if (d == null) return 0;
                    d.clock += MiasmaCalendar.ticksToPhaseEnd(d.clock);
                    d.setDirty();
                    return info(c);
                }))
                .then(Commands.literal("day").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("day", IntegerArgumentType.integer(1, MiasmaCalendar.YEAR_DAYS)).executes(c -> {
                            MiasmaWorldData d = data(c);
                            if (d == null) return 0;
                            long year = (long) MiasmaCalendar.DAY_TICKS * MiasmaCalendar.YEAR_DAYS;
                            d.clock = Math.floorDiv(d.clock, year) * year + (long) (IntegerArgumentType.getInteger(c, "day") - 1) * MiasmaCalendar.DAY_TICKS;
                            d.setDirty();
                            return info(c);
                        })))
                .then(Commands.literal("speed").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("times", IntegerArgumentType.integer(1, 60)).executes(c -> {
                            MiasmaWorldData d = data(c);
                            if (d == null) return 0;
                            d.timeScale = IntegerArgumentType.getInteger(c, "times");
                            d.setDirty();
                            c.getSource().sendSuccess(() -> Component.literal("Miasma calendar runs at x" + d.timeScale), true);
                            return 1;
                        })))
                .then(Commands.literal("lantern").requires(s -> s.hasPermission(2)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    MiasmaServer.setCarry(p, true, 100, 0);
                    c.getSource().sendSuccess(() -> Component.literal("You lift a full lantern overhead."), false);
                    return 1;
                })));
    }

    private static MiasmaWorldData data(CommandContext<CommandSourceStack> c) {
        if (!MiasmaServer.active() || MiasmaServer.data() == null) {
            c.getSource().sendFailure(Component.literal("This world doesn't use the Miasma underground world type."));
            return null;
        }
        return MiasmaServer.data();
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        MiasmaWorldData d = data(c);
        if (d == null) return 0;
        long t = d.clock;
        int day = MiasmaCalendar.day(t);
        String msg = String.format("Day %d/%d (%s), %s, %ds left in this phase. Tide %.0f%%, hard blend %.0f%%, day line %.1f, night line %.1f, %d lit shrines.",
                day + 1, MiasmaCalendar.YEAR_DAYS, day >= MiasmaCalendar.CALM_DAYS ? "hard" : "calm", MiasmaCalendar.phase(t).label,
                MiasmaCalendar.ticksToPhaseEnd(t) / 20, MiasmaCalendar.tide(t) * 100, MiasmaCalendar.hardBlend(t) * 100,
                MiasmaField.dayLine(t), MiasmaField.nightLine(t), d.lit.size());
        c.getSource().sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }

    private static int here(CommandContext<CommandSourceStack> c) {
        MiasmaWorldData d = data(c);
        if (d == null) return 0;
        var pos = c.getSource().getPosition();
        RingLayout.Sample s = RingLayout.INSTANCE.sample(pos.x, pos.z);
        String msg = String.format("%s (ring %d%s). Miasma %.0f%%, depth %.1f.", RingLayout.BIOME_NAMES[s.biome()], s.tier(), s.crust() ? ", crust wall" : "",
                d.field.density(pos.x, pos.z, d.clock) * 100, d.field.depth(pos.x, pos.z, d.clock));
        c.getSource().sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }
}
