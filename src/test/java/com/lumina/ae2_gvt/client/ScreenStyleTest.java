package com.lumina.ae2_gvt.client;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/**
 * AE2 refuses a screen style that reaches one file twice, and the screen then silently never opens. AE2's common.json already
 * includes the palette (and, on some versions, the toolbox), so no screen may include those next to it.
 */
class ScreenStyleTest {
    private static final Path SCREENS = Path.of("src/main/resources/assets/ae2/screens");

    @Test
    void noScreenIncludesWhatCommonAlreadyDoes() throws IOException {
        try (var files = Files.walk(SCREENS)) {
            for (var file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                var style = Files.readString(file);
                if (!style.contains("common/common.json\""))
                    continue;
                assertFalse(style.contains("common/toolbox.json\"") || style.contains("common/palette.json\""),
                        file + " includes a style that common.json already includes");
            }
        }
    }
}
