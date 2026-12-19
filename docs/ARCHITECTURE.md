# Who Stopped The Music architecture

Client-only mod for Fabric and NeoForge, Minecraft 26.1 to 26.4, Java 25. One jar covers every loader and version. See [configuration](CONFIGURATION.md) for player controls, scenario defaults and the JSON schema.

## One jar, two loaders, five versions

The project is split like 3rdVive:

- `common/` holds all of the mod: music, UI, settings and mixins. It's compiled against plain Minecraft 26.3, with no loader classes.
- `fabric/` and `neoforge/` each add one tiny start-up class (hand over the config folder, register the M key) and their metadata file.
- `./gradlew build` merges both loader jars into `build/libs/whostoppedthemusic-<version>.jar`. Each loader reads only its own metadata (`fabric.mod.json` or `META-INF/neoforge.mods.toml`), its own copy of the bundled MP3 decoder (`META-INF/jars` or `META-INF/jarjar`) and its own start-up class.

Things that used Fabric API events now use shared mixins, so both loaders behave the same:

- `ClientHooksMixin`: first-run setup at game start, plus the per-tick M key.
- `ScreenHooksMixin`: the cassette player on the title and pause menus, plus M on the title screen.
- Song streaming: `TrackSoundInstance` has `getAudioStream` (Fabric API's hook) and `getStream` (NeoForge's hook). Both open the same stream.

**Older Minecraft versions.** Minecraft 26.x isn't obfuscated, so a jar built for 26.3 runs on 26.1 wherever the game methods it calls still exist. Just a few were renamed between versions:

| Thing | 26.1 | 26.2 | 26.3 |
|---|---|---|---|
| Open screen | `minecraft.screen` / `minecraft.setScreen` | `gui.screen()` / `gui.setScreen` | same as 26.2 |
| Camera | `getMainCamera()` | `mainCamera()` | same |
| Boss bar | `gui.getBossOverlay()` | `gui.hud.getBossOverlay()` | same |
| Open a folder | `Util.getPlatform().openPath` | same as 26.1 | `Blaze3D.openPath` |
| Vanilla biomes | `VanillaRegistries.createLookup()` | same as 26.1 | `createWorldLookup()` |
| Sound loading | `resolve(...)` | same as 26.1 | `getOrResolve(...)` + `getSoundEvent()` |

26.4 changed a few more (26.1–26.3 all use the old form):

| Thing | 26.1–26.3 | 26.4 |
|---|---|---|
| GUI drawing | `extractRenderState(g, mouseX, mouseY, partialTick)` etc. | `extractRenderState(g)`; mouse and tick come from `g.mouseX()`, `g.mouseY()`, `g.partialTicks()` |
| Widget visibility | public field `widget.visible` | protected; `isVisible()` / `setVisible(...)` |
| Hover or focus | `isHoveredOrFocused()` | gone; the mod uses `isHovered() \|\| isFocused()` everywhere |
| Styled text walk | `component.visit(consumer, style)` | `visitUnbounded(consumer, style)` |
| Empty sound event set | `new WeighedSoundEvents(id, subtitleKey)` | `new WeighedSoundEvents(subtitle)` |
| Key event | `new KeyEvent(key, scancode, modifiers)` | `new KeyEvent(key, scancode, modifiers, repeat)` |
| Sound loading | `getOrResolve(...)` (26.3), `resolve(...)` (older) | `resolveAndSelectSound(...)` + `getSoundEvent()` |

`compat/Compat` looks the renamed methods up by name once at start-up, trying the newest name first.
For GUI drawing, every widget and screen keeps its 26.3-style draw method (`@VersionGated("26.1-26.3")`) and gets a 26.4-style twin (`@VersionGated("26.4+")`) that calls it with the values from `compat/Gui264`. Draw calls into the game's own methods (`super.extractRenderState`, another widget) go through `Gui264` too, so the jar never names a draw method one of the versions lacks. `TrackSoundInstance` simply has all three sound-loading methods, and the game calls whichever one it knows. Those methods are marked `@VersionGated` so the checker knows it's on purpose. On 26.1, `MusicManager.stopPlaying` doesn't pick a fresh gap before the next song (26.2+ does), so the two hooks inside it are `require = 0`, and `MusicManagerMixin` picks the gap itself the same way when the game didn't. Otherwise music could restart straight after a pause on 26.1.

