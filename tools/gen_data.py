#!/usr/bin/env python3
"""Generates the world data JSON (biomes, surface rules, features, tags, models).
Run from the repo root: python3 tools/gen_data.py"""
import json, os

ROOT = 'src/main/resources'
M = 'miasma'

def w(path, obj):
    p = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')

def b(name, props=None):
    d = {'Name': name}
    if props: d['Properties'] = props
    return d

# ---------------------------------------------------------------- biomes
# order must match RingLayout.BIOME_NAMES
ORES_ALL = ['ore_dirt', 'ore_gravel', 'ore_granite_upper', 'ore_granite_lower', 'ore_diorite_upper', 'ore_diorite_lower',
            'ore_andesite_upper', 'ore_andesite_lower', 'ore_tuff', 'ore_coal_upper', 'ore_coal_lower', 'ore_iron_upper',
            'ore_iron_middle', 'ore_iron_small', 'ore_gold', 'ore_gold_lower', 'ore_redstone', 'ore_redstone_lower',
            'ore_diamond', 'ore_diamond_medium', 'ore_diamond_large', 'ore_diamond_buried', 'ore_lapis', 'ore_lapis_buried',
            'ore_copper', 'ore_clay', 'ore_emerald']
ORES_BY_TIER = {
    0: ['ore_dirt', 'ore_gravel', 'ore_granite_upper', 'ore_diorite_upper', 'ore_andesite_upper', 'ore_coal_upper', 'ore_coal_lower', 'ore_iron_small', 'ore_copper'],
    1: ['ore_gravel', 'ore_tuff', 'ore_coal_lower', 'ore_iron_upper', 'ore_iron_middle', 'ore_iron_small', 'ore_copper', 'ore_redstone', 'ore_lapis'],
    2: ['ore_gravel', 'ore_iron_middle', 'ore_gold', 'ore_gold_lower', 'ore_redstone', 'ore_redstone_lower', 'ore_lapis', 'ore_lapis_buried', 'ore_diamond', 'ore_diamond_medium'],
    3: ['ore_gold', 'ore_gold_lower', 'ore_redstone_lower', 'ore_diamond', 'ore_diamond_medium', 'ore_diamond_large', 'ore_diamond_buried', 'ore_emerald'],
}
# global order per step, so the feature order never cycles between biomes
STEP_ORDER = {
    1: [f'{M}:pool_{n}' for n in ['lush_caverns', 'dripstone_hollows', 'glowshroom_grotto', 'flooded_galleries', 'sunken_ruins', 'fungal_rot_bog', 'magma_rift', 'sculk_abyss', 'frozen_underlake']],
    2: ['minecraft:amethyst_geode', 'minecraft:large_dripstone'],
    6: ['minecraft:' + o for o in ORES_ALL],
    7: ['minecraft:dripstone_cluster', 'minecraft:pointed_dripstone', 'minecraft:sculk_vein', 'minecraft:sculk_patch_deep_dark', f'{M}:shrines'],
    8: ['minecraft:spring_water', 'minecraft:spring_lava'],
    9: ['minecraft:glow_lichen', 'minecraft:lush_caves_ceiling_vegetation', 'minecraft:cave_vines', 'minecraft:lush_caves_clay',
        'minecraft:lush_caves_vegetation', 'minecraft:rooted_azalea_tree', 'minecraft:spore_blossom', 'minecraft:classic_vines_cave_feature',
        'minecraft:brown_mushroom_normal', 'minecraft:red_mushroom_normal'],
}

POOLS = {  # biome: (fluid, level, top)
    'lush_caverns': ('minecraft:water', 46, None),
    'dripstone_hollows': ('minecraft:lava', 16, None),
    'glowshroom_grotto': ('minecraft:water', 42, None),
    'flooded_galleries': ('minecraft:water', 54, None),
    'sunken_ruins': ('minecraft:water', 44, None),
    'fungal_rot_bog': ('minecraft:water', 32, None),
    'magma_rift': ('minecraft:lava', 24, None),
    'sculk_abyss': ('minecraft:water', 14, None),
    'frozen_underlake': ('minecraft:water', 50, 'minecraft:packed_ice'),
}

def mob(t, w_, mn=1, mx=1):
    return {'type': 'minecraft:' + t, 'weight': w_, 'minCount': mn, 'maxCount': mx}

