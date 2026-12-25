![Stasis API](./docs/media/banner.png)

<p align="center">
<img src="https://img.shields.io/badge/Minecraft-1.21.1-3c8527?style=for-the-badge" alt="Minecraft 1.21.1">
<img src="https://img.shields.io/badge/NeoForge-Client_only-e8710a?style=for-the-badge" alt="NeoForge, client only">
<img src="https://img.shields.io/badge/Type-Library-7c3aed?style=for-the-badge" alt="Library">
</p>

> **Stasis API is a library for mods that draw on the screen.** You install it because a mod you want needs it, like
> **RetainUI**. On its own it changes nothing you can see: it lets those mods draw
> something once and repeat it from video memory until it changes, in place of drawing it again in every frame.

## 📦 Requirements

- 🟩 **Minecraft:** 1.21.1
- 🔶 **Loader:** NeoForge 21.1
- ☕ **Java:** 21, which the official launcher already brings
- 🖥️ **Where:** only on your client. You can join any server with it.

## ⚡ What it gives those mods

- 🖌️ **Nothing new to learn.** They draw with vanilla's `GuiGraphics`, as always: sprites, fills, gradients, text and
  items, with any font or pose.
- 📦 **Fewer draw calls.** A widget goes out in one, with up to eight textures in it. Vanilla makes one for almost every
  sprite, item and piece of text.
- 🔔 **Drawn when it changes.** A widget says which values it shows. They are looked at once per tick, and it is only
  drawn anew if one is different.
- 🌳 **Trees of widgets.** A change in one leaves the others as they are.
- 🧩 **Layers of the HUD.** Ticks, the size of the window and resource reloads are looked after.

## 👀 It looks the same

- ✅ Same position, depth, transparency, tint and light as vanilla's own drawing.
- ✅ Items that glint or have a renderer of their own, like shields and chests, stay live, in their place among the rest.
- ✅ What cannot be repeated is drawn in every frame, as without Stasis.

<!-- publish:off -->

## Using it in a mod

[RetainUI](https://github.com/bichal/RetainUI) is built on it.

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
