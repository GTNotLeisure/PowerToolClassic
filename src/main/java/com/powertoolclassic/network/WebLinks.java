package com.powertoolclassic.network;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

public class WebLinks {

    private WebLinks() {}

    public static boolean isWebScheme(String scheme) {
        if (scheme == null) return false;
        final String lower = scheme.toLowerCase(Locale.ROOT);
        return lower.equals("http") || lower.equals("https");
    }

    public static boolean looksLikeLink(String typed) {
        final String lower = typed.trim()
            .toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    public static URI parse(String address) {
        try {
            final URI uri = new URI(address.trim());
            return isWebScheme(uri.getScheme()) && uri.getHost() != null ? uri : null;
        } catch (URISyntaxException e) {
            return null;
        }
    }
}
