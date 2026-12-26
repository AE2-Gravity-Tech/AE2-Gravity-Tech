---
navigation:
  parent: ae2_gvt:gravity-tech/multiblocks-index.md
  title: Space Elevator
item_ids:
  - ae2_gvt:space_elevator
  - ae2_gvt:gravity_mining_probe
  - ae2_gvt:antigravity_mining_probe
  - ae2_gvt:paradox_mining_probe
---

# Space Elevator

The Space Elevator sends out mining probes and brings back ores.

<RecipeFor id="ae2_gvt:space_elevator" />

## Building

160 blocks tall and 81 wide. The controller goes on the middle tower, 6 blocks above the bottom layer.

| Block | Amount |
| :--- | ---: |
| Gravity Machine Casing | 12152 |
| Anti-gravity Machine Casing | 10204 |
| Anti-gravity Crystal Glass | 3175 |
| Anti-gravity Frame | 1984 |
| Anti-gravity Machine Casing Slab | 60 |
| Space Elevator Controller | 1 |

Tip: place the controller first and leave the rest to the [Multiblock Builder](building.md).

## Mining

Each run takes **16 mining probes** and **64 of the rock the ore grows in**, and brings back 512 ore blocks and 128 of that rock. Each probe has a 10% chance to break; the others go back to the network.

How rare an ore is in the world decides the probe:

| Probe | Ores |
| :--- | :--- |
| Gravity | common, 100 or more blocks per chunk: iron, copper, coal... |
| Anti-gravity | also precious, 10 or more: gold, diamond... |
| Paradox | all, the rarest too |

The rock is the one of the height **where there is the most of the ore**, and what comes back is the ore block of that rock:

| Rock | Ores |
| :--- | :--- |
| Stone | most plentiful above Y 0: iron, copper... |
| Deepslate | most plentiful below Y 0: gold, diamond... |
| Netherrack, End Stone | those of the Nether and the End |
| Sky Stone | certus quartz crystals, with an anti-gravity probe |

A run takes 4 seconds at most. With a probe one grade higher than the ore needs, it takes half as long; two grades higher, a quarter.

Ores of other mods work as well; look them up in JEI or EMI.

<RecipeFor id="ae2_gvt:gravity_mining_probe" />
<RecipeFor id="ae2_gvt:antigravity_mining_probe" />
<RecipeFor id="ae2_gvt:paradox_mining_probe" />

## Running it

* Put a **Pattern Assembly** or **Stock Assembly** in place of a casing on either side of the controller, up to two blocks higher, and cable any one of them to an ME network: the others join by themselves. Each takes a channel. The places are outlined in blue while you hold an assembly.
* **Pattern Assembly**: put in a processing pattern of a mining recipe to order minerals from the network.
* **Stock Assembly**: mark the probe and the rock, then pick the circuit number of the ore you want in the slot at the bottom right; the elevator keeps mining by itself. JEI and EMI show the number of each ore; one that shares its rock with no other has none, so there is nothing to pick. One assembly mines one ore; build in more for more kinds.
* It runs up to **8 different recipes at once**, each at full speed. Look at the controller with Jade to see which.
* The network needs probes and rock. What is mined goes straight into the ME network.
* It takes a little power: from cables on the controller, then the FE in the network, then the network's own power. Short of power, it is only slower.
