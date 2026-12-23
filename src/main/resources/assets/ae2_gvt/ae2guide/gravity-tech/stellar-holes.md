---
navigation:
  parent: ae2_gvt:index.md
  title: Astral Rift and L-Gate
  position: 1
item_ids:
  - ae2_gvt:astral_rift
  - ae2_gvt:l_gates
  - ae2_gvt:l_gate_frame
  - ae2_gvt:l_gate_node
  - ae2_gvt:l_gate_constrainer
  - ae2_gvt:l_gate_detector_upgrade
---

# Astral Rift and L-Gate

Two Stellaris-inspired stellar structures built on the same gravitational-lensing, starfield,
accretion-disc and gravitational-wave rendering pipeline as the Black Hole and White Hole.

## Astral Rift

<BlockImage id="ae2_gvt:astral_rift" scale="4" />

The Astral Rift is a deep-blue black hole that actually occupies a 2×2×2 volume. It is creative-only,
with an indigo starfield, a cyan-to-electric-blue accretion disc and its own slow Einstein ring. The
disc rotates quickly, the ring slowly, and the rift flashes blue-white roughly every 8–15 seconds.
Its green relative is a full gameplay feature; the rift remains a decorative nod to Stellaris's
astral rifts.

## L-Gate

<BlockImage id="ae2_gvt:l_gates" scale="4" />

The L-Gate core only looks like a black hole; the real frame is a huge **17×42×17** multiblock: the
`L-Gate` core sits at its centre, 26 invisible L-Gate placeholders provide right-click targets and
occupied volume, and 391 real blocks make up the rest. Placeholders are not validated, share the
core's display name, and proxy right-clicks to the core.

### Structure, ruins and JEI

- A complete L-Gate has 391 real structural blocks (`L-Gate Frame`, `L-Gate Node`, `L-Gate
  Constrainer`, Quantum Controller, Gravity Constrainer, Hub Pillar, Paradox Block, Machine Access
  Block, Imaginary/Paradox Crafting and Computing Units, Hub Port, etc.). Validation checks only
  **block id and position**; air cells and placeholders are ignored.
- The structure is registered with Lumina Multiblock: JEI's Structures category shows the
  17×42×17 3D multiblock and material list (no placeholders or air). Right-clicking the core with a
  `lumina_multiblock:builder` projects and automatically fills the frame. Player-built gates are
  completely equivalent to generated ruins and the central gate.
- On formation, machine states (facing, `formed`, `offline/type`, …) are corrected to the NBT
  targets, but only BlockState is changed: existing inventories, energy and network data in block
  entities are preserved. The structure accepts all four 90° rotations around the core.
- The core item places only the core plus 26 placeholders (with 3×3×3 avoidance); it does not place
  the whole frame. Build the frame yourself or use the builder.

### The three ruins

Three fixed L-Gate ruins generate in the Shattered Starfield, each within 10,000 blocks of the
origin, all in the NBT default orientation. Each ruin **only guarantees the core**; the other 390
non-placeholder structural cells are randomly missing at about one third (frames, nodes,
constrainers and machines can all be missing) using a deterministic seed. All 26 placeholders are
always generated. Complete the missing cells with `lumina_multiblock:builder`. The central L-Gate
in the L-Cluster always generates complete.

### Right-click inspection and missing highlights

- Complete gate: right-click the core or any placeholder to see
  `L-Gate: structure complete — trade progress n/42 — not unlocked` (or `L-Cluster network open`).
- Incomplete gate: right-click the core or any placeholder to get a chat summary grouped by block
  type, e.g. `L-Gate: missing (L-Gate Frame) x12, (L-Gate Node) x2…`, and an X-ray glowing wireframe
  over every missing cell for ten seconds, visible only to the player who right-clicked. Clicking
  again refreshes it; repairing removes it. Chat does not list every coordinate.

### Breaking and repair

- Breaking any frame block removes only that cell; the gate immediately becomes incomplete while
  the rest of the frame and placeholders stay, and putting the block back repairs it.
- Breaking the core drops only the core; the 391 frame blocks and placeholders stay. Replace the
  core to restore detection.
- Breaking any placeholder is equivalent to breaking the core: the core drops and all placeholders
  are cleared, while the 391 frame blocks stay.

### Trade and unlock

Only a complete gate with all 391 blocks absorbs thrown items and starts trade; an incomplete gate
returns thrown items immediately with a message. In a complete gate each player has an independent
30-second session. Ingredients can accumulate within a session; as soon as they satisfy a recipe,
it is consumed immediately and the result is given to that player. Output item counts accumulate
toward that gate's 42-point progress. Unmatched or unfinished ingredients are returned after 30
seconds. When any one gate (ruin, central or player-built) reaches 42, the whole L-Cluster network
opens permanently for the server.

Default recipes in `data/ae2_gvt/recipe/l_gate_trade/`:

- 2 Certus Quartz Dust → 1 Gravity Crystal
- 2 Fluix Dust → 1 Anti-Gravity Crystal
- 1 Gravity Crystal + 1 Anti-Gravity Crystal + 8 Sky Dust → 1 Stardust
- 8 Stardust + 8 Paradox Dust → 1 Ethereal Dust

The recipe pool is standard JSON and can be extended or replaced with a datapack or KubeJS
`event.custom` JSON using the `ae2_gvt:l_gate_trade` type. JEI lists the pool.

### Entering and locating gates

Once the network is unlocked, any complete L-Gate in any dimension takes players to the complete
central L-Gate in the L-Cluster. The central gate remembers the origin and returns the player to
that gate (player-built gates included). Before the network is unlocked, entering a core area is
rejected: you are pushed out, reduced to half a heart and given three seconds of nausea. Creative
and spectator players are exempt.

In a new save, `/locate structure ae2_gvt:l_gate` finds the nearest L-Gate in the current
dimension: a ruin in the Shattered Starfield, or the central gate in the L-Cluster. Player-built
gates are not locate targets.

### Rename note

"L-Gate Conduit" has been renamed to **L-Gate Constrainer**, and its registry id changed to
`ae2_gvt:l_gate_constrainer` (models, textures, loot, tags and the old id inside the structure NBT
are mapped to the new id).

The crafting recipes for the three structural blocks (frame, node, constrainer) are deliberately
left to the pack author.

## The L-Cluster

`ae2_gvt:l_cluster` is an independent dimension: it is currently an empty void (no floating islands
yet; the pack author may add them later), with a complete central L-Gate. Black and white holes now
appear at about 1% of their former rate (roughly one hole per twenty chunks).
High gravity affects normal players: every 5 ticks they take one heart of armor-bypassing true
damage, their jump is limited to about 0.2 blocks, they cannot climb stairs and cannot fly. Wearing
the complete four-piece Antigravity Armor negates all of these restrictions. Normal vanilla death
and respawn rules still apply.

## Detector upgrade

<ItemImage id="ae2_gvt:l_gate_detector_upgrade" scale="2" />

Craft the `L-Gate Detector Upgrade` in the Gravity Processing Factory. Hold a Gravity Wave Detector
in the other hand and right-click with the upgrade to install it. The detector then points at the
nearest world-generated L-Gate ruin (never player-built gates or the L-Cluster central gate)
instead of a natural black hole.