BIOMES = [
    # name, tier, fog, water, extra features, floor block, ambient particle, creatures, axolotls/glow squid
    ('lush_caverns', 0, 0x9ad08a, 0x3f9fd4, ['minecraft:spring_water', 'minecraft:glow_lichen', 'minecraft:lush_caves_ceiling_vegetation', 'minecraft:cave_vines',
      'minecraft:lush_caves_clay', 'minecraft:lush_caves_vegetation', 'minecraft:rooted_azalea_tree', 'minecraft:spore_blossom', 'minecraft:classic_vines_cave_feature'], 'minecraft:moss_block'),
    ('dripstone_hollows', 1, 0xb59a7a, 0x3f76e4, ['minecraft:large_dripstone', 'minecraft:dripstone_cluster', 'minecraft:pointed_dripstone', 'minecraft:spring_lava', 'minecraft:glow_lichen'], 'minecraft:dripstone_block'),
    ('glowshroom_grotto', 1, 0x6f8fd0, 0x3f5fd4, ['minecraft:glow_lichen', 'minecraft:brown_mushroom_normal', 'minecraft:red_mushroom_normal', 'minecraft:spring_water'], 'minecraft:mycelium'),
    ('flooded_galleries', 1, 0x5fa8b0, 0x2a8fbf, ['minecraft:spring_water', 'minecraft:glow_lichen', 'minecraft:classic_vines_cave_feature'], 'minecraft:gravel'),
    ('amethyst_geodes', 2, 0x9a7ab8, 0x3f76e4, ['minecraft:amethyst_geode', 'minecraft:glow_lichen'], 'minecraft:calcite'),
    ('rootwood_tangle', 2, 0x7a6a4a, 0x3f6f5f, ['minecraft:rooted_azalea_tree', 'minecraft:cave_vines', 'minecraft:classic_vines_cave_feature', 'minecraft:glow_lichen'], 'minecraft:rooted_dirt'),
    ('sunken_ruins', 2, 0x7a8494, 0x2f5f8f, ['minecraft:spring_water', 'minecraft:glow_lichen'], 'minecraft:cracked_deepslate_tiles'),
    ('fungal_rot_bog', 2, 0x8a944a, 0x4a5a2a, ['minecraft:brown_mushroom_normal', 'minecraft:red_mushroom_normal', 'minecraft:spring_water'], 'minecraft:mud'),
    ('magma_rift', 3, 0xa0462a, 0x3f76e4, ['minecraft:spring_lava'], 'MAGMA'),
    ('sculk_abyss', 3, 0x1f4f58, 0x1f4f58, ['minecraft:sculk_vein', 'minecraft:sculk_patch_deep_dark'], 'minecraft:sculk'),
    ('frozen_underlake', 3, 0xb0d8e8, 0x3d57d6, ['minecraft:glow_lichen'], 'minecraft:packed_ice'),
    ('mantle', 4, 0x101010, 0x3f76e4, [], None),
]
TIER_ROCK = {1: f'{M}:hardstone', 2: f'{M}:deeprock', 3: f'{M}:abyssal_rock'}

