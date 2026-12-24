# Stasis API

A library for HUDs that are drawn once and repeated from video memory until something in them changes. You draw with
vanilla's `GuiGraphics`, as always; Stasis decides when. On its own it draws nothing: [RetainUI](https://github.com/bichal/RetainUI)
is built on it.

---

## ✨ Features

| Feature | What it does |
|---|---|
| **Draw with `GuiGraphics`** | Sprites, blits, fills, gradients, text and items, with any font, style or pose, are taken down as quads. No vertex formats, texture bindings or buffer offsets to learn |
| **One draw call** | A widget goes out in a single call, with up to eight textures in it. Vanilla makes one per sprite, item and piece of text |
| **Triggers** | `Invalidator.ofInt`, `ofFloat` and `of` look at a value once per tick, and the widget is only drawn anew if it is another |
| **Trees** | `StasisGroup` places widgets. A change in one leaves the others as they are |
| **Looks the same** | Same pose, depth, blending, tint and light as vanilla's own drawing |
| **Items that glint** | Enchanted ones, chests, shields and others that code of their own draws stay live, in their place among what is repeated |
| **Never in the way** | What cannot be repeated is drawn every frame instead: entities, scissors, or anything at all under a resource pack with its own GUI shaders |

## 📋 Requirements

| | |
|---|---|
| **Minecraft** | 1.21.1 |
| **Loader** | NeoForge 21.1.x |
| **Java** | 21+ |
| **Side** | Client only |

<!-- publish:off -->

## Using it in a mod

```toml
# mod.stonecutter.properties.toml
[depends_on.stasis]
version = "0.1.0"
version_range = "[0.1.0,)"
artifact = "net.bichal.mods:stasis-{mc}"
maven = "https://bichal.github.io/StasisAPI/maven"
```

A widget says what it shows and when that changes. As a layer of the HUD it needs nothing else: the ticks, the size of
the window and resource reloads are looked after.

```java
final class Coins extends StasisWidget {
    Coins() {
        bindTrigger(Invalidator.ofInt(Wallet::coins, DirtyFlag.CONTENT));
    }

    @Override
    protected void bake(GuiGraphics graphics) {
        graphics.blitSprite(COIN, 4, 4, 9, 9);
        graphics.drawString(Minecraft.getInstance().font, "x" + Wallet.coins(), 15, 4, 0xFFFFFFFF);
    }
}

modBus.addListener(RegisterGuiLayersEvent.class,
        event -> event.registerAbove(VanillaGuiLayers.HOTBAR, id, new StasisLayer(Coins::new)));
```

| Class | For |
|---|---|
| `StasisLayer` | a tree as a layer of the HUD |
| `StasisWidget`, `StasisText`, `StasisGroup` | what is in the tree |
| `Invalidator` | when to draw it anew. `markDirty` does it by hand |
| `Recording` | repeating any `GuiGraphics` code, for whoever keeps track of the changes |

Code that calls OpenGL itself is the one thing Stasis cannot notice. Have it call `Recording.refuse(reason)` first.

## Building

Clone [BichalBuildLogic](https://github.com/bichal/BichalBuildLogic) next to StasisAPI as `bichal-build-logic`:

```bash
git clone https://github.com/bichal/BichalBuildLogic.git bichal-build-logic
cd StasisAPI && ./gradlew buildAndCollect
```

## Releasing

This README is also the description on Modrinth and CurseForge (everything outside `publish:off` blocks). Add
`docs/changelogs/<version>.md`, set `version` under `[mod]`, then `bichal release stasis --push`.

<!-- bichal:license -->
## License

| Content | License |
|---|---|
| Source code | [AGPL-3.0](https://www.gnu.org/licenses/agpl-3.0.html), see [`LICENSE-AGPL`](./LICENSE-AGPL) |
| Artwork, branding and documentation | [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/), see [`LICENSE-CC`](./LICENSE-CC) |

**Source code:** you may study, modify and redistribute it under the AGPL; if you run a modified version as a network service, its source must be available to that service's users.

**Artwork:** credit Bichal, no commercial use without permission, and share derivatives under the same license.

See [`LICENSE`](./LICENSE) for the full summary.
<!-- /bichal:license -->

<!-- publish:on -->

---

<!-- bichal:footer -->
Code: **AGPL-3.0** · Art: **CC BY-NC-SA 4.0** · Made by **Bichal**
<!-- /bichal:footer -->
