# 0012. Share uploaded account skins with unmodded players

Date: 2026-10-06

## Status

Accepted. Amends [ADR 0011](0011-show-quick-skin-appearances-only-to-quick-skin-clients.md).

## Context

ADR 0011 kept every Quick Skin appearance on the Quick Skin protocol and named the closest viable
extension: refresh the signed vanilla profile after a player uploads a skin to their own Mojang
account. Issue #2052 asked for that route: a server running Quick Skin should let players without
the mod see a Quick Skin player's skin. The maintainer authorised revisiting ADR 0011 for it.

The limits that ADR 0011 recorded still hold for every target in the release matrix. An unmodded
client renders another player's skin only from a `textures` property that Mojang signed and that
points at a Mojang texture host. Only Mojang can produce that property, for a skin stored on a
Mojang account, in the standard 64x64 or legacy 64x32 layout with the classic or slim model.
An offline-mode server does not authenticate players with Mojang at login. A backend behind
BungeeCord or Velocity can receive signed properties when the proxy authenticates a player
and forwards them. The backend runs with `online-mode=false`. If players can connect directly,
it cannot distinguish genuine forwarding from an invented identity. Only the proxy can
vouch for that identity. Custom capes, HD skins and CPM models cannot be delivered this way.

Online mode alone does not prove that the profiles are Mojang's either. authlib can be pointed at
another Yggdrasil service through the `minecraft.api.*` system properties, and the authlib-injector
Java agent rewrites Mojang's URLs and adds its own signing key (Ely.by, LittleSkin, Drasl and
similar services). Their profile ids are not Mojang account ids, and some let users choose their
id, so a lookup of that id on Mojang's session server could return another person's account skin.

Quick Skin already uploads a skin to the player's own account (Upload to Mojang). Until now other
players saw the new account skin only after the uploader rejoined, because the server keeps the
profile it received at login and an unmodded client keeps the player-info entry, and the entity
keeps the entry it resolved first.

## Decision

Servers may opt in to sharing uploaded account skins with players who do not run Quick Skin. The
server option `shareAccountSkinWithVanillaClients` in `quickskin-server.json` is off by default.

- Quick Skin never uploads a skin by itself. After an explicit, successful Upload to Mojang the
  client sends `quickskin:account_skin_changed` to the server, only on a negotiated v2 session
  that advertises the new optional capability `account-skin-refresh` (bit 4). Older peers never
  negotiate it and are unaffected.
- By default a server ignores offline-mode reports. An operator can also opt into
  `shareOfflineAccountSkinsByName`. This needs both switches, including on proxy backends.
  It is a public cosmetic lookup with no ownership guarantee. Resolve the name of the exact
  connected session through `https://api.mojang.com/users/profiles/minecraft/<name>`.
  Require the same name in the lookup, the profile and the signed data. Use the resolved id
  only for the public lookup and signature-bound payload checks. Keep the offline session's
  UUID and profile cache unchanged. If an offline profile initially has no textures, keep
  polling after the first result because it may still be the player's previous skin.
- With sharing disabled, or with a custom authentication environment, no lookup runs.
  The server checks the running JVM through
  authlib's environment parser and every `minecraft.api.*` property (only an explicit `PROD`
  environment is accepted), any `authlibinjector.*` property, an authlib-injector `-javaagent`
  argument or its loaded agent class, and a session-server URL that no longer names
  `sessionserver.mojang.com` over HTTPS (an agent rewrote it). On such a server no profile id is
  ever sent to Mojang.
- Signatures are checked against Mojang's own published profile property keys (from
  `api.minecraftservices.com/publickeys`, built into `TexturesSignatureVerifier`), never against
  the keys the running authlib trusts, which authlib-injector extends. The report is refused when
  the textures the player currently carries (from login) are signed by anyone else; a player
  without signed textures is accepted, because the environment check above already holds. The
  fetched textures must verify too, and Mojang's name for the profile must equal the connected
  player's name. Every refusal is logged. If Mojang starts signing with a key that is not built in,
  sharing fails closed until the key is added.
