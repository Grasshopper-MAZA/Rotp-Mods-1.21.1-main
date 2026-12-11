# RotP Mobs (rotp_rb)

An addon for **Ripples of the Past** (NeoForge 1.21.1) that gives ordinary mobs the powers that used to belong only to players.

## Features

- **Mobs awaken Stands.** A configurable share of naturally spawned mobs, spawn-egg mobs, commands and spawner mobs is born with a Stand. Every skill is unlocked (mobs have no Resolve to spend), and the Stand AI summons it, aims it, closes the distance and uses punches, barrages and special moves.
- **Flow powers.** Living mobs can awaken **Hamon** or **Spin**; undead mobs get **Vampirism** instead of Hamon. Chance is separate from the Stand chance (`mobFlowChance`, 5% by default).
- **Every Stand in the registry** can be handed out, including addon Stands whose awakening normally needs a Corpse Part. Unfinished / experimental / transparent-disc Stands are filtered out, and a Stand that throws while a mob uses it is excluded on the spot instead of crashing the game.
- **Fight back.** Any mob with a power retaliates when something hits it, including passive animals; only hostile mobs hunt on their own.
- **Living Arrow support.** The Living Arrow from Echoes can target "Stand potential" mobs through the public API in this mod.
- **In-game config** (RotP config screen, Gameplay tab): Stand chance, natural awakening chance, flow chance, AI on/off, aggression, search range, ability interval, hold time, all-skill usage and potential chance.
- **12 languages**: de_de, en_us, es_es, fr_fr, ja_jp, ko_kr, lzh, pt_br, ru_ru, uk_ua, zh_cn, zh_tw.

## Requirements

- Minecraft 1.21.1 / NeoForge 21.1.265
- Ripples of the Past 0.4.0.1b or newer
- Optional: Ripples of the Past — Steel Ball Run (for Spin)
