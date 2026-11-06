# Stasis API

Zero-allocation retained-mode UI framework for NeoForge: persistent native VBO/VAO geometry, hierarchical dirty-flag invalidation, and a host-agnostic widget/extension API. Headless — Stasis draws nothing on its own; [RetainUI](https://github.com/bichal/RetainUI) and other mods build on it.

---

## ✨ Features

| Feature | What it does |
|---|---|
| **Native geometry** | Quad data lives in off-heap `ByteBuffer`s (`NativeBufferPool`) and persistent VBOs (`GpuBuffer`/`QuadMesh`) — no per-frame `new`, no GC pauses |
| **Dirty-flag hierarchy** | `StasisNode`/`StasisGroup` propagate `CONTENT`/`LAYOUT` invalidation upward without re-baking clean siblings |
| **Zero-boxing triggers** | `Invalidator.ofInt`/`ofFloat` poll primitive state once per tick and mark a node dirty only on real change |
| **Text baking** | `StasisText` bakes a string into persistent quads via a host-supplied `GlyphBaker`, re-baked only on content/style change |
| **Extension API** | `StasisApi`/`StasisExtensionPoint` let third-party mods contribute widgets into a host's tree with no shared mutable state |

## 📋 Requirements

| | |
|---|---|
| **Minecraft** | 1.21.1 |
| **Loader** | NeoForge 21.1.x |
| **Java** | 21+ |

<!-- publish:off -->

## Building

Clone [BichalBuildLogic](https://github.com/bichal/BichalBuildLogic) next to Stasis as `bichal-build-logic`:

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
