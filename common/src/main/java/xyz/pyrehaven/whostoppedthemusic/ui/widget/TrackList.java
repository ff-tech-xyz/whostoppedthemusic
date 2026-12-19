package xyz.pyrehaven.whostoppedthemusic.ui.widget;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import xyz.pyrehaven.whostoppedthemusic.Settings;
import xyz.pyrehaven.whostoppedthemusic.WhoStoppedTheMusic;
import xyz.pyrehaven.whostoppedthemusic.music.Deck;
import xyz.pyrehaven.whostoppedthemusic.music.MusicDirector;
import xyz.pyrehaven.whostoppedthemusic.music.Track;
import xyz.pyrehaven.whostoppedthemusic.music.TrackNames;
import xyz.pyrehaven.whostoppedthemusic.ui.CassetteArtwork;
import xyz.pyrehaven.whostoppedthemusic.ui.OverflowText;
import xyz.pyrehaven.whostoppedthemusic.ui.Theme;
import xyz.pyrehaven.whostoppedthemusic.ui.TransportButton;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

public final class TrackList extends SmoothList<TrackList.Row> {
    private final Settings settings;
    private final Consumer<Track> remove;
    private String query = "";
    private int rowHeight = Theme.TRACK_HEIGHT;
    private Consumer<Track> drag;
    private Predicate<String> contains;
    private Supplier<List<Deck.Entry>> songs;

    private String focusedId;
    private String insertedId;
    private long insertedAt;

    public void inserted(String id) {
        insertedId = id;
        insertedAt = Util.getMillis();
    }

    /** Compact drag rows and cassette rows share the same search, scroll and input owner. */
    public void library(Consumer<Track> drag, Predicate<String> contains) {
        this.drag = drag;
        this.contains = contains;
        rowHeight = Theme.LIBRARY_ROW;
        filter(query);
    }

    public void songs(Supplier<List<Deck.Entry>> songs) {
        this.songs = songs;
        refresh();
    }

    public void refresh() {
        double position = scrollAmount();
        filter(query);
        setScrollAmount(position);
    }

    public String focusedId() { return focusedId; }

    public void selectSong(String id) {
        focus(id);
        children().stream().filter(r -> id.equals(r.songId)).findFirst().ifPresent(this::centerScrollOn);
    }

    private void focus(String id) {
        focusedId = id;
    }

    public TrackList(Minecraft client, Settings settings, int x, int y, int width, int height) {
        this(client, settings, x, y, width, height, null);
    }

    public TrackList(Minecraft client, Settings settings, int x, int y, int width, int height,
                     Consumer<Track> remove) {
        super(client, width, height, y, Theme.TRACK_HEIGHT);
        this.settings = settings;
        this.remove = remove;
        setX(x);
        filter("");
    }

    public void filter(String query) {
        this.query = query.trim();
        clearEntries();
        if (songs != null) {
            for (var entry : songs.get()) {
                var track = WhoStoppedTheMusic.LIBRARY.find(entry.id()).orElse(null);
                addEntry(new Row(track, track == null ? Component.literal(entry.id()) : track.title(), entry.id()), rowHeight);
            }
            if (songs.get().stream().noneMatch(e -> e.id().equals(focusedId))) {
                focus(songs.get().isEmpty() ? null : songs.get().getFirst().id());
            }
            setScrollAmount(0);
            return;
        }
        record Match(Track track, int rank) { }
        var matches = WhoStoppedTheMusic.LIBRARY.tracks().stream()
                .filter(track -> remove == null || track.local() != null)
                .map(track -> {
                    var metadata = track.metadata();
                    return new Match(track, TrackNames.searchRank(this.query,
                            new TrackNames.Metadata(metadata.title().getString(), metadata.artist().getString()), track.id()));
                })
                .filter(match -> match.rank() != Integer.MAX_VALUE)
                .sorted(Comparator.comparingInt(Match::rank).thenComparingInt(match ->
                        drag != null && this.query.isEmpty() ? libraryKind(match.track()).ordinal() : 0)).toList();
        Track.Kind previous = null;
        for (var match : matches) {
            var track = match.track();
            var kind = drag != null ? libraryKind(track) : track.kind();
            if (this.query.isEmpty() && previous != kind) {
                addEntry(new Row(null, Component.translatable("whostoppedthemusic.section." + kind.name().toLowerCase(Locale.ROOT))), Theme.TRACK_HEADER_HEIGHT);
                previous = kind;
            }
            addEntry(new Row(track, track.title()), rowHeight);
        }
        setScrollAmount(0);
    }

