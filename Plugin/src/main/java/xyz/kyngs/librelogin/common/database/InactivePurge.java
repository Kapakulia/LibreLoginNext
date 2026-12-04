/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.database;

import java.util.Collection;
import java.util.UUID;

/**
 * SQL fragment for {@code privacy.auto-purge-inactive-days}.
 *
 * <p>Floodgate/Bedrock ids are {@code UUID(0, xuid)}: the string form always starts with {@code
 * 00000000-0000-0000-}. Offline-mode Java ids are version-3 name UUIDs and never have that prefix,
 * so the check does not need the Floodgate plugin to be installed.
 */
public final class InactivePurge {

    /** SQL LIKE prefix of a Floodgate UUID stored by {@link UUID#toString()}. */
    public static final String FLOODGATE_UUID_LIKE = "00000000-0000-0000-%";

    private InactivePurge() {}

    /**
     * Whether this UUID is a Floodgate id (most significant 64 bits are zero).
     *
     * @param uuid the account UUID
     * @return true for a Bedrock/Floodgate id
     */
    public static boolean isFloodgateId(UUID uuid) {
        return uuid != null && uuid.getMostSignificantBits() == 0;
    }

    /**
     * WHERE clause for the inactive purge. The first parameter is the last-seen cutoff. When {@code
     * onlineCount} is positive, that many UUID parameters follow and those players are kept.
     *
     * @param crackedOnly true to delete only cracked accounts
     * @param onlineCount number of online UUID parameters to exclude
     * @return the SQL predicate, without the leading WHERE
     */
    public static String where(boolean crackedOnly, int onlineCount) {
        var sql = new StringBuilder("last_seen < ?");
        if (crackedOnly) {
            // Premium autologin is premium_uuid. A Floodgate account with a password, 2FA secret,
            // or email is a real linked profile and is kept. One with none of those has no other
            // link; the Xbox id rebuilds the UUID on the next join, so it is purged.
            sql.append(" AND premium_uuid IS NULL AND (uuid NOT LIKE '")
                    .append(FLOODGATE_UUID_LIKE)
                    .append("' OR (hashed_password IS NULL AND secret IS NULL AND email IS NULL))");
        }
        if (onlineCount > 0) {
            sql.append(" AND uuid NOT IN (");
            for (int i = 0; i < onlineCount; i++) {
                if (i > 0) sql.append(',');
                sql.append('?');
            }
            sql.append(')');
        }
        return sql.toString();
    }

    /**
     * Online account ids, ignoring nulls, in a stable list for the SQL parameters.
     *
     * @param online connected players on this proxy and, when known, the rest of the network
     * @return UUID strings
     */
    public static java.util.List<String> onlineParameters(Collection<UUID> online) {
        var ids = new java.util.ArrayList<String>();
        if (online == null) return ids;
        for (var uuid : online) {
            if (uuid != null) ids.add(uuid.toString());
        }
        return ids;
    }
}
