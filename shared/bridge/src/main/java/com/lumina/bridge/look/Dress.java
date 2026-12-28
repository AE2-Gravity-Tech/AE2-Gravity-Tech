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
    /**
     * @param picture in textures/block
     * @param clear   has clear places
     * @param columns of tiles in the picture; 0 for one that is a single tile
     */
    public record Layer(String picture, boolean clear, int columns, Map<Face, List<Piece>> pieces) {
    }

    /** The world that is drawn. */
    public interface Blocks {
        /** Full name, "ae2_gvt:hub_port", of one of ours; null for any other. */
        @Nullable String at(int x, int y, int z);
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
            String as = looks == null || own == null ? null : looks.at(Pos.of(x, y, z), id);
            BlockSpec spec = as == null ? null : specs.get(as);
            if (spec == null || !spec.formed() && spec.joined() == null)
                return null;
            List<Layer> layers = new ArrayList<>();
            if (spec.joined() != null) {
                Joined.Same same = (nx, ny, nz) -> as.equals(seen(looks, blocks, nx, ny, nz));
                Map<Face, List<Piece>> pieces = new EnumMap<>(Face.class);
                for (Face face : Face.values())
                    if (!same.at(x + face.dx, y + face.dy, z + face.dz))        // between two of them nothing shows
                        pieces.put(face, spec.joined().pieces(face, x, y, z, same));
                layers.add(new Layer(spec.joined().picture(), false, spec.joined().variants(), pieces));
            }
            if (own.over() != null) {
                Map<Face, List<Piece>> pieces = new EnumMap<>(Face.class);
                for (Face face : Face.values())
                    pieces.put(face, List.of(Joined.over(face)));
                layers.add(new Layer(own.over(), true, 0, pieces));
            }
            return new Dress(spec.joined() != null ? null : spec, spec == own, layers);
        }

        /** What a block is to the ones it might join: one that stands in for another is that one. */
        private @Nullable String seen(Looks looks, Blocks blocks, int x, int y, int z) {
            String id = blocks.at(x, y, z);
            BlockSpec spec = id == null ? null : specs.get(id);
            if (spec == null || spec.over() == null)
                return id;
            String as = looks.at(Pos.of(x, y, z), id);
            return as == null ? id : as;
        }
    }
}
