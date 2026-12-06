package com.nitpicky.miasma.miasma;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Saved with the overworld: the calendar clock, which shrines are lit, and the miasma body. */
public class MiasmaWorldData extends SavedData {
    public static final String NAME = "miasma_world";
    public long clock;
    public int timeScale = 1;
    /** Lit shrine index -> shrine block position. */
    public final Int2LongOpenHashMap lit = new Int2LongOpenHashMap();
    public final MiasmaField field = new MiasmaField();

    public static SavedData.Factory<MiasmaWorldData> factory() {
        return new SavedData.Factory<>(MiasmaWorldData::new, MiasmaWorldData::load, null);
    }

    public static MiasmaWorldData load(CompoundTag tag, HolderLookup.Provider registries) {
        MiasmaWorldData d = new MiasmaWorldData();
        d.clock = tag.getLong("clock");
        d.timeScale = Math.max(1, tag.getInt("timeScale"));
        long[] lit = tag.getLongArray("lit");
        for (int i = 0; i + 1 < lit.length; i += 2) d.lit.put((int) lit[i], lit[i + 1]);
        d.field.load(tag.getList("field", Tag.TAG_COMPOUND));
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("clock", clock);
        tag.putInt("timeScale", timeScale);
        long[] lit = new long[this.lit.size() * 2];
        int i = 0;
        for (var e : this.lit.int2LongEntrySet()) {
            lit[i++] = e.getIntKey();
            lit[i++] = e.getLongValue();
        }
        tag.putLongArray("lit", lit);
        tag.put("field", field.save());
        return tag;
    }
}
