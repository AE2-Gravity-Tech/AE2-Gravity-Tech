package com.lumina.twinstar.client.order;

import com.lumina.bridge.screen.Brush;
import com.lumina.twinstar.order.ItemMark;

/** Small one-colour icons, each a pattern of pixels ('#' = set). A mark: hollow ring = auto, arrow down = avoid, check mark = free, padlock = keep. */
final class Icons {
    /** the crafting graph button: a node with two branches */
    static final String[] TREE = {
            "...###...",
            "...#.#...",
            "...###...",
            "....#....",
            ".#######.",
            ".#.....#.",
            "###...###",
            "#.#...#.#",
            "###...###"};
    /** a loop of the crafting graph: a ring with an arrow head */
    static final String[] LOOP = {
            "..###.#",
            ".#...##",
            "#...###",
            "#......",
            "#.....#",
            ".#...#.",
            "..###.."};

    /** "missing" on the crafting graph (drawn dark on an orange tab) */
    static final String[] EXCLAIM = {
            ".##.",
            ".##.",
            ".##.",
            ".##.",
            ".##.",
            "....",
            ".##.",
            ".##."};
    /** 強制下單: a bolt (start now, whatever is lacking) */
    static final String[] FORCE = {
            "...###.",
            "..###..",
            ".###...",
            "#######",
            "...###.",
            "..###..",
            ".##...."};
    /** an infinite source */
    static final String[] INFINITE = {
            ".##...##.",
            "#..#.#..#",
            "#...#...#",
            "#..#.#..#",
            ".##...##."};

    /** open / close / still loading (the theory viewer's items) */
    static final String[] PLUS = {
            "..#..",
            "..#..",
            "#####",
            "..#..",
            "..#.."};
    /** the theory viewer button: a magnifying glass */
    static final String[] LENS = {
            ".###....",
            "#...#...",
            "#...#...",
            "#...#...",
            ".####...",
            "....##..",
            ".....##.",
            "......##"};
    static final String[] MINUS = {
            ".....",
            ".....",
            "#####",
            ".....",
            "....."};
    static final String[] DOTS = {
            ".....",
            ".....",
            "#.#.#",
            ".....",
            "....."};
    /** the engine's own choice of route */
    static final String[] STAR = {
            "...#...",
            "...#...",
            "#######",
            ".#####.",
            "..###..",
            ".##.##.",
            "#.....#"};

    private static final String[] AUTO = {
            "..###..",
            ".#...#.",
            "#.....#",
            "#.....#",
            "#.....#",
            ".#...#.",
            "..###.."};
    private static final String[] AVOID = {
            "...#...",
            "...#...",
            "...#...",
            "#..#..#",
            ".#.#.#.",
            "..###..",
            "...#..."};
    private static final String[] KEEP = {
            "..###..",
            ".#...#.",
            ".#...#.",
            "#######",
            "###.###",
            "###.###",
            "#######"};
    private static final String[] FREE = {
            "......#",
            ".....##",
            "#...##.",
            "##.##..",
            ".###...",
            "..#....",
            "......."};

    /** ↩ of the back button */
    static final String[] BACK = {
            ".......##",
            ".......##",
            "..#....##",
            ".##....##",
            "#########",
            "#########",
            ".##......",
            "..#......"};
    /** what an item goes into, and how it is made */
    static final String[] UP_ARROW = {"..#..", ".###.", "#####", "..#..", "..#.."};
    static final String[] DOWN_ARROW = {"..#..", "..#..", "#####", ".###.", "..#.."};
    /** a recipe for a machine that the pattern does not name: a cog */
    static final String[] MACHINE = {
            ".....##.....",
            ".##.####.##.",
            ".##########.",
            "..########..",
            ".####..####.",
            "####....####",
            "####....####",
            ".####..####.",
            "..########..",
            ".##########.",
            ".##.####.##.",
            ".....##....."};

    private Icons() {
    }

    static String[] pixelsOf(ItemMark mark) {
        return switch (mark) {
            case AUTO -> AUTO;
            case AVOID -> AVOID;
            case FREE -> FREE;
            case KEEP -> KEEP;
        };
    }

    static void draw(Brush g, String[] pixels, double x, double y, int color) {
        for (int row = 0; row < pixels.length; row++)
            for (int col = 0, end; col < pixels[row].length(); col = end + 1) {
                end = col;
                while (end < pixels[row].length() && pixels[row].charAt(end) == '#')
                    end++;
                if (end > col)
                    g.fill(x + col, y + row, end - col, 1, color);
            }
    }
}
