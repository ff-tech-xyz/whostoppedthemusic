# Music controls and configuration

Press **M**, or click the bottom-left title/pause cassette. Settings save as you change them. Music volume and Vanilla/Basic Frequency use Minecraft's options; Custom Frequency belongs to each scenario.

## Controls

| Control | What it changes |
| --- | --- |
| Mode tabs | Vanilla, Basic and Custom tabs in the header; click one to switch. Each mode keeps its own selection settings |
| Play / Pause / Resume | Starts music from silence or pauses/resumes the same background source |
| Next | Starts the next available song; Vanilla asks Minecraft for a situational choice |
| Previous | Basic/Custom history for the current deck; not available in Vanilla |
| Stop | Basic only: silence until Play, Next, row Play or restart; not saved |
| Shuffle | Basic only: switch between a shuffled deck and list order |
| Smooth fades | Basic and Custom: crossfade between songs on skips and on biome or situation changes (on by default) |
| Music slider | Minecraft's Music volume, without changing Master or Records |
| Frequency | Gap between songs: Default, Frequent or Constant; doesn't cut a playing song. The button shows the current value |
| Jukebox | Pause music within 64 blocks of a playing jukebox, or Play over. The button shows the current value |
| Add music | Shared confirmed MP3/OGG copy and permanent local-file removal screen |

Basic lists one song per line: the check box (or a click on the name) adds or removes it from your selection, and the play button plays it now. Selected songs show a check mark and an orange edge; the song that is playing has an orange frame and bold name. Basic search matches titles, artists and file IDs, including approximate matches. Select All / Deselect All affect the whole library and are hidden while a nonblank search is active. All songs start selected, including newly discovered songs. A row's Play can play an unticked song without selecting it.

Music Toast in Minecraft's sound options controls the vanilla left-side song-change notification in all modes. Imported files use their literal filename title; known artists appear with the title on one line. Minecraft owns notification timing and accessibility duration. The pause menu keeps its cassette instead of duplicating the vanilla pause song line. These choices add no mod settings or migration.

### Smooth fades

On by default. In Basic and Custom a change of song is a crossfade: the new song starts right away and fades in while the old one fades out, so for a moment both play together.

- **Next, Previous or a song's play button:** the old song fades out over one second while the new one fades in over one second.
- **Custom, the winning scenario changes** (another biome or group, weather, night, a boss, and so on) **and it doesn't interrupt:** the old song fades out over two and a half seconds while the new scenario's song fades in over two. If the new scenario is silent, the old song just fades away. Walking between two biomes that play exactly the same songs (Plains and River, say) keeps the song going instead of crossfading; biomes of one group never even change scenario.
- **The new scenario interrupts:** a sudden switch, see Interrupt below. Interrupt always wins over Smooth fades.

Turned off, a skip cuts straight to the next song and a noninterrupting scenario change lets the playing song finish; the next song then comes from the new scenario. Stop, Pause, previews, mode switches, a removed or broken song, leaving a world and jukebox holds always act at once and also silence any song still fading out. Volume changes apply to fading songs too. Vanilla mode keeps Minecraft's own behaviour.

## Custom scenarios

Your biome groups come first under **My groups** (shown once you have one), then Overworld, Nether, End and other namespace groups, which start collapsed, followed by Misc scenarios. Click a header to expand it; search reveals matching rows. Vanilla biomes are available at the title menu. Joining replaces them with the world's exact biome registry. Biomes with a vanilla dimension tag join that group even if supplied by a mod. Removed biomes disappear from the browser but keep their saved overrides.

The camera-block biome always competes; if it belongs to one of your groups, the group competes in its place (see Biome groups). Specials compete only when enabled and their condition is true:

