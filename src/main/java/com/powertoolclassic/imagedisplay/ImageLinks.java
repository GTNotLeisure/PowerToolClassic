package com.powertoolclassic.imagedisplay;

import java.net.InetAddress;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.powertoolclassic.network.WebLinks;

public class ImageLinks {

    public static final int MAX_LENGTH = 512;
    private static final int IPV6_BYTES = 16, IPV6_UNIQUE_LOCAL_MASK = 0xFE, IPV6_UNIQUE_LOCAL = 0xFC;
    private static final int SHARED_FIRST = 100, SHARED_SECOND_MASK = 0xC0, SHARED_SECOND = 0x40;
    public static final String KEY = "powertoolclassic.image_display.link.";

    private ImageLinks() {}

    public static String problem(String url) {
        return problem(url, Collections.emptyList());
    }

    public static String problem(String url, List<String> allowedHosts) {
        if (url == null || url.isEmpty()) return KEY + "bad";
        if (url.length() > MAX_LENGTH) return KEY + "too_long";
        for (int i = 0; i < url.length(); i++) {
            if (url.charAt(i) <= ' ' || url.charAt(i) > '~') return KEY + "bad";
        }
        final URL parsed;
        try {
            parsed = new URL(url);
        } catch (MalformedURLException e) {
            return KEY + "bad";
        }
        if (!WebLinks.isWebScheme(parsed.getProtocol())) return KEY + "bad_scheme";
        if (parsed.getHost() == null || parsed.getHost()
            .isEmpty()) return KEY + "bad";
        if (!allowedHosts.isEmpty() && !hostAllowed(parsed.getHost(), allowedHosts)) return KEY + "not_allowed";
        return null;
    }

    // Banned links are kept only to stay refused, so they take up nobody's share.
    public static ImageRefusal limitProblem(ImageIndex index, UUID player, int playerLimit, int serverLimit) {
        int own = 0, all = 0;
        for (ImageIndex.LinkEntry entry : index.links.values()) {
            if (entry.banned) continue;
            all++;
            if (player.equals(entry.addedBy)) own++;
        }
        if (own >= playerLimit) return new ImageRefusal(ImageRefusal.LINK_QUOTA, playerLimit);
        return all >= serverLimit ? new ImageRefusal(ImageRefusal.LINKS_FULL) : null;
    }

    public static boolean hostAllowed(String host, List<String> allowedHosts) {
        final String lower = host.toLowerCase(Locale.ROOT);
        for (String allowed : allowedHosts) {
            final String domain = allowed.trim()
                .toLowerCase(Locale.ROOT);
            if (domain.isEmpty()) continue;
            if (lower.equals(domain) || lower.endsWith("." + domain)) return true;
        }
        return false;
    }

    // Every viewer downloads a link, so a link to a home router or a local service must not work: the host is
    // resolved and refused when any address is local, unless the server lists that host.
    public static boolean isLocalHost(String host, List<String> allowedHosts) throws UnknownHostException {
        if (hostAllowed(host, allowedHosts)) return false;
        for (InetAddress address : InetAddress.getAllByName(host)) {
            if (isLocalAddress(address)) return true;
        }
        return false;
    }

    public static boolean isLocalAddress(InetAddress address) {
        if (address.isLoopbackAddress() || address.isSiteLocalAddress()
            || address.isLinkLocalAddress()
            || address.isAnyLocalAddress()
            || address.isMulticastAddress()) return true;
        final byte[] bytes = address.getAddress();
        if (bytes.length == IPV6_BYTES) return (bytes[0] & IPV6_UNIQUE_LOCAL_MASK) == IPV6_UNIQUE_LOCAL;
        // 100.64.0.0/10 is shared by providers and used by private networks such as Tailscale.
        return bytes[0] == SHARED_FIRST && (bytes[1] & SHARED_SECOND_MASK) == SHARED_SECOND;
    }

    public static String cacheKey(String url, int pixelateSide) {
        return ImageHash.of((url + "#" + pixelateSide).getBytes(StandardCharsets.UTF_8));
    }
}
