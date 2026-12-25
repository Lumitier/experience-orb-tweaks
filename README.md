# Experience Orb Tweaks

Client-side [Fabric](https://fabricmc.net/) mod for Minecraft **1.21.11**.
Makes experience orbs look the way you want: size, colours, pulse, opacity and
shadow. Purely visual, never bigger than vanilla.

## Features

- **Opacity** and **size**, each from half of vanilla up to vanilla
- **Two colour pickers with hex input** — a base colour and a pulse colour,
  with a fade in between
- **Rainbow mode** with its own speed
- **Scale the shadow** with the orb, or keep it at vanilla size
- Purely client-side: works on any server, no gameplay changes, no network
  packets

## Configuration

In game via **Mods → Experience Orb Tweaks → ⚙** (requires Mod Menu).
Every setting applies instantly, no restart needed.

| Tab | Group | Options |
|---|---|---|
| General | — | Mod on/off |
| Experience Orbs | Scale Settings | Scale, scale shadow |
| | Pulse Settings | Should pulse, pulse speed |
| | Color Settings | Color, pulse color, opacity |
| | Rainbow Settings | Rainbow, speed |

Available in **English** and **German** — the screen follows your game
language.

Settings live in `config/xporbtweaks.json`. Invalid values are clamped to
valid ranges on load, and a broken file falls back to the defaults.

## Fair by design

Orbs only get **smaller** than vanilla, never bigger, and glow exactly as much
as in vanilla. A big orb could stick out
from behind a wall and give away a fight or a grinder, so the mod doesn't allow
it – not even for values typed into the config file.

Orbs can't be hidden, and they never get smaller or fainter than half of
vanilla: a clear view through a pile of orbs would be an advantage too. They
also never get more solid than vanilla.

Every orb gets the same settings. There is no XP number and no size or colour by
value, because that would tell you more than other players can see.

The mod doesn't merge orbs. It only changes how they look.

## Working with Clumps

The two mods solve different halves of the same problem and never touch each
other:

| | Clumps | Experience Orb Tweaks |
|---|---|---|
| Side | Server | Client |
| Target class | `ExperienceOrb` (entity) | `ExperienceOrbEntityRenderer` |
| What it does | Fewer entities, less lag | How the orb looks |

Clumps is **not** required.

For testing, Clumps is declared as `modRuntimeOnly` in `build.gradle`. It is
not bundled into the released jar and is not a dependency of this mod.

## Requirements

- Minecraft **1.21.11**
- **Fabric Loader 0.20.1** or newer
- [YetAnotherConfigLib](https://modrinth.com/mod/yacl)
- [Mod Menu](https://modrinth.com/mod/modmenu) *(optional — needed for the
  settings button)*

## Credits

The idea goes back to **Custom Experience Orbs** by
[Walksy](https://modrinth.com/mod/custom-experience-orbs) (MIT, Fabric,
1.21–1.21.5). This mod is a complete reimplementation for 1.21.11 — no code
was taken from it — and works next to orb-merging mods.

[Clumps](https://modrinth.com/mod/clumps) by BlameJared (MIT) is used only
as a test dependency.

## License

[Apache License 2.0](LICENSE). The source is open so server admins can
verify the mod does nothing beyond rendering.
