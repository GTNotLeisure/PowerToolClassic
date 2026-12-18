package com.powertoolclassic.imagedisplay;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;

public class ImageAudit {

    public static final String FILE = "audit.log", OLD_SUFFIX = ".1";
    public static final long MAX_BYTES = 4L * 1024 * 1024;
    public static final String UPLOAD = "upload", BIND = "bind", UNBIND = "unbind", DELETE = "delete", BAN = "ban",
        UNBAN = "unban", BAN_PLAYER = "banplayer", UNBAN_PLAYER = "unbanplayer", PURGE = "purge", SET_LINK = "setlink";

    private ImageAudit() {}

    public static String line(long timeMs, String action, String name, UUID id, String hash, ImageIndex.Place place) {
        return Instant.ofEpochMilli(timeMs)
            .truncatedTo(ChronoUnit.SECONDS) + "\t"
            + action
            + "\t"
            + orDash(name)
            + "\t"
            + (id == null ? "-" : id.toString())
            + "\t"
            + orDash(hash)
            + "\t"
            + (place == null ? "-" : place.toString())
            + "\n";
    }

    private static String orDash(String text) {
        return text == null || text.isEmpty() ? "-"
            : text.replace('\t', ' ')
                .replace('\n', ' ');
    }

    public static String nameOf(EntityPlayer player) {
        return player == null ? null : player.getCommandSenderName();
    }

    public static UUID idOf(EntityPlayer player) {
        return player == null ? null : player.getUniqueID();
    }

    // Runs on the storage thread only.
    public static void append(File folder, String line) throws IOException {
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("Cannot create " + folder);
        final File log = new File(folder, FILE);
        if (log.length() > MAX_BYTES) {
            Files.move(log.toPath(), new File(folder, FILE + OLD_SUFFIX).toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.write(
            log.toPath(),
            line.getBytes(StandardCharsets.UTF_8),
            StandardOpenOption.CREATE,
            StandardOpenOption.APPEND);
    }
}
