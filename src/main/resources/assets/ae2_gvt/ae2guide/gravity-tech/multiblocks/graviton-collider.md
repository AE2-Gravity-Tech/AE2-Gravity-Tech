---
navigation:
  parent: ae2_gvt:gravity-tech/multiblocks-index.md
  title: Graviton Collider
item_ids:
  - ae2_gvt:graviton_collider
---

# Graviton Collider

The Graviton Collider makes gravitons and anti-gravitons out of crystal dust, singularities and energy.

<RecipeFor id="ae2_gvt:graviton_collider" />

## Building it

A ring 15 blocks across and 3 high. The controller goes in the middle of the front, in the middle layer, facing out.

| Block | Count | Where |
| :--- | ---: | :--- |
| Gravity machine casing | 32 | The bottom ring |
| Anti-gravity machine casing | 32 | The top ring |
| Paradox machine casing | 32 | The tube between them |
| Paradox crystal glass | 31 | The tube between them |
| Black hole core / white hole core | 2 / 2 | Inside the ring, black opposite black and white opposite white |
| Graviton collider controller | 1 | The front |

Tip: put the controller down first and let the [multiblock builder](building.md) do the rest.

## Running it

* Put a **pattern assembly** or a **stock assembly** in place of a casing beside, above or below the controller, and connect any one of them to the ME network: the others join by themselves. Each takes a channel. While you hold one, the cells it can go in are boxed in blue.
* **Pattern assembly**: put processing patterns of the collider's recipes in, then order gravitons from the network.
* **Stock assembly**: mark crystal dust and singularities; the machine keeps making gravitons from them without orders.
* What it makes, how much and how fast is up to the recipe (see JEI or EMI). The products go into the ME network, so it needs graviton storage cells.
* Energy comes from cables on the controller first, then the FE in the network's storage, then the network's own power, of which it always leaves half. Short of power it only runs slower.