Two more traps, both handled: **key and mouse numbers** changed in 26.3 (it switched from GLFW to SDL3), so `compat/Keys` looks them up by name instead of using `InputConstants.KEY_*`; and **Mixin 0.17.4+ compiles `@Redirect` differently**, which NeoForge 26.1's MixinExtras can't read, so every project compiles mixins against Mixin 0.17.3.

**How we know it works.** `tools/LinkCheck.java` reads the finished jar and lists every game class, method, field, override and mixin target it needs that's missing in a given version, every game method or field it uses that became protected/private, every override of a method that became final, every game constant the source uses whose value differs (like key numbers), and any `@Redirect` in the newer format. `./gradlew linkCheck -PmcJars=<folder with 26.1.jar … 26.4.jar>` runs it for every supported version and fails the build on any gap. Then the real game is run on each version (see Build and verification).

**Adding a new Minecraft version:** bump `minecraft_version`, `neo_form_version`, `fabric_version` and `neoforge_version`, add it to `supported_minecraft` and the two ranges in `gradle.properties`, run `linkCheck`, and add any renamed method to `Compat` the same way.

## Ownership and contracts

- `WhoStoppedTheMusic` owns shared start-up, settings, library publication and menu/key hooks. `WhoStoppedTheMusicFabric` and `WhoStoppedTheMusicNeoForge` only call it.
- `MusicDirector` belongs to vanilla's `MusicManager`; selection and transport stay inside its existing tick. There is no second background player or tick loop.
- `Deck`, `TrackNames` and `ContextResolver` contain pure selection/naming rules. Basic uses one deck; Custom retains up to 32 resolution-key decks.
- `TrackLibrary` reads loaded sounds and registries. Nested event odds use runtime referenced-pool weights; duplicate leaves add, path-local cycles stop. Editor weights reduce by common divisor before proportional 1–100 scaling.
- `BiomeCatalog` uses bootstrapped vanilla definitions at menus and the exact joined registry in worlds. Missing saved biomes keep overrides without becoming invented rows.
- `ContextResolver` takes effective configs and previous winners explicitly. Highest priority wins; ties merge songs/raw weights, frequency and jukebox policy. Only newly winning interrupt flags interrupt; Menu/Credits always do. Empty winners mean silence, not fallback.
- 3.0.0: a grouped biome competes as its group (`ScenarioId` kind `GROUP`, `group/<id>`), so every member biome resolves to the same winner and key and never interrupts itself. `Situation.night` is `Level.isDarkOutside()`; night lists take part only when a winner has one, and then the key gets `@night` (its own deck, no interrupt at dusk).
- Smooth fades: `MusicManagerMixin` redirects the manager's two `SoundManager.stop(current)` calls (scenario replace in `tick`, `stopPlaying`) to `MusicDirector.release`, which keeps a playing Basic/Custom song alive while its `TrackSoundInstance.fade()` ramps to zero, then stops it. The engine reads the fade through `getVolume()` (refreshed with `refreshCategoryVolume(MUSIC)`), so Music volume changes still apply. Stop, Pause, previews, mode switches and failures cut instead.
- UI colours live in `ui/Palette` (no game code) and `PaletteTest` checks WCAG 2.2 contrast: text 4.5:1, control boundaries 3:1.
- `Settings` saves sparse v2 overrides atomically. Omitted songs inherit live defaults; explicit empty songs mean silence. Invalid Custom entries are warned/skipped independently. Save IO failures warn while preserving live preferences; malformed root files retain `.broken` recovery.
- `MusicChannelControl` retains pause/stop intent across asynchronous stream attachment. Native operations use sound-thread handles from `SoundChannels`; Records and effects remain vanilla-owned. `DirectorAccess` and `LevelSoundControl` are the other explicit mixin contracts.
- `TrackSoundInstance` supplies local MP3/OGG audio through the same music channel. `MusicFolder` owns flat discovery and confirmed copy/remove boundaries. JLayer stays bundled with its separate licence.
- `MidpointAudioStream` counts Ogg granules or compressed MP3 headers, decodes through the exact half-sample start and at most three seconds, then fades for 150 ms. MP3 decoding starts at zero to retain reservoir/filter history, not at an approximate byte seek.
- `Preview` owns one temporary source, never deck history. Cancel/end resumes the same background source while respecting manual pause and jukebox hold.
- `MusicControls`, `Theme` and `CassetteArtwork` own shared controls, surfaces and 19:10 tapes. Native channel progress drives reels/notes; pause freezes them, mute does not. Vanilla owns notification placement/options/timing; the toast mixin supplies resolved metadata.
- Feature-sized client tests share one Fabric entrypoint and support helpers. They live in `fabric-gametest/` and run the finished merged jar from the mods folder on any supported version. `SelfTest` is a short start-up check for NeoForge (title menu hooks, M key, translations, song list, streaming), used only with `-Dwhostoppedthemusic.selfTest=true`. The delayed-stream gate and native boundary assertions remain development-only. Toggle tests diagnose input/pixels without changing renderer behavior.