for name, tier, fog, water, extra, floor in BIOMES:
    feats = set(extra)
    if tier < 4:
        feats |= {'minecraft:' + o for o in ORES_BY_TIER[tier]}
        feats.add(f'{M}:shrines')
    if name in POOLS: feats.add(f'{M}:pool_{name}')
    steps = [[] for _ in range(11)]
    for step, order in STEP_ORDER.items():
        steps[step] = [f for f in order if f in feats]
    missing = feats - {f for s in steps for f in s}
    assert not missing, missing
    spawners = {k: [] for k in ['monster', 'creature', 'ambient', 'axolotls', 'underground_water_creature', 'water_creature', 'water_ambient', 'misc']}
    # No light-level monster spawning: hostile mobs only come out of the miasma.
    if name == 'lush_caverns':
        spawners['axolotls'] = [mob('axolotl', 10, 4, 6)]
        spawners['underground_water_creature'] = [mob('glow_squid', 10, 2, 4)]
        spawners['ambient'] = [mob('bat', 10, 2, 4)]
    elif tier < 4:
        spawners['ambient'] = [mob('bat', 10, 2, 4)]
        if name in ('flooded_galleries', 'sunken_ruins'): spawners['underground_water_creature'] = [mob('glow_squid', 10, 2, 4)]
    effects = {'fog_color': fog, 'sky_color': 0, 'water_color': water, 'water_fog_color': 0x050533,
               'mood_sound': {'sound': 'minecraft:ambient.cave', 'tick_delay': 6000, 'block_search_extent': 8, 'offset': 2.0}}
    if name == 'lush_caverns':
        effects['music'] = {'sound': 'minecraft:music.overworld.lush_caves', 'min_delay': 12000, 'max_delay': 24000, 'replace_current_music': False}
    if name == 'glowshroom_grotto':
        effects['particle'] = {'options': {'type': 'minecraft:spore_blossom_air'}, 'probability': 0.005}
    if name == 'sculk_abyss':
        effects['music'] = {'sound': 'minecraft:music.overworld.deep_dark', 'min_delay': 12000, 'max_delay': 24000, 'replace_current_music': False}
    w(f'data/{M}/worldgen/biome/{name}.json', {
        'has_precipitation': False, 'temperature': -0.5 if name == 'frozen_underlake' else 0.8, 'downfall': 0.4,
        'effects': effects, 'spawners': spawners, 'spawn_costs': {}, 'carvers': {}, 'features': steps})

# pools
for name, (fluid, level, top) in POOLS.items():
    cfg = {'biome': f'{M}:{name}', 'fluid': b(fluid, {'level': '0'}), 'level': level}
    if top: cfg['top'] = b(top)
    w(f'data/{M}/worldgen/configured_feature/pool_{name}.json', {'type': f'{M}:fluid_pool', 'config': cfg})
    w(f'data/{M}/worldgen/placed_feature/pool_{name}.json', {'feature': f'{M}:pool_{name}', 'placement': []})
w(f'data/{M}/worldgen/configured_feature/shrines.json', {'type': f'{M}:shrines', 'config': {}})
w(f'data/{M}/worldgen/placed_feature/shrines.json', {'feature': f'{M}:shrines', 'placement': []})

# ---------------------------------------------------------------- surface rule
def cond(c, then): return {'type': 'minecraft:condition', 'if_true': c, 'then_run': then}
def block(n): return {'type': 'minecraft:block', 'result_state': b(n)}
def biome_is(*names): return {'type': 'minecraft:biome', 'biome_is': [f'{M}:{n}' for n in names]}
FLOOR = {'type': 'minecraft:stone_depth', 'offset': 0, 'surface_type': 'floor', 'add_surface_depth': False, 'secondary_depth_range': 0}
rules = [
    cond({'type': 'minecraft:vertical_gradient', 'random_name': 'minecraft:bedrock_floor', 'true_at_and_below': {'above_bottom': 0}, 'false_at_and_above': {'above_bottom': 5}}, block('minecraft:bedrock')),
    cond({'type': 'minecraft:not', 'invert': {'type': 'minecraft:vertical_gradient', 'random_name': 'minecraft:bedrock_roof', 'true_at_and_below': {'below_top': 5}, 'false_at_and_above': {'below_top': 0}}}, block('minecraft:bedrock')),
    cond(biome_is('mantle'), block('minecraft:bedrock')),
]
for name, tier, fog, water, extra, floor in BIOMES:
    if tier >= 4: continue
    seq = []
    if floor == 'MAGMA':
        seq.append(cond(FLOOR, {'type': 'minecraft:sequence', 'sequence': [
            cond({'type': 'minecraft:noise_threshold', 'noise': 'minecraft:surface', 'min_threshold': 0.15, 'max_threshold': 1.0e10}, block('minecraft:magma_block')),
            block('minecraft:blackstone')]}))
    elif floor:
        seq.append(cond(FLOOR, block(floor)))
    if tier in TIER_ROCK: seq.append(block(TIER_ROCK[tier]))
    if seq: rules.append(cond(biome_is(name), {'type': 'minecraft:sequence', 'sequence': seq}))

