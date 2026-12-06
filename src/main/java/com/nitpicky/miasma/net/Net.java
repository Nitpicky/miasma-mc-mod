package com.nitpicky.miasma.net;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Net {
    private Net() {}

    public static void register(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("1");
        // Handler bodies only touch client classes when they run, which is only ever on the client.
        r.playToClient(SyncPayload.TYPE, SyncPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.nitpicky.miasma.client.ClientMiasma.onSync(p)));
        r.playToClient(CarryPayload.TYPE, CarryPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.nitpicky.miasma.client.ClientMiasma.onCarry(p)));
    }
}