| Scenario | Condition | Default priority | Enabled initially | Initial songs |
| --- | --- | --- | --- | --- |
| Credits | Credits screen | Always first, before Menu | Always | Loaded credits pool |
| Menu | No player, unless credits are showing | Always first | Always | Loaded menu pool |
| Boss | Vanilla boss-overlay music flag (normally the dragon fight) | 10 | Yes | Loaded dragon pool |
| Aquatic | Player underwater and camera biome tagged ocean or river | 8 | Yes | Loaded underwater pool |
| Thunder | Thunderstorm with precipitation at the camera block | 7 | No | Empty |
| Rain | Rain with RAIN precipitation at the camera block | 6 | No | Empty |
| Snow | Rain with SNOW precipitation at the camera block | 6 | No | Empty |
| Cave biomes | Lush caves, dripstone caves, deep dark or sulfur caves at the camera block | 5 | Always | Loaded biome pool |
| Creative | Player has instabuild and mayfly | 4 | Yes | Loaded creative pool |
| Underground | No sky visibility and camera Y below the configured level | 3 | No | Empty |
| Other biomes | Current camera-block biome | 2 | Always | Loaded biome/dimension pool |

Thunder can compete alongside Rain or Snow. Dry precipitation means no weather special applies. Weather starts with **Must be outside** on, requiring sky visibility and rain-heightmap exposure. Underground starts at **Y level 64**: Y63 can qualify, Y64 cannot; an open pit with sky visibility doesn't qualify.

Higher priority wins. Ties combine the winning lists, summing weights for shared songs. The most frequent winning Frequency is used; Jukebox pauses if any winner requests Pause music. **Interrupt current song** is a sudden switch: when a scenario with Interrupt on starts winning, the playing song (and any song still fading out) stops at once and the new scenario's song starts straight away at full volume, without waiting for the usual gap between songs. If its list is empty, the music stops. Day turning to night (or back) on a winning scenario with a night list counts as starting to win. Menu and Credits always interrupt; Boss starts with Interrupt on. Biomes inherit vanilla's replace-current flag; other specials start with Interrupt off. A noninterrupting change crossfades with Smooth fades on, and otherwise lets the outgoing song finish. An interrupt that happens while the music is paused or held by a jukebox takes effect when it resumes.

An empty winning list means silence, not fallback. An empty list tied with a nonempty winner still combines with that other list. Missing/unplayable songs are skipped; if every winning entry is unavailable, nothing starts. Add songs to an edited Pale Garden list to override its normal zero-music-volume behavior; the Music slider still applies.

### Edit songs and settings

Each scenario starts with **Constant** frequency and **Pause music** for jukeboxes. Biome songs come from the loaded default music slot, with dimension defaults where applicable. Special menu/credits/boss/aquatic/creative lists use their loaded vanilla pools. Resource packs and mods can change those defaults. Pale Garden and empty pools are silent. Runtime weights preserve the loaded vanilla odds, reducing or scaling only when needed to fit the editor's 1–100 range.

Drag from Soundtrack, Music Discs or Your Songs into the right cassette list. Duplicate adds do nothing. A new entry takes the most common weight in that list (the lower weight breaks a tie), or 10 for an empty list. Focus a cassette and use the slider or arrow keys; Home/End set 1/100. The displayed chance is the weight divided by this list's total, before any live tie merge. Deck draws are weighted without replacement, with history retained for up to 32 resolution keys.

Preview plays up to three seconds from the midpoint on the Music channel, fades, and resumes the same background source. Press again to cancel. Previewing another song, removing the previewed song or leaving the editor also ends it. Manual pause, silence and jukebox hold remain in effect afterward. Preview doesn't enter playback history, and Music mute also mutes preview.

The matching library case and scenario cassette use the actual background or preview source: red spindle dots identify the loaded track, reels turn while its native channel advances, and notes appear only during playback. Pausing freezes reels and hides notes; stopping clears the playing marker. Muting changes volume, not channel progress. Unrelated songs and the held drag cassette remain still.

Copy songs opens the scenario picker and replaces only the open list's songs and weights. Reset restores only the loaded default songs; it needs a second click within three seconds ("Click again to confirm"). Both preserve priority, interrupt, frequency and other settings. The edited marker describes changes to songs (including a night list), not changes to every setting.

### Night music

