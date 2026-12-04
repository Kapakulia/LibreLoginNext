/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.database;

import java.util.UUID;
import xyz.kyngs.librelogin.api.database.ReadWriteDatabaseProvider;
import xyz.kyngs.librelogin.api.database.User;
import xyz.kyngs.librelogin.api.database.connector.DatabaseConnector;
import xyz.kyngs.librelogin.common.AuthenticLibreLogin;

/**
 * Base abstract implementation of {@link ReadWriteDatabaseProvider} that manages an underlying
 * {@link DatabaseConnector}.
 *
 * @param <C> the type of database connector utilized by this provider
 */
public abstract class AuthenticDatabaseProvider<C extends DatabaseConnector<?, ?>>
        implements ReadWriteDatabaseProvider {

    protected final C connector;
    protected final AuthenticLibreLogin<?, ?> plugin;

    /**
     * Constructs a new database provider instance.
     *
     * @param connector the database connector to interact with the underlying database
     * @param plugin the plugin instance
     */
    protected AuthenticDatabaseProvider(C connector, AuthenticLibreLogin<?, ?> plugin) {
        this.connector = connector;
        this.plugin = plugin;
    }

    /**
     * Returns the database connector used by this provider.
     *
     * @return the database connector
     */
    public C getConnector() {
        return connector;
    }

    @Override
    public boolean connected() {
        return connector != null && connector.connected();
    }

    /**
     * Counts the registered accounts last seen from an IP address (as stored).
     *
     * @param ip the stored IP value
     * @return the number of registered accounts
     */
    public long countRegisteredByIP(String ip) {
        return getByIP(ip).stream().filter(User::isRegistered).count();
    }

    /**
     * Validates and initializes the database schema if necessary. Subclasses should override this
     * method to create required tables and execute migrations.
     */
    public void validateSchema() {}

    /**
     * Whether this account already chose cracked at the new-player prompt. Premium choices are
     * stored on the user as a premium UUID instead.
     *
     * @param uuid the account UUID
     * @return true if the player chose cracked
     */
    public boolean hasCrackedAccountChoice(UUID uuid) {
        return false;
    }

    /**
     * Remembers that the player chose cracked, including across reconnects before they register.
     *
     * @param uuid the account UUID
     */
    public void setCrackedAccountChoice(UUID uuid) {}

    /**
     * Forgets a stored account-type choice. Called when the account row itself is removed.
     *
     * @param uuid the account UUID
     */
    public void clearAccountChoice(UUID uuid) {}

    /**
     * Purges accounts inactive for longer than the specified number of days.
     *
     * @param days the retention threshold in days
     * @param crackedOnly true to delete only cracked accounts and unlinked Floodgate rows
     * @param online players who must not be deleted, on this proxy and across Redis when connected
     * @return the number of purged user accounts
     */
    public int purgeInactiveUsers(
            int days, boolean crackedOnly, java.util.Collection<java.util.UUID> online) {
        return 0;
    }

    /**
     * Purges accounts inactive for longer than the specified number of days. Premium and cracked
     * accounts are both eligible, and no online-player exclusion is applied.
     *
     * @param days the retention threshold in days
     * @return the number of purged user accounts
     */
    public int purgeInactiveUsers(int days) {
        return purgeInactiveUsers(days, false, java.util.Set.of());
    }

    /**
     * Deletes rows that pre-login created for names which never registered, never logged in and are
     * not premium (for example bot joins), once they are older than the given age.
     *
     * @param days minimum age of the row in days
     * @return the number of deleted rows
     */
    /**
     * Removes a user, keeping a copy for recovery where the backend supports it (SQL backends copy
     * the row into {@code librepremium_data_archive}).
     *
     * @param user the user to archive and remove
     */
    public void archiveUser(xyz.kyngs.librelogin.api.database.User user) {
        deleteUser(user);
    }

    public int purgeAbandonedUsers(int days) {
        return 0;
    }

    /**
     * Returns the estimated number of currently cached user entities in memory.
     *
     * @return count of cached users
     */
    public long getCachedUsersCount() {
        return 0;
    }
}
