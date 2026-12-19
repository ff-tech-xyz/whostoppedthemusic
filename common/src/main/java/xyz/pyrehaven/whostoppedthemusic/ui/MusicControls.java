package xyz.pyrehaven.whostoppedthemusic.ui;

import static xyz.pyrehaven.whostoppedthemusic.ui.Theme.text;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.network.chat.Component;
import xyz.pyrehaven.whostoppedthemusic.JukeboxSetting;
import xyz.pyrehaven.whostoppedthemusic.Mode;
import xyz.pyrehaven.whostoppedthemusic.Settings;
import xyz.pyrehaven.whostoppedthemusic.music.MusicDirector;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioConfig;
import xyz.pyrehaven.whostoppedthemusic.music.custom.ScenarioId;
import xyz.pyrehaven.whostoppedthemusic.ui.custom.ApplyToAllPopup;
import xyz.pyrehaven.whostoppedthemusic.ui.custom.ScenarioLabels;
import xyz.pyrehaven.whostoppedthemusic.ui.custom.Toggle;
import xyz.pyrehaven.whostoppedthemusic.ui.widget.SettingButton;
import xyz.pyrehaven.whostoppedthemusic.compat.Compat;
import xyz.pyrehaven.whostoppedthemusic.compat.Gui264;
import xyz.pyrehaven.whostoppedthemusic.compat.VersionGated;

/** Shared controls observe the director; panels own their placement. */
public final class MusicControls {
    private final Minecraft client;
    private final Settings settings;
    private TransportButton primary;
    private TransportButton next;
    private TransportButton previous;
    private Button stop;
    private SettingButton frequency;
    private SettingButton jukebox;
    private final Supplier<List<ScenarioId>> scenarios;
    private boolean conciseSettings;
    private int dividerY = -1;
    private int dividerLeft;
    private int dividerRight;

    public MusicControls(Minecraft client, Settings settings) {
        this(client, settings, () -> {
            var resolution = MusicDirector.get(client).customPlayback().resolution();
            return resolution == null ? List.of() : resolution.winners();
        });
    }

    public MusicControls(Minecraft client, Settings settings, Supplier<List<ScenarioId>> scenarios) {
        this.client = client;
        this.settings = settings;
        this.scenarios = scenarios;
    }

    /** Frequency and Jukebox, one under the other. */
    public void settings(int x, int y, int width, Consumer<AbstractWidget> add) {
        scenarioSettings(x, y, width, add);
    }

    public void scenarioSettings(int x, int y, int width, Consumer<AbstractWidget> add) {
        scenarioSettings(x, y, width, add, false);
    }

    public void scenarioSettings(int x, int y, int width, Consumer<AbstractWidget> add, boolean concise) {
        scenarioSettings(x, y, width, Theme.ROW, 0, add, concise);
    }

    /** Frequency at (x, y); Jukebox {@code dy} below and {@code dx} to the right. */
    public void scenarioSettings(int x, int y, int width, int dy, int dx, Consumer<AbstractWidget> add, boolean concise) {
        conciseSettings = concise;
        var help = custom() ? text("apply_all_hint") : Component.empty();
        frequency = new SettingButton(x, y, width, text("frequency_short"), help, frequencyLabel(), frequencyValue(), button -> {
            if (custom()) {
                var values = ScenarioConfig.Frequency.values();
                var value = values[(currentFrequency().ordinal() + 1) % values.length];
                editScenarios(c -> c.withFrequency(value));
            } else {
                var option = client.options.musicFrequency();
                var values = MusicManager.MusicFrequency.values();
                option.set(values[(option.get().ordinal() + 1) % values.length]);
            }
            updateSettings();
        }, () -> {
            if (!custom()) return;
            var value = currentFrequency();
            Compat.setScreen(client, new ApplyToAllPopup(Compat.screen(client), frequency, () -> settings.applyFrequencyToAll(value)));
        });
        jukebox = new SettingButton(x + dx, y + dy, width, text("jukebox_short"), help, jukeboxLabel(), jukeboxValue(), button -> {
            if (custom()) {
                var value = currentJukebox().next();
                editScenarios(c -> c.withJukebox(value));
            } else settings.setJukebox(settings.jukebox().next());
            updateSettings();
        }, () -> {
            if (!custom()) return;
            var value = currentJukebox();
            Compat.setScreen(client, new ApplyToAllPopup(Compat.screen(client), jukebox, () -> settings.applyJukeboxToAll(value)));
        });

        add.accept(frequency);
        add.accept(jukebox);
    }

