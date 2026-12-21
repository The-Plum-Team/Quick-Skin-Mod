# Compatibility notes

These checks used local builds from the Quick Skin 5.1.0 development branch. Results are
specific to the loaders, mod versions and features tested.

## Figura

Figura 0.1.6 was tested with Quick Skin 5.1.0 in local worlds and on dedicated
servers. The server and its two clients used the same loader. Both clients ran Figura
and Quick Skin. Only the first player equipped a local avatar.

| Minecraft | Loader | Fabric API |
| --- | --- | --- |
| 1.20.1 | Fabric 0.17.3 | 0.92.6 |
| 1.20.1 | Forge 47.4.9 | — |
| 1.21.1 | Fabric 0.16.9 | 0.110.0 |
| 1.21.1 | NeoForge 21.1.77 | — |

For each case, change between a 64×64 skin, a 128×128 skin, a slim skin and a skin
with a translucent torso. Check the first-person hand, third person, inventory, HUD,
Quick Skin menu and the other player's view. Leave the avatar equipped between changes.

| Local avatar | Result |
| --- | --- |
| No avatar | The new skin appeared on the player, including the hand. |
| An extra part with the avatar's own texture | The part kept its texture while the underlying skin changed. |
| An extra part using `setPrimaryTexture("SKIN")` | The part picked up the changed skin. |
| A replacement body with its own texture | The replacement kept its texture. Hiding the vanilla player also hid its hand. |
| A replacement body using `SKIN` | Its texture changed without reloading the avatar. A first-person hand needs a visible arm. |
| A script hiding the vanilla right arm and sleeve | The arm and sleeve stayed hidden. |

The other player saw the changed skin in all six cases. On Fabric and NeoForge 1.21.1,
a placed head and a head item with the player's profile also changed texture.
Figura handles avatar uploads and sharing. These checks used local files and did not
test a cloud upload or a second player's downloaded avatar.

The wardrobe and the standalone vanilla preview use a separate model. They may omit an
avatar's geometry or scripts. Allow the skin-change animation to finish before comparing
textures. A tall avatar can extend beyond the HUD's top margin. Move the preview down
in the editor or select a bottom corner.

Forge 47.4.9 logged errors while inspecting Lua classes, including in a control world
with Figura alone. The scripts still ran. Fabric 1.20.1 also logged a local variable
table warning from a Figura mixin. In a separate mixed-loader check, the Forge client
joined a Fabric 1.20.1 server without negotiating Quick Skin, so it missed remote
changes. Use the same loader on both sides to reproduce the table.

With Customizable Player Models 0.6.27a also installed, we repeated the local check
on all four combinations of Minecraft and loader in the table. A PNG carrying an embedded
CPM model kept its custom pose while Figura added an extra part. A Figura avatar that
hid the vanilla body showed its own geometry. Its `SKIN` texture switched with the
selected PNG when we changed back to a normal skin.

On Forge 47.4.9 the event bus also logged five class lookup errors on CPM's background
thread while loading the embedded model. The same errors appeared with the previous
Quick Skin build on the same world and PNG. Both builds displayed the model. Loading
a separate `.cpmmodel` file through CPM without Quick Skin used another path and produced no such
errors.