# ---------------------------------------------------------------- noise settings
def noise(n, xz=1.0, y=1.0): return {'type': 'minecraft:noise', 'noise': n, 'xz_scale': xz, 'y_scale': y}
router = {k: 0.0 for k in ['barrier', 'fluid_level_floodedness', 'fluid_level_spread', 'lava', 'temperature', 'vegetation', 'continents',
                           'erosion', 'depth', 'ridges', 'initial_density_without_jaggedness', 'vein_toggle', 'vein_ridged', 'vein_gap']}
router['final_density'] = {'type': 'minecraft:interpolated', 'argument': {
    'type': f'{M}:rings',
    'cheese': noise('minecraft:cave_cheese', 1.0, 0.6666666666666666),
    'spaghetti_1': noise('minecraft:spaghetti_3d_1', 1.0, 1.0),
    'spaghetti_2': noise('minecraft:spaghetti_3d_2', 1.0, 1.0),
    'hall': noise(f'{M}:hall', 1.0, 0.0),
    'relief': noise(f'{M}:relief', 1.0, 0.0),
    'chasm': noise(f'{M}:chasm', 1.0, 0.0)}}
w(f'data/{M}/worldgen/noise_settings/underground.json', {
    'sea_level': 0, 'disable_mob_generation': False, 'aquifers_enabled': False, 'ore_veins_enabled': False, 'legacy_random_source': False,
    'default_block': b('minecraft:stone'), 'default_fluid': b('minecraft:water', {'level': '0'}),
    'noise': {'min_y': 0, 'height': 256, 'size_horizontal': 1, 'size_vertical': 1},
    'noise_router': router, 'spawn_target': [], 'surface_rule': {'type': 'minecraft:sequence', 'sequence': rules}})
w(f'data/{M}/worldgen/noise/hall.json', {'firstOctave': -8, 'amplitudes': [1.0, 1.0, 0.5]})
w(f'data/{M}/worldgen/noise/relief.json', {'firstOctave': -6, 'amplitudes': [1.0, 0.5]})
w(f'data/{M}/worldgen/noise/chasm.json', {'firstOctave': -8, 'amplitudes': [1.0, 0.4]})

# ---------------------------------------------------------------- dimension + world preset
w(f'data/{M}/dimension_type/underground.json', {
    'ultrawarm': False, 'natural': True, 'coordinate_scale': 1.0, 'has_skylight': False, 'has_ceiling': True, 'ambient_light': 0.0,
    'fixed_time': 18000, 'monster_spawn_light_level': 0, 'monster_spawn_block_light_limit': 0, 'piglin_safe': False,
    'bed_works': True, 'respawn_anchor_works': False, 'has_raids': False, 'logical_height': 256, 'min_y': 0, 'height': 256,
    'infiniburn': '#minecraft:infiniburn_overworld', 'effects': 'minecraft:overworld'})
w(f'data/{M}/worldgen/world_preset/underground.json', {'dimensions': {
    'minecraft:overworld': {'type': f'{M}:underground', 'generator': {'type': 'minecraft:noise', 'settings': f'{M}:underground',
        'biome_source': {'type': f'{M}:rings', 'biomes': [f'{M}:{n[0]}' for n in BIOMES]}}},
    'minecraft:the_nether': {'type': 'minecraft:the_nether', 'generator': {'type': 'minecraft:noise', 'settings': 'minecraft:nether',
        'biome_source': {'type': 'minecraft:multi_noise', 'preset': 'minecraft:nether'}}},
    'minecraft:the_end': {'type': 'minecraft:the_end', 'generator': {'type': 'minecraft:noise', 'settings': 'minecraft:end',
        'biome_source': {'type': 'minecraft:the_end'}}}}})
w('data/minecraft/tags/worldgen/world_preset/normal.json', {'replace': False, 'values': [f'{M}:underground']})

# ---------------------------------------------------------------- tags
rocks = [f'{M}:hardstone', f'{M}:deeprock', f'{M}:abyssal_rock']
w('data/minecraft/tags/block/mineable/pickaxe.json', {'replace': False, 'values': rocks + [f'{M}:lantern']})
w('data/minecraft/tags/block/needs_stone_tool.json', {'replace': False, 'values': [f'{M}:hardstone']})
w('data/minecraft/tags/block/needs_iron_tool.json', {'replace': False, 'values': [f'{M}:deeprock']})
w('data/minecraft/tags/block/needs_diamond_tool.json', {'replace': False, 'values': [f'{M}:abyssal_rock']})
# let vanilla ores, moss, dripstone and sculk grow in the tier rock
w('data/minecraft/tags/block/stone_ore_replaceables.json', {'replace': False, 'values': rocks})
w('data/minecraft/tags/block/base_stone_overworld.json', {'replace': False, 'values': rocks})
w('data/minecraft/tags/damage_type/bypasses_armor.json', {'replace': False, 'values': [f'{M}:miasma']})
w(f'data/{M}/damage_type/miasma.json', {'message_id': 'miasma', 'exhaustion': 0.0, 'scaling': 'never'})

