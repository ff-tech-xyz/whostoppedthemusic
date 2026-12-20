# Who Stopped The Music

Free, open-source mods from PyreHaven, made for fun and released under MIT.

Open source, MIT. The bundled JLayer decoder keeps its LGPL 2.1 license · [PyreHaven](https://pyrehaven.xyz) · [Discord](https://discord.gg/tZ6Hx2ETA3) · [Modrinth](https://modrinth.com/mod/whostoppedthemusic)

A PyreHaven project by FF-Tech.

Who Stopped The Music is a full soundtrack editor for Minecraft 26.1 through 26.4.1, on Fabric and NeoForge. Choose what music plays and when, using the game's soundtrack, music discs, or your own MP3 and OGG files.

Keep Minecraft's usual music choices with a few extra controls, build one playlist for the whole game, or give each biome and situation its own soundtrack.

Press **M (rebindable)** to open the editor, or click the cassette in the bottom-left corner of the title or pause menu. Change the key in **Controls → Who Stopped The Music**. Pick **Vanilla**, **Basic** or **Custom** from the tabs at the top of the screen.

*The music controls have moved in. Bottom-left, rent-free.*

![Cassette music controls on the pause menu](docs/images/pause-menu.png)

## Vanilla mode

Vanilla mode leaves Minecraft's process for choosing songs intact, so the music you hear is still picked for the same places and situations as the base game.

You can start music, pause and resume the current song, or skip it and let Minecraft choose another. You also get controls for music volume, how often songs play, and whether a nearby jukebox pauses background music or plays alongside it.

*Minecraft still picks the songs. You just get a skip button.*

![Vanilla mode with playback, frequency, jukebox and volume controls](docs/images/vanilla-mode.webp)

## Basic mode

Basic mode gives you one music pool for the whole game, including the title screen and every dimension. Select the songs you want from the soundtrack, music discs and your imported files; those are the songs that play wherever you go.

Search by song or artist, select individual tracks, or use **Select All** and remove the ones you don't want. Each song is one line: tick it to add it to your selection, or press its play button to hear it now. Turn the **Shuffle** switch on for shuffled playback, or off to play your selection in order.

Basic includes the same volume, frequency and jukebox settings as Vanilla, along with Previous, Next and Stop controls. You can also play a song directly from the browser without adding it to your selection.

*Pigstep in the Overworld? Your playlist, your rules.*

![Basic mode's searchable song selection and music player](docs/images/basic-mode.webp)

## Custom mode

Custom mode opens a scenario-based soundtrack editor. Give a flower forest a peaceful playlist, choose something heavier for thunderstorms, or replace the menu music with your own song.

Biomes come from the world's biome registry, so modded and datapack biomes can appear too. Join a world to load its biome list, then expand a group or search for the biome you want.

Alongside biomes, the **Misc** section includes:

- **Menu:** while you're outside a world.
- **Credits:** while the credits are showing.
- **Boss:** when Minecraft requests boss music, normally during the Ender Dragon fight.
- **Aquatic:** while you're underwater in an ocean or river biome.
- **Creative:** while you're in Creative mode.
- **Underground:** below your chosen Y level, without a view of the sky.
- **Thunder:** during thunderstorms where the biome has precipitation.
- **Rain:** where it's raining.
- **Snow:** where it's snowing.

*Every biome gets a say. Some just get a louder say.*

![Custom mode's biome groups and Misc scenarios](docs/images/custom-mode.webp)

Open a scenario, then drag songs from the library into its music list. Each song has its own weight, so you can make favourites more likely without removing the rest.

Biomes and groups have **Day | Night** tabs above their song list. Leave Night empty and the day songs play all the time; add songs to Night and they play from dusk to dawn instead (whenever Minecraft considers it dark outside; the Nether and the End have no night). **Clear night** goes back to the day songs.

Use **+ New group** to give several biomes one shared soundtrack, for example Birch Forest and Taiga. Name the group, pick its biomes, and set its songs, night songs, priority, Interrupt, Frequency and Jukebox once. Walking from one biome of a group into another never restarts the song. A biome in a group uses the group's music; its own settings come back if you take it out of the group. Groups appear under **My groups**, and grouped biomes say which group they're in.

*Featherfall has been promoted to forest management.*

![Flower Forest editor with its song list and selected song weight](docs/images/flower-forest.webp)

## Settings and controls

### Playback and volume

**Play** starts music when nothing is playing. **Pause** holds the current song's position, and **Resume** continues from there.

**Next** moves to another song; in Vanilla mode, Minecraft chooses it for the current situation. **Previous** is available in Basic and Custom and returns through your playback history.

Basic mode also has **Stop**, which keeps the music silent until you start it again or restart the game.

The **Music** slider controls the same Music volume setting as Minecraft's own sound options; it isn't a separate volume control stacked on top. It changes background music without changing sound effects or jukebox volume. Minecraft's **Music Toast** setting controls the song-change notification, including notifications for imported songs.

### Smooth fades

With **Smooth fades** on (the default), Basic and Custom crossfade when the music changes, whether you skip a song or walk into a biome or situation with other music: the next song starts at once and fades in while the old one fades out. Turn the switch off to cut straight to the next song as before. Stop, Pause and previews always act at once. Vanilla mode keeps Minecraft's own behaviour.

### Frequency

Frequency controls the gap between songs:

- **Default** uses Minecraft's normal music delays.
- **Frequent** shortens the wait.
- **Constant** removes the usual wait between songs.

Changing Frequency doesn't cut off the song already playing. The mod starts with **Constant** selected.

Vanilla and Basic use Minecraft's global frequency setting. Custom lets each scenario have its own.

### Jukebox

Choose **Pause music** to hold background music while a jukebox plays within 64 blocks, or **Play over** to let both play together. These controls don't stop the jukebox itself.

Custom can use a different jukebox setting for each scenario.

*One song at a time. Unless you specifically asked for two.*

![Jukebox setting with the Pause music tooltip](docs/images/jukebox-setting.webp)

### Scenario settings

**Active** enables or disables a Misc scenario. Weather and Underground start disabled, so you can add their songs before switching them on. Biome scenarios are always on and have no Active toggle. Menu and Credits always apply on their respective screens.

**Priority** decides which scenario wins when several apply. Higher numbers win; equal priorities combine their song lists, adding the weights of shared songs. Menu and Credits take precedence on their screens. An empty winning list means silence, so disable an unwanted scenario rather than emptying it if you want another scenario to take over.

**Interrupt** makes a newly winning scenario a sudden switch: the current song stops and the new scenario's music starts at once, with no fade. With it off, the change crossfades (Smooth fades on) or the outgoing song finishes first (Smooth fades off).

**Outside** makes a weather scenario require exposure to the weather. Turn it off if you want that weather's soundtrack while sheltered too.

**Y level** sets Underground's upper boundary. With 64 selected, you must be below Y64 and unable to see the sky.

**Weight** controls how often a song appears in the shuffled pool, from 1–100. A song with weight 20 gets twice as many entries as one with weight 10. Each entry is used once before the pool refills, so a song with multiple entries can repeat before every other song has played. The editor shows each song's share of that list's total weight.

**Preview** plays up to three seconds from the middle of a song, then resumes your background music.

**Copy** replaces the open list's songs and weights with those from another scenario. **Reset** restores the scenario's default songs (on the Night tab it's **Clear night**); it asks for a second click because it throws your edits away. Neither changes other settings.

Frequency and Jukebox on the main Custom screen affect the currently winning scenarios. Right-click either control and confirm to apply its displayed value to every scenario, including biomes discovered later.

## Bring your own music

Click **Add music** in Basic or Custom, drop MP3 or OGG files onto the screen, then confirm the copy. Your originals stay where they are, and duplicate filenames get numbered copies.

You can also click **Open music folder** and put files directly in that instance's `music/` folder. Your files appear under **Your Songs**, ready to add to Basic's pool or any Custom scenario.

Removing a song from a scenario only removes that list entry. Removing it from the Add music screen permanently deletes the imported local copy after confirmation.

*The soundtrack committee is now accepting submissions.*

![Add music screen showing an imported song](docs/images/import-music.webp)

## Installation

One jar works everywhere: **Minecraft 26.1, 26.1.1, 26.1.2, 26.2, 26.3, 26.4 and 26.4.1**, on **Fabric** or **NeoForge**. Download the same file whichever you use.

- **Fabric:** Fabric Loader 0.19.5+ (0.20+ on 26.4, which its Fabric API needs) and Fabric API (any version for your Minecraft version).
- **NeoForge:** any NeoForge release for your Minecraft version.
- **Java 25+**, which every Minecraft version from 26.1 already needs.

Put Who Stopped The Music (plus Fabric API on Fabric) in your instance's `mods` folder, then launch the game.

This is a **client-only mod** for singleplayer and multiplayer. Servers don't need it installed. MP3 support is bundled.

## Made by PyreHaven

Made by [PyreHaven](https://pyrehaven.xyz).

[Source code on GitHub](https://github.com/ff-tech-xyz/whostoppedthemusic)

---

[Configuration reference](docs/CONFIGURATION.md) · [Changelog](CHANGELOG.md) · [Architecture and build instructions](docs/ARCHITECTURE.md)

Our code is MIT. The unmodified bundled JLayer decoder retains its [LGPL 2.1 license](LICENSE_jlayer).
