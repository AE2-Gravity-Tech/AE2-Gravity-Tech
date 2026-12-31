---
navigation:
  parent: ae2_gvt:gravity-tech/multiblocks-index.md
  title: Fusion Generator
item_ids:
  - ae2_gvt:fusion_controller
---

# Fusion Generator

The Fusion Generator is used to craft all kinds of Gravity Tech items, and some of its recipes generate power as they run.

<RecipeFor id="ae2_gvt:fusion_controller" />

<GameScene zoom="0.25" interactive={true}>
  <ImportStructure src="../assets/assemblies/fusion_controller.nbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>

## Building it

Four towers, 59 blocks high and 61 across, stand on a round plate, with a star held in three rings between them. The star and the rings appear by themselves once the structure forms.

| Block | Count | Where |
| :--- | ---: | :--- |
| Anti-gravity machine casing | 1762 | The towers' frame, the middle of the base and the cross under the controller |
| Anti-gravity machine casing stairs / slab | 156 / 108 | The steps up the towers |
| Gravity machine casing | 2309 | The towers' sides (728) and the foot plate (1581) |
| Paradox machine casing | 784 | The base |
| Anti-gravity crystal glass | 352 | The strips of light; they light up when the structure forms |
| Fusion controller | 1 | On the cross in the middle, three blocks above the foot plate's layer |

* The **four arms of the cross under the controller**, and the 5x5 of floor round it, take these in place of anti-gravity machine casings: structure ports, pattern assemblies, stock assemblies and energy ports. At least one structure port or assembly is needed; only assemblies bring in materials.
* Structure ports, pattern assemblies and stock assemblies take **one channel each**. Once one of them is on the ME network, the others in the same machine are too.
* The controller has no slots: materials and products are all in the assemblies.
* A **pattern assembly** takes the fusion patterns; pattern providers, pipes and hoppers cannot feed the generator. Put it by the controller, connect it to the ME network and put the patterns in: it holds the orders and materials, and the generator makes them from there.
* A **stock assembly** needs no orders: mark materials in it, and the generator draws them from the ME network and puts the products back whenever nothing is ordered.
* While you hold one of these, the cells it can go in are boxed in blue. Where a casing already stands, break it first.
* The controller joins the ME network through the structure port, not through a cable of its own. Without a port, a pattern or stock assembly joins it to the network.

Tip: put the controller down first and let the [multiblock builder](building.md) do the rest.

## How it works

The Fusion Generator works differently from most machines.

Whether it can run a recipe depends on whether the stable temperature inside the generator is greater than or equal to the temperature the recipe needs.

Tip: look up the temperature each recipe needs in JEI, EMI or a similar mod.

## Temperature

Temperature is the key mechanic of the Fusion Generator.

On the main block you can set the FE input per tick. The more FE per tick, the higher the temperature inside the generator.

The conversion between temperature and FE:

Temperature = 1500 + 0.0005 × FE

Tip: the FE stored in the ME network is used first, and only when it runs out does it use the energy of the ME network itself.

## Power generation

Yes, the Fusion Generator can also generate power (except when running the recipes of the Black Hole Storage Disk and the White Hole Energy Cell).

When a recipe finishes, the Fusion Generator outputs the energy that was put in, and the amount is also affected by each recipe's energy multiplier.

The formula for the generated power:

Generated power = input energy × the recipe's energy multiplier

The generated power has a limit: four times what one run of the recipe generates at just the temperature it needs. More heat or more runs at once do not raise it, so energy burnt beyond the limit is lost.

For example, a recipe of 15,000 K with a multiplier of 1.5 needs 27,000,000 FE/t and generates 40,500,000 FE/t with it, so its limit is 162,000,000 FE/t.