## Build and verification

- `./gradlew build`: the installable `build/libs/whostoppedthemusic-1.3.0.jar` (Fabric + NeoForge).
- `./gradlew :fabric:test`: JUnit tests.
- `./gradlew linkCheck -PmcJars=<folder>`: proves the jar links on every supported version (needs the official client jars named `26.1.jar`, `26.1.1.jar`, … in that folder).
- `xvfb-run -a -s "-screen 0 1280x1024x24" ./gradlew :fabric-gametest:runClientGameTest -PtestMinecraft=26.1 -PtestFabricApi=0.145.1+26.1`: the in-game test suite on Fabric, on any version, using the finished jar. Add `-PpreviewOnly` (etc.) for one feature; the list is in `ClientSmokeGameTest.FEATURES`. Leave out the version to test 26.3. For 26.4 add `-PtestLoader=0.20.1` (its Fabric API needs Loader 0.20+) and set `SDL_VIDEO_FORCE_EGL=1` (26.4 asks for an sRGB window, which Xvfb's GLX doesn't offer; the same goes for the NeoForge run).
- `xvfb-run -a -s "-screen 0 1280x1024x24" ./gradlew :neoforge-smoke:runClient -PtestNeoForge=26.1.0.19-beta`: starts NeoForge on that version with the finished jar and runs the self-test. The game closes by itself and logs `WSTM SELF-TEST PASSED` or `FAILED`.

Test runs live in `fabric-gametest/run/<version>/` and `neoforge-smoke/build/run/<neoforge version>/`. `-PruntimeDir=/absolute/runtime` moves the Fabric ones. Class provenance logs live under `fabric-gametest/build/evidence/`. CI builds once, runs linkCheck, then runs the client tests and the NeoForge self-test on every supported version, and keeps reports, screenshots and logs.

## Source inventory

