package com.powertoolclassic.imagedisplay;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;

import com.gtnewhorizon.gtnhlib.util.ServerPlayerUtils;
import com.powertoolclassic.PtcCommand;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

// Everything here is worked out only when an operator runs a command, and output is capped.
public class ImageCommand implements PtcCommand.Subcommand {

    private static final int LISTED = 10, SHORT_HASH = 12, MIN_PREFIX = 6;
    private static final String USAGE = "powertoolclassic.command.image.usage", KEY = "powertoolclassic.command.image.";
    private static final String[] ACTIONS = { "list", "where", "delete", "purge", "ban", "unban", "banplayer",
        "unbanplayer" };

    @Override
    public void run(ICommandSender sender, String[] args) {
        if (args.length < 1) throw new WrongUsageException(USAGE);
        if (!ImageStorage.isStarted()) return;
        final EntityPlayer actor = sender instanceof EntityPlayer player ? player : null;
        final String target = args.length >= 2 ? args[1] : null;
        switch (args[0]) {
            case "list" -> list(sender, target);
            case "where" -> where(sender, required(target));
            case "delete" -> delete(sender, actor, required(target));
            case "purge" -> tell(sender, KEY + "purged", ImageStorage.purge(true, actor));
            case "ban" -> ban(sender, actor, required(target), true);
            case "unban" -> ban(sender, actor, required(target), false);
            case "banplayer" -> banPlayer(sender, actor, required(target), true);
            case "unbanplayer" -> banPlayer(sender, actor, required(target), false);
            default -> throw new WrongUsageException(USAGE);
        }
    }

    private static String required(String target) {
        if (target == null) throw new WrongUsageException(USAGE);
        return target;
    }

    private static void list(ICommandSender sender, String playerName) {
        final ImageIndex index = ImageStorage.INDEX;
        final List<ImageIndex.Entry> shown;
        final UUID id = playerName == null ? null : idOf(playerName);
        if (playerName == null) {
            tell(
                sender,
                KEY + "summary",
                index.entries.size(),
                megabytes(index.totalBytes),
                ImageDisplayConfig.serverQuotaMegabytes,
                index.links.size());
            shown = new ObjectArrayList<>(index.values());
        } else {
            if (id == null) {
                tell(sender, KEY + "no_player", playerName);
                return;
            }
            shown = index.uploadedBy(id);
            tell(sender, KEY + "player_summary", playerName, shown.size(), megabytes(index.usedBy(id)));
        }
        shown.sort(
            Comparator.comparingLong((ImageIndex.Entry entry) -> entry.bytes)
                .reversed());
        for (int i = 0; i < Math.min(LISTED, shown.size()); i++) {
            final ImageIndex.Entry entry = shown.get(i);
            tell(
                sender,
                KEY + "entry",
                entry.hash.substring(0, SHORT_HASH),
                entry.width + "x" + entry.height,
                entry.frames,
                megabytes(entry.bytes),
                entry.refs(),
                nameOf(entry.uploader));
        }
        int links = 0;
        for (ImageIndex.LinkEntry entry : index.links.values()) {
            if (links >= LISTED) break;
            if (id != null && !id.equals(entry.addedBy)) continue;
            tell(sender, KEY + "link", ImageStorage.linkText(entry.id), entry.places.size(), nameOf(entry.addedBy));
            links++;
        }
    }

    private static void where(ICommandSender sender, String target) {
        final ImageIndex.LinkEntry link = findLink(target);
        if (missingLink(sender, target, link)) return;
        final List<ImageIndex.Place> places;
        if (link != null) {
            places = new ObjectArrayList<>(link.places);
        } else {
            final String hash = findHash(sender, target);
            if (hash == null) return;
            places = new ObjectArrayList<>(ImageStorage.INDEX.get(hash).places);
        }
        tell(sender, KEY + "where", places.size());
        for (int i = 0; i < Math.min(LISTED, places.size()); i++) tell(
            sender,
            KEY + "place",
            places.get(i)
                .toString());
    }

    private static boolean missingLink(ICommandSender sender, String target, ImageIndex.LinkEntry link) {
        if (link != null || !target.startsWith(ImageStorage.LINK_PREFIX)) return false;
        tell(sender, KEY + "not_found", target);
        return true;
    }

