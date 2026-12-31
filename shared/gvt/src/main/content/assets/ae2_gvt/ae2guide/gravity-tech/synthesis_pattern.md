---
navigation:
  parent: ae2_gvt:gravity-tech/machines.md
  title: Pattern Graph
---

# Pattern Graph

A pattern in the [Twin-Star Hub](multiblocks/twin-star-hub.md) holds only its materials and products, like any AE2 pattern. Everything else is a node attached to it in the pattern graph.

## Opening it

- The graph button of the hub's screen or of the Twin-Star pattern terminal opens it.
- The chosen pattern is in the middle, with one layer of patterns before and after it.

## Nodes

- A node says one thing. Take it from the list on the left and connect it to a pattern.
- The machine node says which kind of machine the materials go to. The hub reaches machines through a <ItemLink id="ae2_gvt:machine_access_interface" />.
- Condition nodes are looked at once, when the order is planned. Example: "iron ore" ">=" "64" uses the pattern only while that much ore is in the network.
- Flow nodes are steps in order: put, take, wait, click, redstone.
- Several nodes can be saved as a template and used on other patterns.