```text
whostoppedthemusic/
├── build-logic/build.gradle
├── build-logic/src/main/groovy/multiloader-common.gradle
├── build-logic/src/main/groovy/multiloader-loader.gradle
├── common/build.gradle
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/JukeboxSetting.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/Mode.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/SelfTest.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/Settings.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/WhoStoppedTheMusic.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/compat/Compat.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/compat/VersionGated.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/ClientHooksMixin.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/ClientJukeboxAccessor.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/ClientLevelAccessor.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/LevelSoundMixin.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/MusicChannelMixin.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/MusicManagerAccessor.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/MusicManagerMixin.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/MusicWorldMixin.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/NowPlayingToastMixin.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/PauseScreenMixin.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/PreviewVolumeMixin.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/ScreenHooksMixin.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/SoundEngineAccessor.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/SoundEventReferenceAccessor.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/SoundLibraryMixin.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/SoundManagerAccessor.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/TimelineMusicAccessor.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/mixin/WeighedSoundEventsAccessor.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/Deck.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/DirectorAccess.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/JukeboxWatcher.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/LevelSoundControl.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/LocalSong.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/MidpointAudioStream.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/Mp3AudioStream.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/MusicChannelControl.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/MusicDirector.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/MusicFolder.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/OverflowMotion.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/SoundChannels.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/Track.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/TrackLibrary.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/TrackNames.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/TrackSoundInstance.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/custom/BiomeCatalog.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/custom/ContextResolver.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/custom/CustomDefaults.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/custom/CustomPlayback.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/custom/Preview.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/custom/Resolution.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/custom/ScenarioConfig.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/custom/ScenarioId.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/custom/Situation.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/custom/SituationReader.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/music/custom/Special.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/AddSongsScreen.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/BasicPanel.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/CassetteArtwork.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/CassetteWidget.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/MusicControls.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/MusicScreen.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/MusicVolumeSlider.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/OverflowText.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/Theme.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/TransportButton.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/custom/ApplyToAllPopup.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/custom/CustomPanel.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/custom/ScenarioLabels.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/custom/ScenarioList.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/custom/ScenarioScreen.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/custom/Toggle.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/widget/SettingButton.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/widget/SmoothList.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/widget/TrackList.java
├── common/src/main/java/xyz/pyrehaven/whostoppedthemusic/ui/widget/WeightSlider.java
├── common/src/main/resources/assets/whostoppedthemusic/icon.png
├── common/src/main/resources/assets/whostoppedthemusic/lang/en_us.json
├── common/src/main/resources/whostoppedthemusic.mixins.json
├── fabric-gametest/build.gradle
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/AddSongsGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/BasicGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/BiomeUiGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/CassetteGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/ClientSmokeGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/ControlsGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/CustomPlaybackGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/CustomUiGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/CustomUiSupport.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/DiscoveryGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/GameTestSupport.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/LocalSongsGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/MenuGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/PreviewGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/ScenarioArtworkGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/ScenarioEditorGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/ToggleGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/TransportGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/VanillaGameTest.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/test/mixin/NativeBoundary.java
├── fabric-gametest/src/main/java/xyz/pyrehaven/whostoppedthemusic/test/mixin/TransportStreamGate.java
├── fabric-gametest/src/main/resources/assets/discovery/sounds.json
├── fabric-gametest/src/main/resources/assets/music_namespace/sounds.json
├── fabric-gametest/src/main/resources/fabric.mod.json
├── fabric-gametest/src/main/resources/whostoppedthemusic-test.mixins.json
├── fabric/build.gradle
├── fabric/src/main/java/xyz/pyrehaven/whostoppedthemusic/fabric/WhoStoppedTheMusicFabric.java
├── fabric/src/main/resources/fabric.mod.json
├── fabric/src/test/java/xyz/pyrehaven/whostoppedthemusic/ContextResolverTest.java
├── fabric/src/test/java/xyz/pyrehaven/whostoppedthemusic/DeckTest.java
├── fabric/src/test/java/xyz/pyrehaven/whostoppedthemusic/LocalAudioTest.java
├── fabric/src/test/java/xyz/pyrehaven/whostoppedthemusic/MusicFolderTest.java
├── fabric/src/test/java/xyz/pyrehaven/whostoppedthemusic/OverflowMotionTest.java
├── fabric/src/test/java/xyz/pyrehaven/whostoppedthemusic/SettingsTest.java
├── fabric/src/test/java/xyz/pyrehaven/whostoppedthemusic/TrackNamesTest.java
├── fabric/src/test/resources/audio/README.txt
├── fabric/src/test/resources/audio/mono.ogg
├── fabric/src/test/resources/audio/stereo.mp3
├── neoforge-smoke/build.gradle
├── neoforge/build.gradle
├── neoforge/src/main/java/xyz/pyrehaven/whostoppedthemusic/neoforge/WhoStoppedTheMusicNeoForge.java
├── neoforge/src/main/resources/META-INF/neoforge.mods.toml
├── tools/LinkCheck.java
├── build.gradle
├── settings.gradle
├── gradle.properties
├── gradlew
├── gradlew.bat
├── .github/workflows/build.yml
├── docs/ARCHITECTURE.md
├── docs/CONFIGURATION.md
└── gradle/wrapper/gradle-wrapper.properties
```
