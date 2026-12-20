# Changelog

## [3.0.0] — V3 UI redesign

A new look and three player-requested features. Same jar for Fabric and NeoForge, Minecraft 26.1 to 26.4.1. Your `whostoppedthemusic.json` keeps working: nothing about your songs or settings changes until you use the new features.

**New features**

- **Night music.** Biomes and groups get **Day | Night** tabs above their song list. Give a biome its own night songs and they play from dusk to dawn (whenever Minecraft considers it dark outside); with no night list the day songs keep playing, as before. **Clear night** goes back to the day songs. At dusk the music crossfades to the night list (Smooth fades on), switches at once (Interrupt on) or waits for the playing song to end (both off).
- **Biome groups.** **+ New group** lets several biomes share one soundtrack, say Birch Forest and Taiga. Name it, pick its biomes, and set its songs, night songs, priority, Interrupt, Frequency and Jukebox once. Walking from one biome of a group into another never restarts the song. A biome in a group plays the group's music; its own settings come back if you take it out. Groups live under **My groups**, and grouped biomes show which group they're in.
- **Smooth fades (on by default).** In Basic and Custom, a skip or a walk into a biome or situation with different music is a real crossfade: the next song starts straight away and fades in while the old one fades out. A **Smooth fades** switch under the player turns it off. Stop, Pause and previews still act at once.
- **Interrupt is a sudden switch.** A scenario with Interrupt on now cuts to its music at once, even between songs, instead of fading or waiting for the gap. The first interrupt after a scenario change works too.

**The V3 interface**

- **Mode tabs.** Vanilla, Basic and Custom are tabs in the header: you can see all three, the active one is underlined and bold, and one click switches.
- **Settings show their value:** "Frequency: Constant", "Jukebox: Pause music" (just the value on narrow screens).
- **Calmer, clearer controls.** Plain frames with a brighter border that's easy to see, a glow on hover and keyboard focus, and greyed-out, sunken buttons when something can't be used. Orange now only means on, picked or playing.
- **Switches everywhere.** Shuffle and Smooth fades are on/off switches like Interrupt and Active; off is an outlined pill that's easy to see.
- **Basic song list:** one compact line per song with a check box, the name and a play button, filling the whole height. Picked songs show a check mark and an orange edge; the playing song has an orange frame and bold name.
- **Add music** uses the same compact lines, with the search right under the hint.
- **Custom list:** darker rows with a blue edge, readable summaries, bold "playing" rows with an orange edge, and section headers with a count and a clear open/close arrow.
- **Scenario editor:** Copy comes first; **Reset** is quieter and asks for a second click before throwing your edits away. Weights read "plays about 9% of the time". Empty lists explain what they mean.
- **Tidier player:** settings and transport are separate groups on one spacing grid, the collapse arrow says what it does, and the header has a title, a divider and the mode tabs. Narrow (320 px) screens get short labels instead of cut-off text.
- Colours meet WCAG 2.2 contrast: text at least 4.5:1, control borders and states at least 3:1, and no state is shown by colour alone.

See the [configuration guide](docs/CONFIGURATION.md) for the new `fades`, `custom.groups` and `nightSongs` settings.

## [1.3.2] - Unreleased

- Verified and updated for Minecraft 26.4.1 (single JAR covers 26.1 through 26.4.1) with Fabric Loader 0.20.1, Fabric API 0.170.0+26.4.1, and NeoForge 26.4.1.3-beta.

## 1.3.1 — Unreleased

- Also runs on **Minecraft 26.4** (Fabric and NeoForge): the same jar now covers 26.1 to 26.4.

## 1.3.0 — 2026-12-02

- One jar for **Fabric and NeoForge**, built the same way as 3rdVive.
- Runs on **every Minecraft version from 26.1 to 26.3** (26.1, 26.1.1, 26.1.2, 26.2, 26.3). The newest mod version works on all of them, with no separate downloads per version.
- Fabric no longer needs a particular Fabric API version: any Fabric API for your Minecraft version works.
- No gameplay or settings changes; your existing `whostoppedthemusic.json` keeps working.
- On Minecraft 26.1–26.2 (Fabric), opening the Custom music panel from the title screen no longer crashes, and the title-screen cassette no longer covers the Language button.

## 1.2.0 — Unreleased

- Rebuilt for Minecraft 26.3 as a client-only Fabric mod.
- Press M for Vanilla music controls, Basic's one-list-everywhere selection, or Custom's biome and special-scenario soundtracks.
- Give Custom scenarios weighted songs, priority, interrupt, frequency and jukebox settings. Equal priorities combine lists; empty winners let you choose silence.
- Add your own MP3 and OGG files with a confirmed copy, or place them in the instance's music folder. Use them and music discs in Basic or Custom.
- Preview songs from the midpoint, then resume the same background song. Copy or reset a scenario's songs without replacing its other settings.
- Shared Play/Pause/Resume and skip controls, separate Basic Stop and Shuffle, searchable cassette lists and title/artist labels. Playing scenario tapes and library cases show red spindle dots, turning reels and notes, including previews; paused or silent tapes don't animate.
- Minecraft's left-side Now Playing notification in every mode, with imported song names. Bottom-left title/pause cassettes keep their Next button. Music Frequency starts on Constant; jukeboxes can hold background music while they play nearby.
- Custom biome sections start collapsed and remain available before joining a world; joining uses the world's exact biome registry.

See the [configuration guide](docs/CONFIGURATION.md) for defaults and settings compatibility. Entries start with the 1.2.0 rebuild.