    private static void delete(ICommandSender sender, EntityPlayer actor, String target) {
        final String hash = findHash(sender, target);
        if (hash != null && ImageStorage.delete(hash, actor, ImageAudit.DELETE))
            tell(sender, KEY + "deleted", hash.substring(0, SHORT_HASH));
    }

    private static void ban(ICommandSender sender, EntityPlayer actor, String target, boolean ban) {
        final ImageIndex.LinkEntry link = findLink(target);
        if (missingLink(sender, target, link)) return;
        if (link != null) {
            if (ban) ImageStorage.banLink(link, actor);
            else if (!ImageStorage.unbanLink(link, actor)) {
                tell(sender, KEY + "not_banned", target);
                return;
            }
            tell(sender, KEY + (ban ? "banned" : "unbanned"), ImageStorage.linkText(link.id));
            return;
        }
        if (!ban) {
            final String hash = findIn(sender, target, ImageStorage.INDEX.bannedImages);
            if (hash != null && ImageStorage.unban(hash, actor))
                tell(sender, KEY + "unbanned", hash.substring(0, SHORT_HASH));
            return;
        }
        final String hash = ImageHash.isValid(target.toLowerCase(Locale.ROOT)) ? target.toLowerCase(Locale.ROOT)
            : findHash(sender, target);
        if (hash == null) return;
        ImageStorage.ban(hash, actor);
        tell(sender, KEY + "banned", hash.substring(0, SHORT_HASH));
    }

    private static void banPlayer(ICommandSender sender, EntityPlayer actor, String name, boolean banned) {
        final UUID id = idOf(name);
        if (id == null) {
            tell(sender, KEY + "no_player", name);
            return;
        }
        if (ImageStorage.banPlayer(id, name, actor, banned))
            tell(sender, KEY + (banned ? "player_banned" : "player_unbanned"), name);
        else tell(sender, KEY + (banned ? "player_already_banned" : "player_not_banned"), name);
    }

    private static ImageIndex.LinkEntry findLink(String target) {
        if (target.startsWith(ImageStorage.LINK_PREFIX)) {
            try {
                return ImageStorage.INDEX.link(Integer.parseInt(target.substring(ImageStorage.LINK_PREFIX.length())));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return ImageLinks.problem(target) == null ? ImageStorage.INDEX.findLink(target) : null;
    }

    private static String findHash(ICommandSender sender, String prefix) {
        return findIn(sender, prefix, ImageStorage.INDEX.entries.keySet());
    }

    private static String findIn(ICommandSender sender, String prefix, Iterable<String> hashes) {
        final String lower = prefix.toLowerCase(Locale.ROOT);
        if (lower.length() < MIN_PREFIX) throw new WrongUsageException(USAGE);
        String match = null;
        for (String hash : hashes) {
            if (!hash.startsWith(lower)) continue;
            if (match != null) {
                tell(sender, KEY + "ambiguous", prefix);
                return null;
            }
            match = hash;
        }
        if (match == null) tell(sender, KEY + "not_found", prefix);
        return match;
    }

    private static String megabytes(long bytes) {
        return String.format(Locale.ROOT, "%.2f", bytes / (double) ImageDisplays.BYTES_PER_MEGABYTE);
    }

    // Forge remembers every player who joined this server, so the lookup never waits on the Mojang servers.
    private static UUID idOf(String name) {
        return ServerPlayerUtils.getPlayerUUID(name);
    }

    private static String nameOf(UUID id) {
        if (id == null) return "-";
        final String name = ServerPlayerUtils.getPlayerName(id);
        return name == null ? id.toString() : name;
    }

    private static void tell(ICommandSender sender, String key, Object... args) {
        sender.addChatMessage(new ChatComponentTranslation(key, args));
    }

    @Override
    public List<String> complete(ICommandSender sender, String[] args) {
        if (args.length == 1) return CommandBase.getListOfStringsMatchingLastWord(args, ACTIONS);
        if (args.length == 2 && ("delete".equals(args[0]) || "where".equals(args[0]) || "ban".equals(args[0])))
            return CommandBase.getListOfStringsFromIterableMatchingLastWord(args, ImageStorage.INDEX.entries.keySet());
        if (args.length == 2 && ("list".equals(args[0]) || args[0].endsWith("player")))
            return CommandBase.getListOfStringsMatchingLastWord(
                args,
                MinecraftServer.getServer()
                    .getAllUsernames());
        return null;
    }
}
