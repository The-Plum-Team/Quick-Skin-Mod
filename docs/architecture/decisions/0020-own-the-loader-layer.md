# 0020. Own the loader layer instead of depending on Architectury API

Date: 2026-12-02

## Status

Accepted and implemented for every target: no artifact needs Architectury API, and only the
Forge 1.20.1 build still compiles against it. "What is left" lists what remains.

## Context

Quick Skin is one shared source built for Fabric, Forge and NeoForge. What differs between the
loaders reaches the common code through Architectury API, a separate mod every player and server
has to install beside Quick Skin, in the exact major each Minecraft version needs (thirteen
majors, 9 to 22, across the release matrix). The maintainer asked to stop depending on it: one
mod less to install, no waiting for its port to a new Minecraft version, and one party less in a
crash report.

What Quick Skin uses of it is small (production sources at master `573e5f68`):

| Use | Where | Size |
|---|---|---|
| Custom payloads: registering, sending, "can the peer receive" | `networking` module, the 1.20.1 and 1.20.4 overlays | about 75 registrations, every send |
| Game events | `CommonEvents`, `ClientEvents`, `KeybindRegistry`, `MenuIntegration`, `HudPreviewIntegration`, `SkinPreviewOverlay`, `FavouritesFanIntegration` | about 30 hooks (below) |
| Reload listener | `CapeTransparencyEvents` | 1 |
| Key mappings | `KeybindRegistry` | 2 keys |
| Environment | `ModNetworking` (`Platform.getEnv`) | 1 |
| Forge mod bus hand-over | `QuickSkinForge` (`EventBuses`) | 1 |

Events, server side: tick end, player join, quit, respawn (before 1.20.2) and dimension change,
command registration, server starting, stopping and stopped. Client side: tick end, client player
join, quit and respawn, HUD render, a screen being set (which the favourites fan may refuse),
screen initialised, screen render before and after, screen mouse click, release, drag and scroll
and screen key press (all before the screen, several of them consumable), raw key press, raw
mouse click and raw scroll (consumable). The NeoForge 26.1 overlay also carries a mixin that
repairs one of Architectury's own event bridges, which goes with it.

Two things carry the name Architectury. The API above is the runtime dependency. Architectury
Loom, its Gradle plugin and `@ExpectPlatform` are the build: they compile the Forge and NeoForge
artifacts, add nothing a player installs, and `@ExpectPlatform` leaves only Quick Skin's own
classes in the JAR. This decision is about the API.

### What Architectury puts on the wire

A client and a server of different Quick Skin versions must keep talking (the v1 channel family
is an immutable contract, and 3.x to 5.x servers and clients are in use), so whatever replaces
Architectury's networking must write and read exactly its bytes. Read from Architectury's
sources, branch by branch:

- **Minecraft 1.20.5 and later, Fabric and NeoForge** (Architectury 12 to 22). Each payload id is
  its own native custom payload. Architectury registers every type as a byte array
  (`NetworkAggregator.BufCustomPacketPayload`, `ByteBufCodecs.BYTE_ARRAY`) and decodes it with the
  mod's codec afterwards, so the body is **a VarInt length followed by the codec's bytes**, not
  the codec's bytes alone. Quick Skin registers no packet transformer, so nothing is split.
  `NetworkAggregator` is the same from the 1.20.6 branch to 26.1 but for renames; 26.2 and 26.3
  only drop the deprecated id-based overloads. On Fabric the registration is
  `PayloadTypeRegistry` plus the global receivers; on NeoForge it is
  `RegisterPayloadHandlersEvent` with `event.registrar(<payload namespace>).optional()`. That
  argument is NeoForge's channel **version**: released Quick Skin therefore negotiates its optional
  channels at version `quickskin`, and a NeoForge peer agrees on a channel only at the same
  version. "Can receive" is Fabric's `canSend` and NeoForge's `hasChannel`.
- **Before 1.20.5 on Fabric** (Architectury 9 and 11; 1.20.1 and 1.20.4). One Fabric channel per
  id carrying the raw buffer, nothing added.
- **Forge 1.20.1** (Architectury 9). Every mod's packets share one Forge event channel,
  `architectury:network` (version `1`, any version accepted): each packet is the payload id
  followed by the raw bytes. Which ids a peer receives is told inside that channel under the id
  `architectury:sync_ids` (the server sends its list at login, the client answers with its own);
  `canServerReceive` and `canPlayerReceive` read those lists. Forge allows one owner per channel
  name, so Quick Skin cannot register that channel itself while Architectury is installed for
  another mod.

