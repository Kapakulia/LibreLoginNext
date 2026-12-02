/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package xyz.kyngs.librelogin.common.online;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import xyz.kyngs.librelogin.common.AuthenticLibreLogin;
import xyz.kyngs.librelogin.lib.adventure.audience.Audience;
import xyz.kyngs.librelogin.lib.adventure.text.Component;
import xyz.kyngs.librelogin.lib.adventure.text.TextComponent;
import xyz.kyngs.librelogin.lib.adventure.text.event.HoverEvent;
import xyz.kyngs.librelogin.lib.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * Builds and sends {@code /librelogin online}.
 *
 * <p>Players on this proxy are classified from live state. When Redis is connected, players on the
 * other proxies are read from the presence keys and the category those proxies publish. A missing
 * category falls back to Floodgate, then premium autologin, then Pending.
 *
 * @param <P> the platform player type
 * @param <S> the platform server type
 */
public class OnlinePlayersReport<P, S> {

    private static final int MAX_HOVER_NAMES = 30;

    private final AuthenticLibreLogin<P, S> plugin;

    /**
     * Creates a report for one command execution.
     *
     * @param plugin the plugin instance
     */
    public OnlinePlayersReport(AuthenticLibreLogin<P, S> plugin) {
        this.plugin = plugin;
    }

    /**
     * Sends the census to a player or the console.
     *
     * @param audience the command sender
     */
    public void send(Audience audience) {
        var counted = collect();
        var tally = new OnlineKind.Tally(0, 0, 0, 0);
        var names = new LinkedHashMap<OnlineKind, List<String>>();
        for (OnlineKind kind : OnlineKind.values()) {
            names.put(kind, new ArrayList<>());
        }
        for (var entry : counted.players.values()) {
            tally = tally.plus(entry.kind);
            if (entry.name != null) names.get(entry.kind).add(entry.name);
        }
        for (var list : names.values()) {
            list.sort(Comparator.comparing(name -> name.toLowerCase(Locale.ROOT)));
        }

        var scopeKey = counted.network ? "online.scope-network" : "online.scope-proxy";
        sendPlain(audience, "online.header");
        if (!plugin.getMessages().isEmpty("online.summary")) {
            audience.sendMessage(
                    plugin.getMessages()
                            .getMessage(
                                    "online.summary",
                                    "%total%",
                                    String.valueOf(tally.total()),
                                    "%scope%",
                                    plain(scopeKey)));
        }
        sendCount(
                audience, "online.premium", "online.hover.premium", tally.premium(), tally, names);
        sendCount(
                audience, "online.cracked", "online.hover.cracked", tally.cracked(), tally, names);
        sendCount(
                audience, "online.bedrock", "online.hover.bedrock", tally.bedrock(), tally, names);
        sendCount(
                audience, "online.pending", "online.hover.pending", tally.pending(), tally, names);
        sendPlain(audience, "online.footer");
    }

    private Census collect() {
        var players = new LinkedHashMap<UUID, PlayerKind>();
        for (P player : plugin.getPlatformHandle().getOnlinePlayers()) {
            var uuid = plugin.getPlatformHandle().getUUIDForPlayer(player);
            if (uuid == null) continue;
            var name = plugin.getPlatformHandle().getUsernameForPlayer(player);
            players.put(uuid, new PlayerKind(plugin.classifyOnline(uuid), name));
        }

        var redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected() || redis.getPresenceProvider() == null) {
            return new Census(players, false);
        }
        var remote = redis.getPresenceProvider().liveProfiles();
        if (remote == null) return new Census(players, false);

        for (var entry : remote.entrySet()) {
            if (players.containsKey(entry.getKey())) continue;
            var parsed = OnlineKind.parse(entry.getValue());
            var kind =
                    parsed == null ? plugin.classifyRemoteFallback(entry.getKey()) : parsed.kind();
            var name = parsed == null ? null : parsed.name();
            if (name == null) name = storedName(entry.getKey());
            players.put(entry.getKey(), new PlayerKind(kind, name));
        }
        return new Census(players, true);
    }

    private String storedName(UUID uuid) {
        try {
            var database = plugin.getDatabaseProvider();
            if (database == null) return null;
            var user = database.getByUUID(uuid);
            return user == null ? null : user.getLastNickname();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void sendPlain(Audience audience, String key) {
        if (!plugin.getMessages().isEmpty(key)) {
            audience.sendMessage(plugin.getMessages().getMessage(key));
        }
    }

    private void sendCount(
            Audience audience,
            String key,
            String hoverKey,
            int count,
            OnlineKind.Tally tally,
            Map<OnlineKind, List<String>> names) {
        if (plugin.getMessages().isEmpty(key)) return;
        var line =
                plugin.getMessages()
                        .getMessage(
                                key,
                                "%count%",
                                String.valueOf(count),
                                "%percent%",
                                String.valueOf(OnlineKind.percent(count, tally.total())));
        if (line == null) return;
        var kind = kindForHover(hoverKey);
        var hover = hover(kind == null ? List.of() : names.get(kind), hoverKey);
        if (hover != null) {
            line = (TextComponent) line.hoverEvent(HoverEvent.showText(hover));
        }
        audience.sendMessage(line);
    }

    private static OnlineKind kindForHover(String hoverKey) {
        return switch (hoverKey) {
            case "online.hover.premium" -> OnlineKind.PREMIUM;
            case "online.hover.cracked" -> OnlineKind.CRACKED;
            case "online.hover.bedrock" -> OnlineKind.BEDROCK;
            case "online.hover.pending" -> OnlineKind.PENDING;
            default -> null;
        };
    }

    private TextComponent hover(List<String> names, String titleKey) {
        if (plugin.getMessages().isEmpty(titleKey)) return null;
        var title = plugin.getMessages().getMessage(titleKey);
        if (title == null) return null;
        TextComponent body = title;
        if (names == null || names.isEmpty()) {
            if (plugin.getMessages().isEmpty("online.hover.none")) return body;
            return body.append(Component.newline())
                    .append(plugin.getMessages().getMessage("online.hover.none"));
        }
        var shown = names.subList(0, Math.min(names.size(), MAX_HOVER_NAMES));
        body = body.append(Component.newline()).append(Component.text(String.join("\n", shown)));
        var more = names.size() - shown.size();
        if (more > 0 && !plugin.getMessages().isEmpty("online.hover.more")) {
            body =
                    body.append(Component.newline())
                            .append(
                                    plugin.getMessages()
                                            .getMessage(
                                                    "online.hover.more",
                                                    "%more%",
                                                    String.valueOf(more)));
        }
        return body;
    }

    private String plain(String key) {
        var message = plugin.getMessages().getMessage(key);
        return message == null ? "" : PlainTextComponentSerializer.plainText().serialize(message);
    }

    private record PlayerKind(OnlineKind kind, String name) {}

    private record Census(Map<UUID, PlayerKind> players, boolean network) {}
}
