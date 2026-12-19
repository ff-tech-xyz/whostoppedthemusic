# Changelog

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