    private boolean custom() { return settings.mode() == Mode.CUSTOM; }

    private ScenarioConfig config(ScenarioId id) {
        return settings.scenario(id, MusicDirector.get(client).customPlayback().defaults(id).config());
    }

    private void editScenarios(UnaryOperator<ScenarioConfig> edit) {
        for (var id : List.copyOf(scenarios.get())) {
            settings.setScenario(id, edit.apply(config(id)), MusicDirector.get(client).customPlayback().defaults(id).config());
        }
    }

    private ScenarioConfig.Frequency currentFrequency() {
        return scenarios.get().stream().map(this::config).map(ScenarioConfig::frequency)
                .max(Comparator.naturalOrder()).orElse(ScenarioConfig.Frequency.CONSTANT);
    }

    private JukeboxSetting currentJukebox() {
        return scenarios.get().stream().map(this::config).anyMatch(c -> c.jukebox() == JukeboxSetting.PAUSE_MUSIC)
                ? JukeboxSetting.PAUSE_MUSIC : JukeboxSetting.PLAY_OVER;
    }

    public void updateSettings() {
        if (frequency == null) return;
        frequency.label(frequencyLabel(), frequencyValue());
        jukebox.label(jukeboxLabel(), jukeboxValue());
        frequency.active = jukebox.active = !custom() || !scenarios.get().isEmpty();
    }