    public void layout(int x, int y, int width, int height) {
        double position = scrollAmount() / rowHeight;
        int newRowHeight = drag != null ? Theme.LIBRARY_ROW : compact() ? Theme.COMPACT_ROW
                : Math.max(height * 2 / 3, Theme.LABEL_MIN_TAPE_HEIGHT + Theme.GAP);
        updateSizeAndPosition(width, height, x, y);
        if (rowHeight != newRowHeight) {
            rowHeight = newRowHeight;
            filter(query);
        }
        setScrollAmount(position * rowHeight);
    }

    /** The Basic picker and Add music: one line per song, not full cassettes. */
    private boolean compact() { return songs == null && drag == null; }

    private void toggleTick(Track track) {
        settings.setTicked(track.id(), !settings.ticked(track.id()));
        MusicDirector.get(minecraft).playlistChanged();
    }

    private static Track.Kind libraryKind(Track track) {
        return !track.id().startsWith("minecraft:") ? Track.Kind.LOCAL : track.kind();
    }

    @Override protected int wheelRowHeight() { return rowHeight; }

    @Override public int getRowWidth() { return getWidth() - Theme.TRACK_SCROLLBAR_SPACE; }
    @Override protected void extractListBackground(GuiGraphicsExtractor graphics) { }
    @Override protected void extractListSeparators(GuiGraphicsExtractor graphics) { }

    public final class Row extends ContainerObjectSelectionList.Entry<Row> {
        private final Track track;
        private final Component title;
        private final String songId;
        private final Button tick;
        private final Button play;
        private final Button tape;

        private Row(Track track, Component title) {
            this(track, title, track == null ? null : track.id());
        }