# loot tables (1.21: loot_table folder)
for n in ['hardstone', 'deeprock', 'abyssal_rock', 'lantern']:
    w(f'data/{M}/loot_table/blocks/{n}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1.0, 'bonus_rolls': 0.0,
        'entries': [{'type': 'minecraft:item', 'name': f'{M}:{n}'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})

w(f'data/{M}/recipe/lantern.json', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': [' C ', 'CSC', ' C '],
    'key': {'C': {'item': 'minecraft:copper_ingot'}, 'S': {'item': 'minecraft:soul_lantern'}}, 'result': {'id': f'{M}:lantern', 'count': 1}})

# ---------------------------------------------------------------- assets (placeholder looks from vanilla textures)
def cube(tex): return {'parent': 'minecraft:block/cube_all', 'textures': {'all': tex}}
for n, tex in [('hardstone', 'minecraft:block/tuff'), ('deeprock', 'minecraft:block/deepslate'), ('abyssal_rock', 'minecraft:block/blackstone')]:
    w(f'assets/{M}/models/block/{n}.json', cube(tex))
    w(f'assets/{M}/blockstates/{n}.json', {'variants': {'': {'model': f'{M}:block/{n}'}}})
    w(f'assets/{M}/models/item/{n}.json', {'parent': f'{M}:block/{n}'})
w(f'assets/{M}/models/block/lantern.json', {'parent': 'minecraft:block/template_lantern', 'render_type': 'minecraft:cutout', 'textures': {'lantern': 'minecraft:block/soul_lantern'}})
w(f'assets/{M}/models/block/lantern_lit.json', {'parent': 'minecraft:block/template_lantern', 'render_type': 'minecraft:cutout', 'textures': {'lantern': 'minecraft:block/lantern'}})
w(f'assets/{M}/blockstates/lantern.json', {'variants': {'lit=false': {'model': f'{M}:block/lantern'}, 'lit=true': {'model': f'{M}:block/lantern_lit'}}})
w(f'assets/{M}/models/item/lantern.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'minecraft:item/lantern'}})
w(f'assets/{M}/models/block/shrine.json', {'parent': 'minecraft:block/cube_bottom_top', 'textures': {'top': 'minecraft:block/lodestone_top', 'bottom': 'minecraft:block/lodestone_top', 'side': 'minecraft:block/lodestone_side'}})
w(f'assets/{M}/models/block/shrine_lit.json', {'parent': 'minecraft:block/cube_bottom_top', 'textures': {'top': 'minecraft:block/respawn_anchor_top', 'bottom': 'minecraft:block/respawn_anchor_bottom', 'side': 'minecraft:block/respawn_anchor_side4'}})
w(f'assets/{M}/blockstates/shrine.json', {'variants': {'lit=false': {'model': f'{M}:block/shrine'}, 'lit=true': {'model': f'{M}:block/shrine_lit'}}})
w(f'assets/{M}/models/item/shrine.json', {'parent': f'{M}:block/shrine'})

lang = {
    'generator.miasma.underground': 'Miasma Underground',
    'block.miasma.hardstone': 'Hardstone', 'block.miasma.deeprock': 'Deeprock', 'block.miasma.abyssal_rock': 'Abyssal Rock',
    'block.miasma.lantern': 'Miasma Lantern', 'block.miasma.shrine': 'Shrine',
    'death.attack.miasma': '%1$s was swallowed by the miasma',
    'death.attack.miasma.player': '%1$s was swallowed by the miasma while fleeing %2$s',
}
for name, *_ in BIOMES:
    lang[f'biome.{M}.{name}'] = name.replace('_', ' ').title().replace('Rot', 'Rot')
w(f'assets/{M}/lang/en_us.json', lang)
print('ok')