    /**
     * The same right-hand player on Basic and Custom, on one grid (GAP 6, rows of 26):
     * settings (Frequency, Jukebox, Smooth fades), a hairline, then transport (Previous, Play,
     * Next; Basic adds Stop and Shuffle, Custom names what's playing) and the current cassette.
     * The Music volume slider stands at the far right.
     */
    public void player(int x, int y, int width, int bottom, Consumer<AbstractWidget> add) {
        var director = MusicDirector.get(client);
        settings(x, y, width, add);
        var fades = new Toggle(text("fades_short"), text("fades"), settings::fades, () -> settings.setFades(!settings.fades()));
        fades.hint(text("fades_hint"));
        fades.setRectangle(width, Theme.CONTROL_HEIGHT, x, y + Theme.ROW * 2);
        add.accept(fades);
        int third = (width - Theme.GAP * 2) / 3;
        int transportY = y + Theme.ROW * 3;
        dividerY = transportY - Theme.GAP / 2 - Theme.BORDER;
        dividerLeft = x;
        dividerRight = x + width;
        previous = new TransportButton(x, transportY, third, TransportButton.Action.PREVIOUS, director::previous);
        add.accept(previous);
        transport(x + third + Theme.GAP, transportY, width - third * 2 - Theme.GAP * 2, third, add);
        int tapeY = transportY + Theme.ROW;
        if (!custom()) {
            int stopWidth = Math.min(Theme.BASIC_STOP_WIDTH, client.font.width(text("stop")) + Theme.GAP * 2);
            stop = Theme.button(x, tapeY, stopWidth, text("stop"), button -> {
                director.stop();
                update();
            });
            stop.setTooltip(Tooltip.create(text("stop")));
            add.accept(stop);
            // The same on/off switch as Smooth fades, Interrupt and Active.
            var shuffle = new Toggle(text("shuffle_short"), text("shuffle_short"), settings::shuffle, () -> {
                settings.setShuffle(!settings.shuffle());
                director.playlistChanged();
            });
            shuffle.setRectangle(width - stopWidth - Theme.GAP, Theme.CONTROL_HEIGHT, x + stopWidth + Theme.GAP, tapeY);
            add.accept(shuffle);
            tapeY += Theme.ROW;
        } else {
            var caption = new Button(x, tapeY, width, Theme.LINE, Component.empty(), button -> {}, supplier -> supplier.get()) {
                private final OverflowText line = new OverflowText();
                @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
                    extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
                }
                @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
                    var ids = scenarios.get();
                    var label = text("scenario.now", ScenarioLabels.names(ids));
                    if (!ids.isEmpty() && !ScenarioLabels.fixed(ids.getFirst())) label.append(text("scenario.priority", config(ids.getFirst()).priority()));
                    var resolution = MusicDirector.get(client).customPlayback().resolution();
                    if (resolution != null && resolution.night()) label.append(text("scenario.at_night"));
                    setMessage(label);
                    setTooltip(Tooltip.create(label));
                    line.draw(graphics, client.font, label, getX(), getRight(), getY(), Theme.ARTIST, true, false, isHovered());
                }
            };
            add.accept(caption);
            tapeY += Theme.LINE + Theme.GAP;
        }
        var tapeSize = CassetteArtwork.size(width, bottom - tapeY);
        var tape = new Button(x + (width - tapeSize.width()) / 2, tapeY, tapeSize.width(), tapeSize.height(),
                Component.empty(), button -> {}, supplier -> supplier.get()) {
            private final CassetteArtwork artwork = new CassetteArtwork();
            @VersionGated("26.4+") protected void extractContents(GuiGraphicsExtractor graphics) {
                extractContents(graphics, Gui264.mouseX(graphics), Gui264.mouseY(graphics), Gui264.partialTicks(graphics));
            }
            @Override @VersionGated("26.1-26.3") protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
                artwork.drawPlayer(graphics, this, director);
            }
        };
        add.accept(tape);
        add.accept(new MusicVolumeSlider(client, x + width + Theme.GAP, y, bottom - y));
        update();
    }

    /** Hairline between the settings and transport groups (drawn under the widgets). */
    public void decorate(GuiGraphicsExtractor graphics) {
        if (dividerY >= 0) Theme.divider(graphics, dividerLeft, dividerRight, dividerY);
    }

    public void transport(int x, int y, int width, Consumer<AbstractWidget> add) {
        transport(x, y, width, width, add);
    }

    /** Play/Pause ({@code width} wide) and Next ({@code nextWidth} wide) side by side. */
    public void transport(int x, int y, int width, int nextWidth, Consumer<AbstractWidget> add) {
        var director = MusicDirector.get(client);
        primary = new TransportButton(x, y, width, TransportButton.Action.PLAY, () -> {
            director.togglePlayback();
            update();
        });
        next = new TransportButton(x + width + Theme.GAP, y, nextWidth, TransportButton.Action.NEXT, () -> {
            director.next();
            update();
        });
        add.accept(primary);
        add.accept(next);
        update();
    }

    public void update() {
        updateSettings();
        var director = MusicDirector.get(client);
        if (previous != null) previous.active = director.canPrevious();
        if (stop != null) stop.active = director.active();
        primary.active = director.active() || director.canNext();
        primary.action(!director.active() ? TransportButton.Action.PLAY
                : director.paused() ? TransportButton.Action.RESUME : TransportButton.Action.PAUSE);
        next.active = director.canNext();
    }

    private Component frequencyValue() {
        return custom() ? MusicManager.MusicFrequency.valueOf(currentFrequency().name()).caption()
                : client.options.musicFrequency().get().caption();
    }

    private Component jukeboxValue() {
        return text("jukebox." + (custom() ? currentJukebox() : settings.jukebox()).name().toLowerCase(Locale.ROOT));
    }

    private Component frequencyLabel() {
        if (custom() && conciseSettings) return text("frequency", MusicManager.MusicFrequency.valueOf(currentFrequency().name()).caption());
        if (custom()) return text("frequency.scenario", ScenarioLabels.names(scenarios.get()),
                MusicManager.MusicFrequency.valueOf(currentFrequency().name()).caption());
        return Component.translatable("whostoppedthemusic.frequency", client.options.musicFrequency().get().caption());
    }

    private Component jukeboxLabel() {
        if (custom() && conciseSettings) return text("jukebox", text("jukebox." + currentJukebox().name().toLowerCase(Locale.ROOT)));
        if (custom()) return text("jukebox.scenario", ScenarioLabels.names(scenarios.get()),
                text("jukebox." + currentJukebox().name().toLowerCase(Locale.ROOT)));
        return Component.translatable("whostoppedthemusic.jukebox",
                text("jukebox." + settings.jukebox().name().toLowerCase(Locale.ROOT)));
    }

}
