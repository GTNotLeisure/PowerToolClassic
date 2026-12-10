package com.powertoolclassic.sign;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import net.minecraft.nbt.NBTTagCompound;

public class TileHoloSignLink extends TileHoloSign {

    public static final int MAX_URL_LENGTH = 2048;
    public static final int DEFAULT_LINK_COLOR = 0xFF5555FF;

    public static final String TAG_URL = "url", TAG_TEXT = "text";

    public String url = "";
    public String text = "";

    public TileHoloSignLink() {
        color = DEFAULT_LINK_COLOR;
    }

    @Override
    public SignType getType() {
        return SignType.LINK;
    }

    @Override
    public List<String> getRawLines() {
        return Collections.singletonList(text);
    }

    @Override
    protected void writeContent(NBTTagCompound tag) {
        tag.setString(TAG_URL, url);
        tag.setString(TAG_TEXT, text);
    }

    @Override
    protected void readContent(NBTTagCompound tag, boolean validate) {
        final String newUrl = tag.getString(TAG_URL);
        final String newText = tag.getString(TAG_TEXT);
        url = validate ? truncate(newUrl.trim(), MAX_URL_LENGTH) : newUrl;
        text = validate ? truncate(newText, HoloSigns.maxLineLength) : newText;
    }

    public static URI parseWebLink(String address) {
        try {
            final URI uri = new URI(address.trim());
            final String scheme = uri.getScheme();
            if (scheme == null || uri.getHost() == null) return null;
            final String lower = scheme.toLowerCase(Locale.ROOT);
            return lower.equals("http") || lower.equals("https") ? uri : null;
        } catch (URISyntaxException e) {
            return null;
        }
    }
}
