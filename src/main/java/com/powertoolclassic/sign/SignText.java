package com.powertoolclassic.sign;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.powertoolclassic.status.FailureLog;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

// The lines of a sign with the placeholders in them found once, each with the value it showed last.
public class SignText {

    public static final String MISSING = "-", WRONG_ARGUMENT = "?";

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([A-Za-z]+)(?::([^{}]*))?}");
    private static final char SECTION = 0xA7;
    private static final FailureLog FAILURES = new FailureLog("Sign placeholder {} failed, so signs show no value");

    public interface Source {

        /** Returns the present value, or null when nothing new is known and the sign should keep what it shows. */
        String read(SignPlaceholder placeholder, TileHoloSign sign, String argument);
    }

    private class Slot {

        private final SignPlaceholder placeholder;
        private final String written, argument;
        private String value;
        private long readAt;

        private Slot(SignPlaceholder placeholder, String written, String argument) {
            this.placeholder = placeholder;
            this.written = written;
            this.argument = argument;
        }

        private String refresh(TileHoloSign sign, long now) {
            if (HoloSigns.disabledPlaceholders.contains(placeholder)) return written;
            if (!placeholder.argument.accepts(argument)) return placeholder.isOriginal() ? written : WRONG_ARGUMENT;
            if (value != null && now >= readAt && now - readAt < placeholder.refreshTicks) return value;
            final String latest = read(sign);
            if (latest == null) return value == null ? MISSING : value;
            value = latest;
            readAt = now;
            return value;
        }

        private String read(TileHoloSign sign) {
            try {
                return source.read(placeholder, sign, argument);
            } catch (RuntimeException | LinkageError e) {
                FAILURES.report(placeholder.written, e);
                return MISSING;
            }
        }
    }

    private final Source source;
    private final List<String> written;
    private final List<List<Object>> lines;
    private boolean hasPlaceholders;

    public SignText(List<String> written, Source source) {
        this.source = source;
        this.written = written;
        this.lines = new ObjectArrayList<>(written.size());
        for (String line : written) lines.add(split(line));
    }

    private List<Object> split(String line) {
        final List<Object> parts = new ObjectArrayList<>();
        final Matcher matcher = PLACEHOLDER.matcher(line);
        int end = 0;
        while (matcher.find()) {
            final SignPlaceholder placeholder = SignPlaceholder.byName(matcher.group(1));
            if (placeholder == null || !placeholder.isOriginal() && isEffect(line, matcher.start())) continue;
            parts.add(line.substring(end, matcher.start()));
            parts.add(new Slot(placeholder, matcher.group(), matcher.group(2)));
            end = matcher.end();
            hasPlaceholders = true;
        }
        parts.add(line.substring(end));
        return parts;
    }

    // Braces after an ampersand or section sign are GTNLLib effect markup.
    private static boolean isEffect(String line, int brace) {
        return brace > 0 && (line.charAt(brace - 1) == '&' || line.charAt(brace - 1) == SECTION);
    }

    public boolean isOf(List<String> lines) {
        return written.equals(lines);
    }

    public boolean hasPlaceholders() {
        return hasPlaceholders;
    }

    public List<String> resolve(TileHoloSign sign, long now) {
        final List<String> resolved = new ObjectArrayList<>(lines.size());
        for (List<Object> line : lines) {
            final StringBuilder text = new StringBuilder();
            for (Object part : line) text.append(part instanceof Slot slot ? slot.refresh(sign, now) : part);
            resolved.add(text.toString());
        }
        return resolved;
    }
}
