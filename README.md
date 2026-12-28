# Max Enchant

A Fabric mod for Minecraft 26.3. Hold a tool, a weapon, armour or a book and press **J**: it gets every good enchantment
that fits, at the highest level, for free. The key can be changed in the controls.

- **Press J again to swap.** Silk Touch and Fortune cannot be on one tool, nor Riptide and Loyalty with Channeling. The
  first press gives Fortune, or Loyalty and Channeling. The next one changes it to the other, and so on.
- What is already on the item stays: a pickaxe with Silk Touch keeps it. A level above the maximum is never taken away.
- Enchantments that exclude each other in the game stack here: all four kinds of Protection, Sharpness with Smite and Bane
  of Arthropods, Infinity with Mending, Multishot with Piercing, Depth Strider with Frost Walker.
- Of a pile of books one is enchanted. The others go back into the inventory, or on the ground if it is full.
- Curses are never added.

In multiplayer both the server and the player need the mod.

## For servers and data packs

| Enchantment tag | What |
| --- | --- |
| `#maxenchant:beneficial` | What J puts on items. Add enchantments of other mods here. |
| `#maxenchant:stackable` | Enchantments that may be together on an item although they exclude each other in the game. |

To allow only some enchantments without a data pack, write `config/maxenchant.json` and run `/reload`:

```json
{ "whitelist": ["minecraft:unbreaking", "minecraft:fortune"] }
```

`"*"` stands for the whole tag. A file of version 1 works as it is.

## Building

`gradlew build` makes the jar in `build/libs` and plays through the tests in `src/gametest` on a server without a window.

## License

CC0-1.0
