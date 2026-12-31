package com.lumina.corelib.settings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsFileTest {
    private final List<String> said = new ArrayList<>();
    private final SettingsFile file = new SettingsFile((what, e) -> said.add(what));
    private final Setting effects = file.flag("effects", true, "Whether");
    private final Setting most;
    private final Setting speed;

    SettingsFileTest() {
        file.section("machines", "Machines");
        most = file.whole("most", Long.MAX_VALUE, 0, Long.MAX_VALUE, "The most\nof two lines");
        speed = file.real("speed", 0.5, 0, 2, "How fast");
    }

    @Test
    void aNewFileHasTheUsualValuesAndIsReadBack(@TempDir Path folder) throws Exception {
        Path path = folder.resolve("config/a.toml");
        file.open(path);
        assertEquals(Long.MAX_VALUE, most.whole());
        effects.set(false);
        file.open(path);
        assertFalse(effects.on());
        assertEquals(0.5, speed.real());
        assertTrue(Files.readAllLines(path).contains("[machines]"));
        assertTrue(said.isEmpty());
    }

    @Test
    void whatNewerGamesWroteIsRead(@TempDir Path folder) throws Exception {
        Path path = folder.resolve("a.toml");
        Files.write(path, List.of("#Whether", "effects = false", "", "#Machines", "[machines]", "\t#The most", "\tmost = 1_000 # so many", "\tspeed = 7.0"));
        file.open(path);
        assertFalse(effects.on());
        assertEquals(1000, most.whole());
        assertEquals(0.5, speed.real(), "outside its range: as usual");
        assertEquals(1, said.size());
    }

    @Test
    void aServersGoOverOnesOwnUntilOneLeaves() {
        most.set(5);
        var told = file.tell();
        most.set(9);
        file.told(told);
        assertEquals(5, most.whole());
        file.own();
        assertEquals(9, most.whole());
    }
}
