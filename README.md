# SecureMod

Client-side Fabric mod for **Minecraft 26.3** that stops your client from announcing which mods you run. It spoofs the `minecraft:brand` payload and filters outbound custom-payload channels (including the `minecraft:register` channel list that Fabric API sends). Settings live in `config/mod-privacy.json` and can be edited in game from **Mod Menu**.

> **Status: not yet tested in game.** The code was written against the 26.3 class names and Fabric build setup documented publicly, but it has not been compiled against the real game jar or run. See "Verification" below.

## Requirements

| | Version |
|---|---|
| Minecraft | 26.3 |
| Java | **25** (26.x requires it; Java 21 will not work) |
| Fabric Loader | 0.19.5+ (built against 0.20.1) |
| Fabric API | 0.165.0+26.3 |
| Mod Menu | optional, 21.0.x (only needed for the in-game screen) |
| Cloth Config | not used |

## Build

```
./gradlew build
```

The jar is `build/libs/securemod-1.0.0.jar` (the `-sources` jar next to it can be ignored). Drop it into `mods/` together with Fabric API. Needs a JDK 25 on `PATH`/`JAVA_HOME` and access to `maven.fabricmc.net`, `maven.terraformersmc.com` and Mojang's servers. `./gradlew runClient` starts a dev client with Mod Menu included.

## Config (`config/mod-privacy.json`)

| Key | Default | Meaning |
|---|---|---|
| `enabled` | `true` | Master switch. Off = no packet is touched. |
| `spoof_brand` | `true` | Replace the brand sent in `minecraft:brand`. |
| `client_brand_value` | `"vanilla"` | The brand to send. |
| `filter_custom_payloads` | `true` | Drop outbound custom payloads on channels that are not allowed, and remove disallowed channels from `minecraft:register`. |
| `allowed_channels` | `["minecraft:brand", "minecraft:register"]` | Channels that may leave the client. `ns:path`, `ns:*` or bare `ns`. |
| `block_sign_translation_probe` | `true` | Make sign-editor translation/keybind probes (MC-265322) resolve like a vanilla client. See below. |
| `log_filtered_packets` | `false` | Log each blocked/modified payload to `latest.log` (`[filtered] ...`). |

With the defaults, a server sees brand `vanilla` and no mod channels. Servers that require a mod channel (for example Fabric registry sync) need that channel added to `allowed_channels`.

The in-game screen (Mods button, then SecureMod's config button) saves after every change; "Save & Close" returns to the previous screen. Reading `latest.log` for `Outbound packet hook is active` confirms the mixin attached.

## Sign translation probe (MC-265322)

Some servers open a sign editor on your client with text like `{"translate":"key.somemod.open","fallback":"apple"}` or `{"keybind":"key.somemod.open"}`. The client resolves it locally and sends the answer back, so a modded client answers differently from a vanilla one (translated mod text, the bound key, language). While `block_sign_translation_probe` is on, every translation key and keybind that does not exist in vanilla's `en_us.json` is treated as unknown **only while a sign editor is being opened**: you answer `apple` (the fallback) or the raw key, exactly like vanilla. Everything else in the game is unaffected.

Limits: vanilla keys still resolve in your own language/resource pack, as they would on a vanilla client. If `latest.log` shows `Sign-probe guard ready`, the guard loaded; with `log_filtered_packets` on, each hidden key is logged as `[filtered] Sign probe: ...`.

Login-phase queries (a server asking for mod/channel info before you join) are answered with an empty answer, like vanilla, when `filter_custom_payloads` is on.

## How it works (audit guide)

* `mixin/ConnectionMixin` - the only outbound-packet mixin. Wraps `Connection#sendPacket(Packet, ChannelFutureListener, boolean)`, the last stop of every outbound packet (this is the same method Fabric API's networking module hooks).
* `filter/OutboundPacketFilter` - only inspects `ServerboundCustomPayloadPacket` and `ServerboundCustomQueryAnswerPacket`; everything else passes untouched. Brand payloads are replaced, register lists filtered, other payloads dropped unless allowed. Any exception is logged and the original packet is sent.
* `filter/ChannelMatcher` - pure Java allow-list matching.
* `mixin/ClientPacketListenerMixin`, `ClientLanguageMixin`, `KeyMappingMixin` + `probe/TranslationProbeGuard` - the sign-probe guard: armed only for the duration of `handleOpenSignEditor` on that thread, hides non-vanilla translation keys/keybinds.
* `config/*` - Gson-based load/save; a corrupt file is logged and defaults are used without overwriting it.
* `gui/PrivacyConfigScreen` - vanilla `Screen`, no Cloth Config. `gui/ModMenuIntegration` is the only class touching Mod Menu and is only loaded by Mod Menu, so the mod works without it.

The mixin config uses `defaultRequire: 0`, so if a future Minecraft version renames `sendPacket` the game still starts, but nothing is filtered: check `latest.log` for the "hook is active" line.

## Verification

Not verified: `./gradlew build` and an in-game run (see the PR description for why).