For the pause menu check with Figura 0.1.5 on Fabric 1.20.1, install both mods,
join a world, press Escape and locate the rotation control. It used to overlap Figura's button. The control now moves to a free
position when another widget occupies its usual spot. Both were accessible in the retest.
See [Figura's model documentation](https://wiki.figuramc.org/index.php/Blockbench)
and [the compatibility report](https://github.com/The-Plum-Team/Quick-Skin-Mod/issues/2140).

## CPM before joining a world

With CPM 0.6.27a, the test model appeared in the skin menu and on the title screen
without joining a world. We checked Fabric and Forge 1.20.1, then Fabric and NeoForge
1.21.1. Selecting a regular skin restored the ordinary preview in all four launches.
The local `.cpmmodel` used the repository's own
[106-byte model definition](../../modules/image-core/src/test/resources/cpm/README.txt).
It deliberately hides the head and moves the limbs away from the torso.

CPM models can extend outside the standard player box. In this example the legs
overlapped the confirmation button. In **Settings › Interface**, enable moving and
resizing previews. Scroll down over the model to shrink it, then drag it up with the
left mouse button. Repeat on the title screen if needed. The title and skin menu
keep separate sizes and positions after you turn editing off.

## Ears and skin transparency

Ears stores extra information in the opacity of body pixels. With Ears installed,
Quick Skin preserves the imported file's alpha channel and lets Ears control which
parts are opaque. The transparency setting is locked. A translucent sleeve or a hole
in the base layer of an ordinary skin can therefore look solid.

On Fabric 1.20.1 with Ears 1.4.7, a test skin kept the same 4,096 pixels when
processed through the file and link import paths. Ears read the tall ears and the
tail from both results. The local player, an observer and a player who joined after
the change all saw the features. The two general tests that assume ordinary alpha
handling (`full` and `server-policy`) failed with Ears on both the original and the
updated build. The same tests passed on both builds without Ears.

## Essential

Quick Skin defers to Essential's own preview by default. If a pack hides that model, enable
the Quick Skin preview with Essential in **Settings › Interface** and allow the relevant
title or pause preview. Leaving both models enabled can show two characters.

The title screen with Essential 1.4.1.1 on Forge 47.4.9, Minecraft 1.20.1, was checked at
1280×720 with GUI scales 2 and 3. The extra preview fits next to Essential's controls at
both scales. A second check added FancyMenu 3.9.14, Konkrete 1.8.0 and Melody 1.0.3
with the default layout. The opt-in model appeared at the title screen and in the
singleplayer pause menu. Packs that replace the entire menu may change this layout.

## Geyser and Floodgate

[The join report](https://github.com/The-Plum-Team/Quick-Skin-Mod/issues/2137) is still
unconfirmed. Two dedicated servers used Minecraft Java 26.3, Fabric Loader 0.19.5, Fabric
API 0.160.6, Geyser-Fabric 2.12.1 build 1277 and Floodgate-Fabric 2.2.7 build 69. The
second server also had Quick Skin 5.1.0. Neither installation required Architectury.
The same Java client without Quick Skin joined both.
An initial RakNet list query returned Bedrock 26.60 with and without Quick Skin.
Geyser warned about disabled NetherNet in both runs.

We repeated the comparison with `bedrock.transport` set to `nethernet` and built-in
signaling bound to loopback. A local `GET /v1/join` returned HTTP 200 on both servers.

| Bedrock discovery | Without Quick Skin | With Quick Skin |
| --- | --- | --- |
| Advertised version and protocol | 26.60, 2225 | 26.60, 2225 |
| Players before the Java client joined | 0 / 4 | 0 / 4 |
| Players while the Java client was in the world | 1 / 4 | 1 / 4 |
| Players after the Java client disconnected | 0 / 4 | 0 / 4 |

With `online-mode=true` and Floodgate authentication, we compared startup and
discovery in three configurations. The server without Quick Skin and the two
servers with `shareAccountSkinWithVanillaClients` off and on all returned HTTP 200
with the same version and protocol. These checks stopped at discovery.

On two offline-mode servers we also joined with two Java clients, one with Quick
Skin and one without. With account sharing both off and on, the first client could
switch from a local 128×128 skin to a 64×64 skin. The second kept seeing the default
Minecraft appearance. When that player rejoined with Quick Skin on a fresh install,
they saw the 64×64 skin and the subsequent switch back to HD. The player count on
the NetherNet endpoint tracked the joins and disconnects. Name lookup stayed off
throughout, and neither client uploaded a skin to an account.

Discovery does not complete a Bedrock login. Neither loopback server could use public STUN
discovery. To finish the test, use a supported Bedrock client to sign in, spawn, play and
reconnect with the same transport on both servers. If only one fails, record the disconnect
reason and matching client, Geyser and server logs. See [Geyser setup](https://geysermc.org/wiki/geyser/setup/)
and [Preparing for NetherNet](https://geysermc.org/blog/preparing-for-nethernet).

A Bedrock client cannot run the Java Quick Skin mod. It cannot receive the mod's custom
appearance data. Quick Skin skips its installation notice for the standard Floodgate UUID
range. Proxies and custom UUID mappings were outside this test.

## Account skins on offline servers

On a local Fabric 1.20.1 server with both
[sharing switches](../../README.md#showing-an-uploaded-account-skin-to-players-without-quick-skin)
enabled, a client sent the notification that follows a successful upload. A second Fabric
client without Quick Skin saw the stationary player's default skin change to the matching
public account skin without reconnecting. The name lookup, signed texture retrieval and
observer refresh used the normal code. The upload was simulated. No account was changed.

The first run also showed why the server must send the head angle when refreshing the
entity. Without that packet, the head faced backwards until the player moved. In the
retest the head kept its direction.

## Bedrock classic skins

Use a classic skin file you own or have permission to reuse. Follow the
[import instructions](../../README.md#using-quick-skin) for a PNG in the usual Java UV layout.
A 128×128 file must use that layout at twice the resolution. A model with extra geometry
cannot be reconstructed from a PNG alone.

For [the Bedrock import request](https://github.com/The-Plum-Team/Quick-Skin-Mod/issues/2141),
keep ordinary file import. The [Minecraft EULA](https://www.minecraft.net/en-us/eula)
distinguishes content you create from Minecraft and Marketplace content. Quick Skin can
send a texture to other people. We do not infer permission to redistribute an asset from
a purchase or a public download link. These boundaries describe what Quick Skin supports.

| Possible source | Decision |
| --- | --- |
| Your own classic PNG | Supported. Pick the PNG and check the preview and arm width before confirming. |
| A local skin pack | [Microsoft's format](https://learn.microsoft.com/en-us/minecraft/creator/documents/packagingaskinpack?view=minecraft-bedrock-stable) lists PNG files in `skins.json`. Use the original texture from a pack you authored or are allowed to reuse. Quick Skin does not open archives or extract Marketplace assets. |
| A gamertag | [Floodgate](https://geysermc.org/wiki/floodgate/features/) can convert a skin for Java. [Geyser's lookup](https://geysermc.org/wiki/api/api.geysermc.org/global-api-web-api-skin-controller-get-skin/) only covers a previously converted skin. Its availability does not establish a right to reuse it, so there is no lookup in Quick Skin. |
| Direct Xbox integration | Excluded. Account access would require a separate authentication and [data handling review](https://learn.microsoft.com/en-us/gaming/gdk/docs/store/policies/pc/live-policies-pc?view=gdk-2604). The classic Java skin format cannot represent arbitrary Character Creator geometry. |

## JourneyMap and Xaero's maps

The [map icon request](https://github.com/The-Plum-Team/Quick-Skin-Mod/issues/2132)
concerns JourneyMap 6. To check a change live, join a dedicated Quick Skin server
with two Quick Skin clients. Keep the observing player's full map open while the
other player switches skins. Compare the face there and on the minimap with the
player in the world. Enable player icons if the map uses dots or arrows.

| Minecraft | Loader | Observing client's map | Result |
| --- | --- | --- | --- |
| 1.20.1 | Forge | JourneyMap 6.0.7 | A 128×128 skin changed to a slim skin on the open map. The minimap also followed a transparent skin. |
| 1.20.1 | Fabric | JourneyMap 6.0.7 | A returning player who installed Quick Skin gained the new face. Both maps showed the hat layer and the change to HD. |
| 1.21.1 | NeoForge | JourneyMap 6.0.9 | Both maps showed the new face with the hat layer. |
| 1.21.1 | NeoForge | Xaero's Minimap 26.6.0 and World Map 1.47.0 | Both maps changed from a 64×64 face to the HD face. The radar used Display Icons set to Always. |
| 1.21.8 | Fabric | JourneyMap 6.0.0-beta.52 | Both maps picked up the hat layer. The minimap then picked up the HD skin. |

The hat test used a pattern with two cyan shades over a blue face. All three
colours appeared in the icons. The observer stayed connected during each change.
These checks cover nearby players represented by face icons. Each map controls
its local position marker and whether it shows distant players.

The older [JourneyMap 5.10.3 for Forge 1.20.1](https://www.curseforge.com/minecraft/mc-mods/journeymap/files/5789363)
uses a different face lookup. Even with player icons enabled it kept its own
face through a skin change. Use JourneyMap 6 for Quick Skin faces.

## Distant Friends

For [Distant Friends and CPM](https://github.com/The-Plum-Team/Quick-Skin-Mod/issues/2145),
the supported case is a mob with the UUID of a player whose Quick Skin texture is
available on the client.

Distant Friends 0.5.5 was tested on dedicated Minecraft 1.20.1 servers running Fabric
0.17.3 and Forge 47.4.9. Each had two Quick Skin clients, one with Customizable Player
Models 0.6.27a and one without. Spawn a friend with the connected player's game profile
and two controls with a zero UUID. Change the skin while both clients watch. A 64×64
skin, an HD skin, a slim skin and a skin with a translucent torso all appeared on the
matching friend. The controls kept their own fallback. An unsigned texture property
on one of the controls did not yield a usable custom skin.

Minecraft 1.20.1 previously showed the account texture or the default skin. With CPM,
a 128×128 skin could be rejected by vanilla's legacy size check, followed by an HTTP
request for a local file. The two 1.20.1 renderers now reuse the loaded texture.

We repeated the two-client test with Distant Friends 0.9.5 on Fabric 0.16.9 and
NeoForge 21.1.77 for Minecraft 1.21.1. The NeoForge client with CPM initially lost the
HD texture. Its skin lookup now shares the same file bridge and cache as the common
lookup. On both loaders the matching friend, placed heads and held head item followed
the player's changes, including the 128×128 skin. A creeper head stayed unchanged.

For the NeoForge reconnect check, the second client started with only its own skin.
It received the first player's HD skin over the network. A subsequent PNG carrying
an embedded CPM model changed the player's geometry and the friend's texture. The
friend kept its own geometry. Changing back to a normal skin cleared the player's
model.

**Fictional names.** Leave the assignment of custom mob models to Distant Friends and
CPM. Distant Friends owns the entity and its renderer. NPCs with a zero UUID share
that ID, and a display name is not a stable player identity. Quick Skin does not assign
a player model to an arbitrary name. See the Distant Friends sources for
[1.20.1](https://github.com/Mrbysco/DistantFriends/tree/8e0704847c598e73146cd308a48fcc7bc9e1bfb2)
and [1.21.1](https://github.com/Mrbysco/DistantFriends/tree/dae966bc48f571b9d89edef2768af5f3d3c1f8bf).

## Player heads on Minecraft 1.20.1

Place three player heads with the same online player's UUID. Give the first just the
UUID, the second both UUID and name, and the third a profile with texture data.
Keep a head item in the hotbar. On an offline-mode server the client can look up the
second profile by name and receive a different account. The renderer uses the supplied
UUID for that draw when a Quick Skin texture is available. The saved owner stays intact.

On both 1.20.1 setups above, the three heads and the held item followed the skin on both
clients. Changing one owner to a second player updated just that head. Replacing another
with a creeper head left the creeper texture intact through subsequent skin changes.

## Curios and Elytra Slot

With a cosmetic back slot enabled, open the wardrobe in the skin menu and move a pair
of elytra into that slot. Check the wearer in third person and from a second client.
Remove the elytra and put them back. Both players should see the wings disappear and
return. The item moves to Curios' cosmetic inventory and leaves the equipment slot free.

| Minecraft | Loader | Curios | Elytra Slot | Caelus |
| --- | --- | --- | --- | --- |
| 1.20.1 | Forge 47.4.9 | 5.14.1 | 6.4.4 | 3.2.0 |
| 1.21.1 | NeoForge 21.1.267 | 9.6.1 | 9.0.2 | 7.0.1 |
| 1.21.4 | NeoForge 21.4.156 | 10.0.1 | 10.0.1 | 8.0.1 |
| 1.21.5 | NeoForge 21.5.82 | 11.0.1.1 | 10.0.1 | 8.0.1 |

The wearer and a second player saw the wings disappear and return on all four versions.
In the 1.20.1 survival test, the server recorded gliding only when functional elytra
were equipped. Toggling outer skin layers preserved the wings
and the armour from Cosmetic Armor Reworked 1.20.1-v1a. Both players saw the selected
poses with Entity Model Features 3.3.16, Entity Texture Features 7.2.9, Fresh Animations
1.11.2 and Player Extension 1.1.

On the 1.21.4 setup, configure the back slot **before starting the server**. After
`/reload`, Curios 10.0.1 returned an empty slot list and no player inventory. The same
sequence occurred on the control server without Quick Skin. Check the slot in Curios
itself if it is missing in the wardrobe.

## Entity Texture Features

With ETF 7.2.11 on NeoForge 21.0.167 (Minecraft 1.21) and 21.1.77 (1.21.1), join a
world, switch to third person and open the immersive skin menu. Check the client log
after joining. The title screen alone did not reproduce the problem.

On both versions, Quick Skin 5.0.3 logged an `InvalidMixinException` for the missing
`checkTexture` method in `EtfPlayerTextureMixin`. The client stayed connected but the
integration failed to load. Repeating the test with Quick Skin 5.1.0 and the same ETF
file, or with Quick Skin 5.0.3 alone, produced no such error. ETF's asynchronous loader
and its older `checkTexture(boolean)` entry point must both remain optional.

## Create: Chromeware

Tested Chromeware 1.4.3 on two dedicated offline-mode servers, each with two Quick Skin
clients. The first ran Forge 47.4.12 on Minecraft 1.20.1 with Create 6.0.8. The second ran
NeoForge 21.1.267 on 1.21.1 with Create 6.0.10. On Forge 47.4.9 the same mod set failed to
start in Chromeware's `UseReachMixin`. Use the tested Forge build for this combination.

Choose different Quick Skin appearances, place two empty Body Pods and slot a fresh Relic
on each player. Use Chromeware's `chrome engram store` and `chrome engram enter` commands to
move each mind into the other body, then repeat with the original bodies. With Chromeware's
default account swap setting, both clients saw the correct appearances after each exchange,
including in third person and on the HUD. A second NeoForge check with slim arms and a
pink cape confirmed that arm width followed the body while the cape stayed with its wearer.
The swapped skin also remained visible after its owner disconnected and when the wearer
rejoined from a fresh client installation while the owner was away.

Chromeware supplies the body's profile. Without an available skin for that profile, expect
Chromeware's fallback. A clone's new UUID cannot safely be associated with a player by name.

## NeoForge 1.21.1 startup

[Report #2235](https://github.com/The-Plum-Team/Quick-Skin-Mod/issues/2235) contains several
failures. In Quick Skin 5.0.2, client receiver registration called Architectury's
`NetworkManager.registerReceiver`. Its `EventBusesHooks.whenAvailable` reported that
Architectury was unavailable. The same crash report shows duplicate registrations from
Accessories, Xaero's Minimap and XaeroLib during common setup. The stack traces do not
establish which event or mod caused repeated registration.

Four configurations reached the title screen on NeoForge 21.1.267. The first ran without
Quick Skin. The others used an existing local 3.1.1 build, a build from the
[5.0.2 tag](https://github.com/The-Plum-Team/Quick-Skin-Mod/tree/mc1.21.1-v5.0.2)
and the development build. All four used Architectury 13.0.11, owo-lib
0.12.15.6-beta.1, Accessories 1.1.0-beta.48, Xaero's Minimap 26.6.0 and XaeroLib 1.7.3.
All four also reached the title screen with Connector 2.0.0-beta.17, Forgified Fabric
API 0.116.15+2.3.5, ModernFix 5.27.24, FerriteCore 7.0.3, Continuity 3.0.0+1.21.neoforge
and Sodium 0.8.13 added.

### Reproducing the duplicate registrations

On a disposable profile with the first mod set, an early resource reload failure reproduced
all four exception messages from the report. The test pack used format 34 and supplied an
invalid particle definition in `assets/minecraft/particles/flame.json` (a number in the
`textures` field where the game expects an array). No other resources were required.

| Quick Skin | After the failed particle load and automatic retry |
| --- | --- |
| Absent | Accessories `ScreenOpen`, `xaerominimap:main` and `xaerolib:main` registered twice. |
| 3.1.1 and 5.0.2 | The same three errors plus the unavailable Architectury bus at `ClientNetworking.java:23`. All four exception messages matched the attached crash report. |
| Development build | The same three duplicate registrations as the run without Quick Skin. |

The table compares runs with the default 16 available processors. In additional runs
with the JVM limited to three processors, the set of failures in the final crash report
varied. In one of these runs, a registration failure appeared only in the full client log.
The early retry still repeated common setup. The reported workaround of going back to
3.1.1 did not prevent that retry in this test.

The logs show common setup starting, Minecraft dropping the failing pack, then a second
resource reload and another common setup. In FML 4.0.45, `ModLoader.cancelLoading` clears
the loaded mod list on failure. Architectury 13.0.11 looks for its bus in that list. A
failure there can be secondary even when the Architectury jar is present. Quick Skin has
used its [own loader integration](decisions/0020-own-the-loader-layer.md)
since 5.0.3. As a timing control, a later shader reload failure with the same combinations
caused a second resource reload without repeating common setup. In a separate control,
the early failure on NeoForge alone led to a duplicate vanilla cauldron registration.
Adding Architectury alone, with 5.0.2 or with the development build gave the same
cauldron error.

The triggering error in the original pack is unknown. To diagnose it, keep the full
`latest.log` from the failing launch and look for the **first** resource-loading exception,
before the duplicate messages. In particular, check for `Caught error loading resourcepacks`
and two passes through resource loading. Retry with optional resource packs disabled and
compare with the same mod set. The particle file above is one way to reproduce the sequence.
The original pack may have had a different trigger.