## Decision

- Quick Skin talks to the loader through interfaces of its own, implemented once per loader in
  the loader projects with the loader's own API (Fabric API on Fabric, the event bus and payload
  registry on Forge and NeoForge). The loader project installs its implementation in its entry
  point, before the common initialisation runs; there is no fallback.
  - Networking is `LoaderNetwork`; handlers receive Quick Skin's own `PacketContext`.
  - Game events are lists of listeners: `ClientHooks` (client module `client-hooks`, with
    `ScreenWidgets` and the `ClientLoader` that also registers keys and reload listeners) and
    `ServerHooks` (`common`), on `Hook` and `HookResult` of `platform-api`. Feature code and the
    packaged harness register on them and name no loader's event.
- **A hook means on each loader what Architectury's event meant there**, because that is the
  behaviour released and tested: the first listener's answer that is not a pass decides; Fabric
  stops the game's handling for either interruption, Forge and NeoForge only for a false one;
  the raw key hook cannot stop anything. On Forge and NeoForge the listeners sit on the game bus
  at high priority, as Architectury's did. On Fabric the hooks come from Fabric API where it has
  an event at the same moment (ticks, HUD, commands, server stopping and stopped, screen render,
  scroll and key press) and from Quick Skin's own mixins (`com.quickskin.mod.fabric.mixin`, at
  the points Architectury injected) where it has not: players joining, leaving, respawning and changing
  dimension, server starting, the client's join, respawn and leave, a screen about to show, raw
  mouse and key input, and "screen built". That last one is not Fabric API's `AFTER_INIT`, which
  also runs after a resize that keeps the widgets and not after a screen rebuilds itself, so
  widgets added from it would double or go missing.
- **Two things deliberately differ from what Architectury did.**
  - The screen render hooks carry no partial tick: no listener read it and its type changes
    three times across the matrix.
  - From NeoForge 21.4 a client reload listener is registered in
    `AddClientReloadListenersEvent` through one listener of Quick Skin's that runs those
    registered afterwards. Architectury kept listeners for that event too, but Quick Skin
    registers its own during client setup, after the event, so with Architectury it was
    silently never registered on those versions (and NeoForge 26.1 refuses a late registration
    outright). The cape transparency cache is now cleared on a resource reload there as well.
- **Wire compatibility is kept.** Every implementation writes Architectury's bytes: the framed
  body from 1.20.5 (`WireFraming`, shared by all loaders of that era), the bare buffer on older
  Fabric, NeoForge's channel version `quickskin`, and Architectury's shared channel on Forge.
- **Forge 1.20.1 has two networks, chosen while the mod is constructed.** With the mod
  `architectury` loaded (another mod brought it) it owns `architectury:network`, so Quick Skin
  goes on sending through its `NetworkManager` (`ArchitecturyForgeNetwork`, the only class that
  touches Architectury). Without it `ForgeLoaderNetwork` registers that channel itself and
  speaks the same framing and the same `sync_ids` exchange, down to the client answering with
  the serverbound ids it knows, because Quick Skin's channel evidence was built on those lists.
  The JAR declares no dependency on Architectury, optional or otherwise.
- The build keeps Architectury Loom and its plugin. Replacing the toolchain of 39 artifacts is a
  separate decision and gives a player nothing.
- It lives inside Quick Skin. It moves to a library shared with the other Plum mods only once it
  has been released here, and then as a library relocated into each JAR (the rule for every
  bundled library), never as another mod to install and not inside the pinned mod-base kit,
  whose every change costs a kit release and a pin bump.
- **Architectury API is a build input of the Forge project alone.** Only
  `ArchitecturyForgeNetwork` compiles against it, as `modCompileOnly` of the Forge build:
  nothing of it is bundled or required at run time. No other project, module or the common
  assembly has it on any classpath, so a new import of it fails to compile.