Biomes and groups have **Day | Night** tabs above their song list. *Night* is Minecraft's own "dark outside" test for the current dimension (`Level.isDarkOutside()`, the sky-darkness check): roughly dusk to dawn in dimensions with a day cycle, never in the Nether or the End. Storms may darken the sky enough to count as night.

- No night list (the default): the day list plays all the time, exactly as before.
- A night list: it plays at night instead of the day list. An empty night list means silence at night.
- The Night tab shows **Night: day songs** while there is no night list, or **Night (n)** with its song count. **Clear night** (the Reset button on the Night tab, two clicks) removes the night list.

Dusk and dawn never cut the playing song: the other list starts with the next song. Night lists take part only when it is night *and* a winner has one, so when several scenarios tie, those without a night list keep contributing their day songs. Specials (Rain, Boss, …) have no night list.

### Biome groups

**+ New group** (beside the scenario search) creates a group and opens its editor. Type its name in the header, use **Biomes (n)…** to pick its biomes (one line per biome; a biome already in another group says so and moves when picked), and set its songs, night songs, priority, Interrupt, Frequency and Jukebox like any biome. **Delete** (two clicks) removes the group and its music; its biomes go back to their own settings.

Precedence: a biome in a group always uses the group's settings. Its own settings are kept but unused until you take it out of the group. A biome is in at most one group. In the scenario list a grouped biome says *in group <name>*, and opening it opens the group. Every biome of a group resolves to the same scenario (`group/<id>`), so walking from one member biome to another keeps the same winner, deck and song: nothing is interrupted or restarted, whatever Interrupt says. A new group starts from its biomes' defaults: their songs combined (a shared song keeps its highest weight), the highest member priority, Interrupt if any member interrupts.

On the main screen, Frequency/Jukebox edit all current winners, even a silent winner. In the editor they edit that scenario. Right-click opens **Apply to every scenario?** without changing the value. Yes copies the displayed value to every special and known biome and sets the default for future biomes. No, Escape or clicking outside leaves settings unchanged. Custom never writes Minecraft's global Frequency option.

## Your music folder

Use **Add music → Open music folder** to find the actual game instance's `music/` directory. It is beside that instance's `mods/` and `config/`, not a world-save folder. Discovery is flat: regular files ending in `.mp3` or `.ogg`, case insensitive. Subdirectories and links aren't imported. Filenames, without extensions, are shown literally as titles.

Drop files on Add music, then confirm. Unsupported files reject the whole drop. Duplicate filenames get numbered copies; originals remain in place. Removing a file there permanently deletes only the selected local copy after a confirmation naming it. Removing a song in the scenario editor only edits that scenario. Reopen the song browser or reload resources to rescan manually placed or repaired files. Can't play marks decode failure; a missing scenario ID remains saved for when its file returns.

## Settings file

The mod loads `<instance>/config/whostoppedthemusic.json` at startup. Prefer the UI; to edit JSON, close Minecraft, change the file and relaunch. Writes use a temporary file in the same directory followed by an atomic replacement.

