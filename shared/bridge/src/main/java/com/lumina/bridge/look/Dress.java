package com.lumina.bridge.look;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.content.BlockSpec;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What one of our blocks is drawn as in a formed structure.
 *
 * @param model  whose formed look comes first, by its model; null when all is in the layers
 * @param own    that block is the one that stands there, so turned as it is
 * @param layers what comes on top
 */
public record Dress(@Nullable BlockSpec model, boolean own, List<Layer> layers) {
    /** Not to be seen. */
    private static final Dress HIDDEN = new Dress(null, false, List.of());

    /**
     * @param picture in textures/block
     * @param clear   has clear places
     * @param glass   half clear, too
     * @param columns of tiles in the picture; 0 for one that is a single tile
     * @param pieces  by the side they are on, which another block there may hide
     * @param inside  those on no side
     */
    public record Layer(String picture, boolean clear, boolean glass, int columns, Map<Face, List<Piece>> pieces, List<Piece> inside) {
    }

    /** The world that is drawn. */
    public interface Blocks {
        /** Full name, "ae2_gvt:hub_port", of one of ours; null for any other. */
        @Nullable String at(int x, int y, int z);

        /** What the block there fills of its place: {@link Eighths}. */
        default int eighths(int x, int y, int z) {
            return Eighths.ALL;
        }
    }

    /** All that dress up, for one game. */
    public static final class Room {
        private final Map<String, BlockSpec> specs = new HashMap<>();
        private volatile @Nullable Looks looks;

        public void add(String id, BlockSpec spec) {
            specs.put(id, spec);
        }

        public void set(Looks looks) {
            this.looks = looks;
        }

        public @Nullable Looks looks() {
            return looks;
        }

        /** The block there is one of a formed structure. Any thread. */
        public boolean isFormed(String id, Pos pos) {
            Looks looks = this.looks;
            return looks != null && looks.at(pos, id) != null;
        }

        /** Pictures of all layers there may be. */
        public List<String> pictures() {
            List<String> out = new ArrayList<>();
            for (BlockSpec spec : specs.values()) {
                if (spec.joined() != null)
                    out.add(spec.joined().picture());
                if (spec.over() != null)
                    out.add(spec.over());
            }
            return out;
        }

        /** Null when the block there looks as it is. Any thread. */
        public @Nullable Dress of(String id, int x, int y, int z, Blocks blocks) {
            Looks looks = this.looks;
            BlockSpec own = specs.get(id);
            String shown = looks == null || own == null ? null : looks.at(Pos.of(x, y, z), id);
            if (shown != null && shown.isEmpty())
                return HIDDEN;
            boolean always = own != null && own.joined() != null && own.joined().always();
            String as = always && shown == null ? id : shown;
            BlockSpec spec = as == null ? null : specs.get(as);
            if (spec == null || !spec.formed() && spec.joined() == null)
                return null;
            List<Layer> layers = new ArrayList<>();
            if (spec.joined() != null) {
                Joined.Same same = (nx, ny, nz) -> {
                    String there = seen(looks, blocks, nx, ny, nz);
                    return as.equals(there) || always && (spec.joined().others().contains(there) || spec.nature().clear() && there != null && there.isEmpty());
                };
                int eighths = always ? blocks.eighths(x, y, z) : Eighths.ALL;
                Map<Face, List<Piece>> pieces = new EnumMap<>(Face.class);
                List<Piece> inside = new ArrayList<>();
                for (Face face : Face.values()) {
                    int nx = x + face.dx, ny = y + face.dy, nz = z + face.dz;
                    if (!same.at(nx, ny, nz) || always && blocks.eighths(nx, ny, nz) != Eighths.ALL)        // between two whole ones nothing shows
                        pieces.put(face, spec.joined().pieces(face, x, y, z, same, eighths, false));
                    if (eighths != Eighths.ALL)
                        inside.addAll(spec.joined().pieces(face, x, y, z, same, eighths, true));
                }
                boolean glass = spec.nature().clear();
                layers.add(new Layer(spec.joined().picture(), glass, glass, spec.joined().variants(), pieces, inside));
            }
            if (own.over() != null) {
                Map<Face, List<Piece>> pieces = new EnumMap<>(Face.class);
                for (Face face : Face.values())
                    pieces.put(face, List.of(Joined.over(face)));
                layers.add(new Layer(own.over(), true, false, 0, pieces, List.of()));
            }
            return new Dress(spec.joined() != null ? null : spec, spec == own, layers);
        }

        /** What a block is to the ones it might join: one that stands in for another is that one. */
        private @Nullable String seen(@Nullable Looks looks, Blocks blocks, int x, int y, int z) {
            String id = blocks.at(x, y, z);
            BlockSpec spec = id == null ? null : specs.get(id);
            String as = spec == null || looks == null ? null : looks.at(Pos.of(x, y, z), id);
            return as == null ? id : as;
        }
    }
}