        private Row(Track track, Component title, String songId) {
            this.track = track;
            this.title = title;
            this.songId = songId;
            tick = new Button(0, 0, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT, title, button -> toggleTick(track), supplier -> supplier.get()) {
                @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
                    extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
                }
                @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
                    boolean picked = settings.ticked(track.id());
                    setMessage(Component.translatable("whostoppedthemusic.setting_state", title,
                            Component.translatable(picked ? "whostoppedthemusic.picked" : "whostoppedthemusic.not_picked")));
                    Theme.checkbox(graphics, getX(), getY(), getHeight(), picked, Theme.hot(this));
                }
            };
            play = remove == null ? new TransportButton(0, 0, Theme.TRACK_PLAY_WIDTH, TransportButton.Action.PLAY,
                    () -> MusicDirector.get(minecraft).play(track))
                    : Theme.button(0, 0, Theme.TRACK_REMOVE_WIDTH, Component.translatable("whostoppedthemusic.remove"),
                            button -> remove.accept(track));
            tape = new Button(0, 0, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT, title, button -> {
                if (songs != null) selectSong(songId);
                else if (drag != null && !contains.test(songId)) drag.accept(track);
                else if (compact() && remove == null && track != null) toggleTick(track);
            }, supplier -> supplier.get()) {
                private final CassetteArtwork artwork = new CassetteArtwork();
                private final OverflowText line = new OverflowText();
                @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
                    extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
                }
                @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
                    if (drag != null) {
                        artwork.drawCase(graphics, this, track, contains.test(songId));
                    } else if (compact() && track != null) {
                        // Text only: the row behind draws the pick, hover and playing states.
                        var font = minecraft.font;
                        boolean playing = MusicDirector.get(minecraft).playing(track);
                        var label = playing ? Component.translatable("whostoppedthemusic.scenario.playing_prefix").append(title)
                                .withStyle(style -> style.withBold(true)) : title.copy();
                        if (!track.playable()) label.append(Component.translatable("whostoppedthemusic.cant_play_suffix"));
                        var description = track.metadata().description();
                        if (playing) description = description.copy().append(Component.translatable("whostoppedthemusic.scenario.playing"));
                        if (!description.equals(getMessage())) {
                            setMessage(description);
                            setTooltip(Tooltip.create(description));
                        }
                        line.draw(graphics, font, label, getX() + Theme.GAP, getRight() - Theme.GAP,
                                getY() + (getHeight() - font.lineHeight) / 2 + Theme.BORDER,
                                track.playable() ? Theme.TEXT : Theme.MUTED, false, false, isHovered());
                    } else if (track == null) artwork.drawMissing(graphics, this, title);
                    else artwork.drawTrack(graphics, this, track, MusicDirector.get(minecraft));
                    if (songs != null && songId.equals(focusedId)) graphics.outline(getX(), getY(), getWidth(), getHeight(), Theme.ORANGE);
                }
            };
            if (track != null) {
                if (remove == null) play.setMessage(Component.translatable("whostoppedthemusic.play_track", title));
                tick.setTooltip(Tooltip.create(Component.translatable("whostoppedthemusic.select_track", title)));
                play.setTooltip(Tooltip.create(Component.translatable(
                        "whostoppedthemusic." + (remove == null ? "play_track" : "remove_track"), title)));
            }
        }

        @VersionGated("26.4+") public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            extractContent(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), hovered, Gui264.partialTicks(graphics));
        }
        @Override @VersionGated("26.1-26.3") public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {
            if (songId == null) {
                // Section titles: bold text over a hairline; orange stays for picked/playing.
                graphics.text(minecraft.font, title.copy().withStyle(style -> style.withBold(true)), getContentX() + Theme.GAP,
                        getContentY() + Theme.GAP / 2, Theme.TEXT, false);
                Theme.divider(graphics, getContentX(), getContentRight(), getContentY() + Theme.GAP / 2 + minecraft.font.lineHeight + Theme.ACCENT);
                return;
            }
            if (songs != null || drag != null) {
                tape.setRectangle(getContentWidth(), getContentHeight() - Theme.GAP, getContentX(), getContentY());
                graphics.pose().pushMatrix();
                if (songId.equals(insertedId)) {
                    double progress = Math.clamp((Util.getMillis() - insertedAt) / (double) Theme.INSERT_MILLIS, 0, 1);
                    graphics.pose().translate((float) ((1 - progress) * (1 - progress) * Theme.DRAG_WIDTH), 0);
                    if (progress == 1) insertedId = null;
                }
                Gui264.extract(tape, graphics, mouseX, mouseY, delta);
                graphics.pose().popMatrix();
                return;
            }
            // One line: [pick] [song name ............] [play] (Add music: [song name ...] [Remove]).
            int x = getContentX();
            int controlY = getContentY() + (getContentHeight() - Theme.CONTROL_HEIGHT) / 2;
            boolean picked = remove == null && settings.ticked(track.id());
            boolean playing = MusicDirector.get(minecraft).playing(track);
            Theme.rowBackground(graphics, x, controlY, getContentWidth(), Theme.CONTROL_HEIGHT, picked,
                    Theme.hot(tape) || remove == null && Theme.hot(tick), playing);
            play.setPosition(getContentRight() - play.getWidth(), controlY);
            int tapeX = x;
            if (remove == null) {
                tick.setRectangle(Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT, x + Theme.ACCENT, controlY);
                tapeX = tick.getRight();
            }
            tape.setRectangle(play.getX() - tapeX, Theme.CONTROL_HEIGHT, tapeX, controlY);
            play.active = remove != null || track.playable();
            if (remove == null && !track.playable()) {
                var unavailable = Component.translatable("whostoppedthemusic.cant_play", track.title());
                play.setMessage(unavailable);
                play.setTooltip(Tooltip.create(unavailable));
            }
            if (remove == null) Gui264.extract(tick, graphics, mouseX, mouseY, delta);
            Gui264.extract(tape, graphics, mouseX, mouseY, delta);
            Gui264.extract(play, graphics, mouseX, mouseY, delta);
        }

        @Override public List<? extends GuiEventListener> children() { return songId == null ? List.of() : songs != null || drag != null ? List.of(tape) : remove == null ? List.of(tick, tape, play) : List.of(tape, play); }
        @Override public List<? extends NarratableEntry> narratables() { return songId == null ? List.of() : songs != null || drag != null ? List.of(tape) : remove == null ? List.of(tick, tape, play) : List.of(tape, play); }
    }
}