- **The release matrix records it.** In schema 3 a runtime row's `architectury`
  (`{"kind": "maven", "version": ...}`) is optional, allowed only on a Forge row, and names the
  version that build compiles against; the matching `architectury_api_version_<version>` Gradle
  property exists only where a row carries one (today 1.20.1). No artifact's metadata may name
  Architectury: the manifest templates carry no such dependency, the FML metadata step refuses
  any dependency besides the loader and Minecraft, `matrix.py` rejects a matrix whose metadata
  declares one, and `verify_release.py` rejects a JAR whose manifest names it. The packaged
  runtime installs none and the publication lists none. Historical schema-2 matrices keep their
  contract, an Architectury version on every runtime row and in every manifest
  (`matrix.architectury_required`). The NeoForge `legacy26_1` overlay and the
  `compatibility_patch` it was routed by, which repaired Architectury's own event bridge on
  NeoForge 26.1 and 26.1.1, are gone.
- **No optional dependency on Forge either.** Declaring Architectury as an optional Forge
  dependency would only order the two mods' loading. It is not needed: Quick Skin decides its
  network while it is constructed by asking `ModList`, which lists every mod before any is
  constructed, and calls nothing of Architectury before its own common setup, by which time
  every mod has been constructed. The Forge mixed pairs passed in both modes without it.

## Verification

- Packaged scenarios with no Architectury installed anywhere, from the staged JARs: the
  complete release set (seven scenarios) on Fabric 1.20.1, Forge 1.20.1, Fabric 1.20.4 and both
  1.21.1 lanes; `phase0-smoke`, `propagation`, `session` and `feature-navigation` on every other
  Fabric and NeoForge lane from 1.20.6 to 26.3.
- Mixed pairs against the published 5.0.2 (which needs Architectury), in both directions: this
  build's server with a 5.0.2 client wearing a skin and a cape and this build's client
  watching, and a 5.0.2 server with this build's client wearing them and a 5.0.2 client
  watching. Run on NeoForge 1.21.1, 1.21.8 and 26.2, on Fabric 1.21.1, 1.21.4 and 1.21.11, and on
  Forge 1.20.1 in both of its modes. In every pair the skin reaches the server, the watcher
  downloads it and the cape shows.
- The packaged suite runs one build against itself and installs no Architectury. The optional-mod
  wave's `architectury` lane (`e2e/mod-compatibility-contract.json`) installs the newest
  Architectury API build of each target on the client and the server and runs the complete
  ordinary suite beside it; its `mod-compatibility` scenario fails unless Forge 1.20.1 routes
  through `ArchitecturyForgeNetwork`, every other loader keeps its own network and client loader,
  and the protocol negotiated over that route. Run locally: Forge 1.20.1 (`mod-compatibility`,
  `phase0-smoke`, `propagation`, `propagation-live`, all with Architectury's channel on the server
  and both clients) and Fabric 1.21.1 (`mod-compatibility`, `phase0-smoke`, `propagation`).
  Seven lanes are authored exclusions: NeoForge 26.1 and 26.1.1, where Architectury 20.0.4 cannot
  register its handlers, and the 26.1.2, 26.2 and NeoForge 26.3 lanes whose newest Architectury
  needs a newer loader or Fabric API than the matrix pins. A framing change is still not covered
  by CI: a change to a `LoaderNetwork` repeats the mixed pairs by hand.

## What is left

- The `architectury` lane's exclusions, once the matrix pins loaders and Fabric API recent
  enough for the newest Architectury builds (refresh with
  `e2e/update_mod_compatibility_lock.py --mod architectury`).
- Extracting the layer into a shared, relocated library for the other mods.

## Consequences

- Quick Skin owns per-loader glue for every Minecraft version it supports and must port it when
  a loader renames an event, the payload registry changes or a mixin target moves, where
  Architectury did that before. The mixin targets are strings: only a run of that version shows
  a wrong one, and each fails the start of the game rather than silently not firing.
- It does not make conflicts with other mods impossible: those come mostly from mixins, and
  Quick Skin still needs Fabric API on Fabric. It removes one required mod and one version
  constraint on every loader.
- Players who still have Architectury installed for other mods are unaffected; on Forge 1.20.1
  Quick Skin keeps using its channel there. One exception: on NeoForge 26.1 and 26.1.1 the
  Architectury 20.0.x builds cannot start (they were compiled against NeoForge 26.1.2's
  `BreakBlockEvent`), and until now Quick Skin's `legacy26_1` patch repaired that for every
  mod in the pack. A pack on those two NeoForge versions with another mod that needs
  Architectury now stops at Architectury's own startup, as it would without Quick Skin;
  NeoForge 26.1.2 or a fixed Architectury build is the way out. Quick Skin does not patch
  another mod's classes to keep a dependency it no longer has.