- Otherwise `AccountSkinShareService` (`server-appearance`) reads the player's profile from
  `https://sessionserver.mojang.com/session/minecraft/profile/<id>?unsigned=false` on one bounded
  daemon worker, never on the server thread. The request is anonymous and carries no token or
  key. Lookups are paced by a server-wide token bucket (one every two seconds, burst of ten); a
  player starts at most one round every thirty seconds and a report during a round re-arms one
  more. The default first check is after 500 ms. Up to twelve short retries are separated by
  `accountSkinPollSeconds` (2 by default, clamped to 2–10), then 30 and 60 seconds. Setting it
  to 0 restores the previous six-attempt schedule. Both lookups spend the same token budget.
  The server honours `Retry-After` and stops once the signed skin has changed from the
  current profile. Responses are bounded to 64 KiB and must be strict JSON naming the requested
  profile, with exactly one signed `textures` property whose payload names the same profile.
- On the server thread the composition root (`AccountSkinProfileTarget` in `common`) replaces the
  exact session's `textures` property by building a new `GameProfile` and installing it through a
  `Player.gameProfile` accessor, on every version: from Minecraft 1.21.9 profiles are immutable
  records, and before that the property map must not be edited while a network thread may still
  be encoding a queued player-info packet that holds it. Before 1.20.2 the profile cache entry
  that skulls read is the login profile itself, so it is replaced too; later versions resolve
  skulls through the session server or cache only names. Offline name matches always skip the
  cache update. It then sends each online player who
  does not run Quick Skin a player-info removal and the initialising player-info update, and for
  those who track the player a new entity pairing through the `ChunkMap` tracker. Send the
  current head angle as well so a stationary player still faces the right way. A spectator
  who watches through the player's eyes needs a camera packet to follow the new entity.
  Quick Skin observers and the uploader keep their existing view. Players who join later
  read the updated profile from the ordinary join packets.
- The client reports the upload from the upload's own success path, so closing the dialog while
  the upload runs does not lose the report. The server sends, with its synchronized
  configuration, what unmodded players will see. The `accountSkinVisibility` value is
  `shared` for enabled Mojang sessions and explicitly enabled offline name lookups,
  `after_rejoin` for Mojang sessions with sharing off and `unavailable` for other offline
  sessions or custom authentication. The server computes this value
  for every sync and never stored in `quickskin-server.json`. The upload dialog shows the matching
  text, and a neutral one when the server did not say.

A third-party signing service stays excluded: it would upload players' skins to someone else's
account and needs an operator key. That would require another decision record.

## Consequences

- Synchronization between Quick Skin clients is unchanged, and so is everything a server does
  while the option is off.
- Unmodded observers see the player's Mojang account skin, which is the uploaded skin, not
  necessarily the skin currently selected in Quick Skin. Capes, HD skins and CPM models remain
  visible only to Quick Skin clients.
- An enabled server makes anonymous HTTPS requests to Mojang's session server. Offline name
  matching also sends the player's name to Mojang. A rate-limited or failing lookup delays
  or skips the refresh.
- An unmodded observer briefly loses and regains the player in its tab list and world when the
  refresh arrives.
- Skin-changing server mods and plugins (SkinsRestorer and similar) replace the `textures`
  property themselves. An explicit upload report overrides their skin with the account skin for
  unmodded observers until the plugin applies its own skin again, for example on the next join.
  Operators who want such a plugin to stay authoritative should leave the option off.
- Vanish mods: the refresh is sent through each observer's ordinary connection, so a vanish mod
  that filters player-info and entity packets per receiver (the usual implementation) keeps
  hiding the player. The entity re-pairing goes only to observers whose tracker already sees the
  player. Vanilla keeps no per-observer record of tab-list entries, so the player-info re-addition
  cannot be limited to observers that already list the player without intercepting every outgoing
  packet; a vanish mod that hides a player once and then relies on nothing re-adding it could
  reveal that player to unmodded observers. Such servers should leave the option off.
- Observers that run Quick Skin are skipped: they keep the appearance the Quick Skin protocol
  gives them.
- Packaged E2E runs offline-mode servers with offline clients, so the online path cannot run in
  CI. Unit tests cover response validation, the Mojang signature check (with textures that
  Mojang's session server really signed), the authentication-environment detection, pacing, the
  configuration gate and visibility sync, report admission, observer selection and the profile
  update. A local Forge 1.20.1 check inspected the refresh packets. On a dedicated offline
  Fabric 1.20.1 server with both switches enabled, a test client sent the same report as a
  successful upload. A second client without Quick Skin saw the public Mojang skin replace
  the default skin without a reconnect. The player's head kept its direction while stationary.
  The lookup and signature check used the live services. A real authenticated upload and
  online-mode login still need separate testing.
