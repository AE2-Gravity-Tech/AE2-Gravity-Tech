package com.lumina.bridge.look;

import com.lumina.bridge.content.Wear.Piece;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What armour looks like on a body: faces for each part of it, from the part's own joint, in sixteenths of a block with y downwards, as the game's bodies are. The build makes the
 * file of them out of the model. Their picture is a strip of moving ones; its left half is the armour and its right half what of it glows.
 */
public final class Worn {
    public enum Part {
        HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG
    }

    /** @param at x, y, z, u, v for each of four corners; u over the left half of the strip, v over one picture of it */
    public record Face(float nx, float ny, float nz, float[] at) {
    }

    /** What glows lies so far over the rest, in sixteenths. */
    public static final float OVER = 0.02f;
    private static final int PICTURES = 60, MILLIS = 50;
    private static final Map<String, Map<Piece, Map<Part, List<Face>>>> READ = new HashMap<>();

    private Worn() {
    }

    /** The picture of the strip to show now. */
    public static int picture() {
        return (int) (System.currentTimeMillis() / MILLIS % PICTURES);
    }

    public static float v(float v, int picture) {
        return (picture + v) / PICTURES;
    }

    /** @param path assets/…/worn/….txt, one line for a face */
    public static synchronized Map<Part, List<Face>> of(String path, Piece piece) {
        return READ.computeIfAbsent(path, Worn::read).getOrDefault(piece, Map.of());
    }

    private static Map<Piece, Map<Part, List<Face>>> read(String path) {
        Map<Piece, Map<Part, List<Face>>> out = new HashMap<>();
        try (InputStream in = Worn.class.getResourceAsStream("/" + path); BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                String[] words = line.split(" ");
                float[] numbers = new float[words.length - 2];
                for (int i = 0; i < numbers.length; i++)
                    numbers[i] = Float.parseFloat(words[i + 2]);
                float[] at = new float[20];
                System.arraycopy(numbers, 3, at, 0, at.length);
                out.computeIfAbsent(Piece.valueOf(words[0]), p -> new HashMap<>()).computeIfAbsent(Part.valueOf(words[1]), p -> new ArrayList<>())
                        .add(new Face(numbers[0], numbers[1], numbers[2], at));
            }
        } catch (IOException e) {
            throw new IllegalStateException(path, e);
        }
        return out;
    }
}
