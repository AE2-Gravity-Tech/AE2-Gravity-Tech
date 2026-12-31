package com.lumina.bridge.content;

import com.lumina.bridge.Pos;
import com.lumina.bridge.key.Key;

import java.util.List;
import java.util.UUID;

/** What lies on the ground and what lives in a world. Places are in blocks, not of blocks. Server thread only. */
public interface Life {
    /** The items that touch a cube which goes so far to each side. */
    List<Lying> lying(double x, double y, double z, double reach);

    /** Lets items lie there; {@code up}: how fast they rise first, 0 for none. */
    void drop(double x, double y, double z, Key what, long count, double up);

    /** All else there is in a box: creatures, players, carts, arrows; items, too. */
    List<Being> beings(double x, double y, double z, double wide, double tall);

    void sound(Pos at, Sound sound, float volume, float pitch);

    enum Sound {
        EXPLOSION, RESONATE
    }

    enum Harm {
        /** nothing keeps it off but a totem */
        ANNIHILATION, EXPLOSION
    }

    /** One stack on the ground. */
    interface Lying {
        Key key();

        int count();

        /** It is gone with the last of them. */
        void take(int count);

        double x();

        double y();

        double z();

        default double distanceSqr(Lying other) {
            double dx = x() - other.x(), dy = y() - other.y(), dz = z() - other.z();
            return dx * dx + dy * dy + dz * dz;
        }
    }

    interface Being {
        UUID id();

        double x();

        double y();

        double z();

        boolean isAlive();

        boolean isPlayer();

        /** It has health. */
        boolean isCreature();

        void hurt(Harm harm, float amount);

        void kill();

        /** Gone, without dying. */
        void discard();

        /** It came through a gate a moment ago. */
        boolean isResting();

        /** That moment begins anew. */
        void rest();

        /** To a place in another world, resting; nothing happens when it cannot, as one that rides or is ridden. It is another one after. */
        void go(com.lumina.bridge.port.World there, double x, double y, double z);
    }
}
