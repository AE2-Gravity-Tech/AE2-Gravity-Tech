package com.lumina.corelib.settings;

import com.lumina.bridge.data.Data;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * A file of numbers and switches somebody may change, the same on every version of the game: sections, what each is for, its range and its usual value above
 * it. It is written as TOML, as the newer games' own settings are, so a file those wrote is read too. What is not in it or makes no sense is as usual.
 */
public final class SettingsFile {
    private record Section(String name, String about, List<Setting> settings) {
    }

    private final Map<String, Section> sections = new LinkedHashMap<>();
    private final BiConsumer<String, Exception> warn;
    private Section now;
    private Path path;

    /** @param warn what to do with a complaint */
    public SettingsFile(BiConsumer<String, Exception> warn) {
        this.warn = warn;
        section("", "");
    }

    /** Those after this are in it. */
    public SettingsFile section(String name, String about) {
        now = new Section(name, about, new ArrayList<>());
        sections.put(name, now);
        return this;
    }

    private Setting add(Setting setting) {
        now.settings.add(setting);
        return setting;
    }

    public Setting whole(String name, long usual, long least, long most, String about) {
        return add(new Setting(this, name, Setting.Kind.WHOLE, usual, usual, least, most, about));
    }

    public Setting real(String name, double usual, double least, double most, String about) {
        return add(new Setting(this, name, Setting.Kind.REAL, (long) usual, usual, least, most, about));
    }

    public Setting flag(String name, boolean usual, String about) {
        return add(new Setting(this, name, Setting.Kind.FLAG, usual ? 1 : 0, usual ? 1 : 0, 0, 1, about));
    }

    /** Reads it, and writes it again when something is missing in it. */
    public void open(Path file) {
        path = file;
        Map<String, String> found = new HashMap<>();
        if (Files.exists(file))
            try {
                found = read(Files.readAllLines(file, StandardCharsets.UTF_8));
            } catch (IOException e) {
                warn.accept("the settings in " + file + " cannot be read; the usual ones are used", e);
                usual();
                return;     // not written over
            }
        boolean whole = true;
        for (Section section : sections.values())
            for (Setting each : section.settings) {
                String text = found.get(key(section, each));
                whole &= text != null;
                if (!each.read(text) && text != null)
                    warn.accept(file + ": " + key(section, each) + " = " + text + " is not possible; it is taken as " + each.text(), null);
            }
        if (!whole)
            save();
    }

    private void usual() {
        sections.values().forEach(section -> section.settings.forEach(each -> each.read(null)));
    }

    private static String key(Section section, Setting setting) {
        return section.name.isEmpty() ? setting.name() : section.name + "." + setting.name();
    }

    /** By section and name. */
    static Map<String, String> read(List<String> lines) {
        Map<String, String> out = new HashMap<>();
        String section = "";
        for (String each : lines) {
            String line = each.indexOf('#') >= 0 ? each.substring(0, each.indexOf('#')).trim() : each.trim();
            if (line.startsWith("[") && line.endsWith("]"))
                section = line.substring(1, line.length() - 1).trim() + ".";
            else if (line.indexOf('=') > 0)
                out.put(section + line.substring(0, line.indexOf('=')).trim().replace("\"", ""), line.substring(line.indexOf('=') + 1).trim());
        }
        return out;
    }

    /** As it is now. */
    List<String> written() {
        List<String> out = new ArrayList<>();
        for (Section section : sections.values()) {
            if (section.settings.isEmpty())
                continue;
            String in = section.name.isEmpty() ? "" : "\t";
            if (!section.name.isEmpty()) {
                out.add("");
                out.add("#" + section.about);
                out.add("[" + section.name + "]");
            }
            for (Setting each : section.settings) {
                for (String line : each.about().split("\n"))
                    out.add(in + "#" + line);
                out.add(in + "#Default: " + each.usualText());
                if (each.kind() != Setting.Kind.FLAG)
                    out.add(in + "#Range: " + each.rangeText());
                out.add(in + each.name() + " = " + each.text());
            }
        }
        return out;
    }

    void save() {
        if (path == null)
            return;
        try {
            Files.createDirectories(path.toAbsolutePath().getParent());
            Files.write(path, written(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            warn.accept("the settings could not be written to " + path, e);
        }
    }

    // ── a server's, on its players' computers ──

    public Data tell() {
        Data out = new Data();
        for (Section section : sections.values())
            for (Setting each : section.settings)
                out.putString(key(section, each), each.text());
        return out;
    }

    /** What the server goes by, until {@link #own}. */
    public void told(Data said) {
        for (Section section : sections.values())
            for (Setting each : section.settings)
                each.told(said.contains(key(section, each)) ? said.getString(key(section, each)) : null);
    }

    public void own() {
        told(new Data());
    }
}
