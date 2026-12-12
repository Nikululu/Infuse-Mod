package com.catadmirer.infuse.trust;

import java.util.Set;
import java.util.UUID;

/** Trust relationship provider. The Fabric port only ships the local (playerdata) implementation. */
public interface TrustManager {
    Set<UUID> getTrusted(UUID player);

    void setTrusted(UUID player, Set<UUID> trusted);

    void addTrust(UUID player, UUID trusted);

    void removeTrust(UUID player, UUID trusted);

    default boolean isTrusted(UUID player, UUID other) {
        return getTrusted(player).contains(other);
    }

    /** True when either side trusts the other; effects never hit trusted players. */
    default boolean isMutuallyTrusted(UUID player, UUID other) {
        return isTrusted(player, other) || isTrusted(other, player);
    }
}