| Field | Default / meaning |
| --- | --- |
| `configVersion` | Saved as `2` |
| `firstRunDone` | `false` until vanilla Frequency is initialized to Constant and saved; then `true` |
| `mode` | `VANILLA`; also accepts `BASIC` and `CUSTOM` |
| `jukebox` | `PAUSE_MUSIC`; global Vanilla/Basic choice, or `PLAY_OVER` |
| `fades` | `true`; Smooth fades in Basic and Custom. Missing means `true` (3.0.0+) |
| `basic.shuffle` | `true` |
| `basic.unticked` | `[]`; only excluded IDs are stored, so new tracks start selected |
| `custom.defaults.frequency` | `CONSTANT`; also `DEFAULT` or `FREQUENT` |
| `custom.defaults.jukebox` | `PAUSE_MUSIC`; also `PLAY_OVER` |
| `custom.knownBiomes` | `{}`; discovered biome IDs mapped to browser groups |
| `custom.scenarios` | `{}`; sparse overrides keyed by `biome/<namespace>/<path>` or `special/<name>` |
| `custom.groups` | `{}`; your biome groups by id (`g1`, `g2`, …): `name`, `biomes` (namespaced biome ids) and `music` (sparse overrides, like a scenario's) (3.0.0+) |

Scenario and group `music` overrides accept `priority` (1–10), `active`, `interrupt`, `frequency`, `jukebox`, `mustBeOutside`, `yLevel` (whole number), `songs` and `nightSongs` (3.0.0+). Only meaningful controls are exposed for each kind: biomes have no active switch; Menu/Credits always win and interrupt; only weather exposes outside and only Underground exposes Y level. Defaults are described above.

The `songs` field has two different meanings:

- Omitted: inherit the current loaded default songs, including later resource changes.
- `[]`: deliberately empty; a winning scenario is silent unless tied with songs from another winner.

`nightSongs` works the same way at night: omitted means no night list (the day `songs` play at night too), `[]` means silent nights.

This example selects Custom, gives Forest a Sweden/Pigstep mix and enables a silent Rain scenario. It's an edited setup, not the generated defaults:

```json
{
  "configVersion": 2,
  "firstRunDone": true,
  "mode": "CUSTOM",
  "jukebox": "PAUSE_MUSIC",
  "basic": { "shuffle": true, "unticked": [] },
  "custom": {
    "defaults": { "frequency": "CONSTANT", "jukebox": "PAUSE_MUSIC" },
    "knownBiomes": { "minecraft:forest": "overworld" },
    "scenarios": {
      "biome/minecraft/forest": {
        "songs": [
          { "id": "minecraft:music/game/sweden", "weight": 25 },
          { "id": "minecraft:records/pigstep", "weight": 10 }
        ]
      },
      "special/rain": { "active": true, "songs": [] }
    },
    "groups": {
      "g1": {
        "name": "Woods",
        "biomes": ["minecraft:birch_forest", "minecraft:taiga"],
        "music": {
          "interrupt": true,
          "nightSongs": [{ "id": "minecraft:music/game/an_ordinary_day", "weight": 10 }]
        }
      }
    }
  }
}
```

Version 3.0.0 also writes `"fades": true` at the top level.

Resource song IDs are sound-file IDs such as `minecraft:music/game/sweden` or `minecraft:records/pigstep`, not event-pool IDs. A local file `My song.mp3` has ID `custom:My song.mp3`, including its extension and case. Each song appears once per list. On load, weights clamp to 1–100 and priorities to 1–10. Unknown fields are ignored. Invalid Custom scenario/known-biome entries are warned and skipped without discarding good preferences or other scenarios; malformed root data and root enum values trigger broken-file recovery.

### Migration and recovery

3.0.0 reads every 1.x file unchanged: a missing `fades` means on, missing `custom.groups` means no groups, and scenarios without `nightSongs` have no night list. Loading never rewrites the file; the next change saves the new keys. The new keys are additive and `configVersion` stays `2`. Older versions ignore `fades` and `custom.groups`, keep a scenario's `nightSongs` until that scenario is edited there, and drop the new keys the next time they save. Invalid groups or night lists are warned about and skipped without touching the rest.

Version-1 JSON from earlier 1.2.0 builds loads without rewriting it. Mode, global Jukebox, Basic Shuffle/exclusions and `firstRunDone` are preserved. Custom starts at its defaults, independent of the global jukebox choice. The next settings change saves version 2. Setting `firstRunDone` to true prevents first-launch frequency initialization from running again.

The 1.1.x `whostoppedthemusic.properties` file is not migrated. A malformed JSON file is renamed to `whostoppedthemusic.json.broken` and defaults are used; a later corrupt file replaces that recovery copy. Stop the game and inspect that file before restoring edits. Save IO failures log a warning and keep changes active in memory; a later successful save persists them. Startup read/recovery IO failures still report an error.

[Player overview](../README.md) · [Architecture and build commands](ARCHITECTURE.md)
