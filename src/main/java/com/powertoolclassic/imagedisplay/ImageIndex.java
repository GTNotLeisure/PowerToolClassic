package com.powertoolclassic.imagedisplay;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraftforge.common.util.Constants;

import com.powertoolclassic.permission.EditPermission;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

// Each image keeps the places of the displays showing it rather than a count, so a display that is moved, copied or
// loaded twice cannot be counted wrong.
public class ImageIndex {

    private static final String TAG_IMAGES = "Images", TAG_HASH = "Hash", TAG_ADDED_BY_MOST = "AddedByMost",
        TAG_ADDED_BY_LEAST = "AddedByLeast", TAG_BYTES = "Bytes", TAG_WIDTH = "Width", TAG_HEIGHT = "Height",
        TAG_FRAMES = "Frames", TAG_PLACES = "Places", TAG_CREATED = "Created", TAG_UNUSED = "UnusedSince",
        TAG_BANNED = "Banned", TAG_BANNED_IMAGES = "BannedImages", TAG_BANNED_PLAYERS = "BannedPlayers",
        TAG_MOST = "Most", TAG_LEAST = "Least", TAG_LINKS = "Links", TAG_ID = "Id", TAG_URL = "Url",
        TAG_NEXT_LINK = "NextLink", TAG_REVISION = "Revision";

    public static class Place {

        public final int dimension, x, y, z;

        public Place(int dimension, int x, int y, int z) {
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Place place && place.dimension == dimension
                && place.x == x
                && place.y == y
                && place.z == z;
        }

        @Override
        public int hashCode() {
            return ((dimension * 31 + x) * 31 + y) * 31 + z;
        }

        @Override
        public String toString() {
            return dimension + " " + x + " " + y + " " + z;
        }
    }

    // What stored images and links share: the displays showing them and since when none has.
    public static class Shown {

        public final ObjectLinkedOpenHashSet<Place> places = new ObjectLinkedOpenHashSet<>();
        public long created, unusedSince;

        public boolean attach(Place place) {
            if (!places.add(place)) return false;
            unusedSince = 0;
            return true;
        }

        public boolean detach(Place place, long now) {
            if (!places.remove(place)) return false;
            if (places.isEmpty()) unusedSince = now;
            return true;
        }

        public boolean prune(Predicate<Place> stillShows, long now) {
            if (places.isEmpty() || !places.removeIf(place -> !stillShows.test(place))) return false;
            if (places.isEmpty()) unusedSince = now;
            return true;
        }
    }

    public static class LinkEntry extends Shown {

        public int id;
        public String url;
        public UUID addedBy;
        public boolean banned;
    }

    public static class Entry extends Shown {

        public String hash;
        public UUID uploader;
        public long bytes;
        public int width, height, frames;

        public int refs() {
            return places.size();
        }
    }

    public final Object2ObjectLinkedOpenHashMap<String, Entry> entries = new Object2ObjectLinkedOpenHashMap<>();
    public final ObjectOpenHashSet<String> bannedImages = new ObjectOpenHashSet<>();
    public final ObjectOpenHashSet<UUID> bannedPlayers = new ObjectOpenHashSet<>();
    public final Int2ObjectLinkedOpenHashMap<LinkEntry> links = new Int2ObjectLinkedOpenHashMap<>();
    private final Object2IntOpenHashMap<String> linkIds = new Object2IntOpenHashMap<>();
    public int nextLinkId = 1;
    private final Object2LongOpenHashMap<UUID> usedBy = new Object2LongOpenHashMap<>();
    public long totalBytes;
    public boolean dirty, bansOrLinksDirty;
    // Counts the saves that changed bans or links, to tell which of two files is newer.
    public int revision;

    public Entry get(String hash) {
        return hash == null ? null : entries.get(hash);
    }

    public long usedBy(UUID uploader) {
        return uploader == null ? 0 : usedBy.getLong(uploader);
    }

    public Entry add(String hash, UUID uploader, long bytes, ImageFormat.Info info, long now) {
        final Entry existing = entries.get(hash);
        if (existing != null) return existing;
        final Entry entry = new Entry();
        entry.hash = hash;
        entry.uploader = uploader;
        entry.bytes = bytes;
        entry.width = info.width;
        entry.height = info.height;
        entry.frames = Math.max(1, info.frames);
        entry.created = now;
        entry.unusedSince = now;
        put(entry);
        return entry;
    }

    private void put(Entry entry) {
        entries.put(entry.hash, entry);
        totalBytes += entry.bytes;
        if (entry.uploader != null) usedBy.addTo(entry.uploader, entry.bytes);
        dirty = true;
    }

    public Entry remove(String hash) {
        final Entry entry = entries.remove(hash);
        if (entry == null) return null;
        totalBytes -= entry.bytes;
        if (entry.uploader != null && usedBy.addTo(entry.uploader, -entry.bytes) - entry.bytes <= 0)
            usedBy.removeLong(entry.uploader);
        dirty = true;
        return entry;
    }

    public boolean attach(String hash, Place place) {
        final Entry entry = get(hash);
        return changed(entry != null && entry.attach(place));
    }

    public boolean detach(String hash, Place place, long now) {
        final Entry entry = get(hash);
        return changed(entry != null && entry.detach(place, now));
    }

    // The check must answer true when it cannot tell, or images on unloaded displays would be deleted.
    public List<Entry> expired(long now, long unusedMs, boolean all, BiPredicate<String, Place> stillShows) {
        final List<Entry> expired = new ObjectArrayList<>();
        for (Entry entry : entries.values()) {
            changed(entry.prune(place -> stillShows.test(entry.hash, place), now));
            if (entry.places.isEmpty() && (all || now - entry.unusedSince >= unusedMs)) expired.add(entry);
        }
        return expired;
    }

    private boolean changed(boolean changed) {
        if (changed) dirty = true;
        return changed;
    }

    public List<Entry> uploadedBy(UUID uploader) {
        final List<Entry> found = new ObjectArrayList<>();
        for (Entry entry : entries.values()) {
            if (uploader.equals(entry.uploader)) found.add(entry);
        }
        return found;
    }

    private boolean linksChanged(boolean changed) {
        if (changed) bansOrLinksChanged();
        return changed;
    }

    public void bansOrLinksChanged() {
        dirty = true;
        bansOrLinksDirty = true;
    }

    public LinkEntry link(int id) {
        return links.get(id);
    }

    public LinkEntry linkFor(String url, UUID addedBy, long now) {
        final int known = linkIds.getInt(url);
        if (known != 0) return links.get(known);
        final LinkEntry entry = new LinkEntry();
        entry.id = nextLinkId++;
        entry.url = url;
        entry.addedBy = addedBy;
        entry.created = now;
        entry.unusedSince = now;
        links.put(entry.id, entry);
        linkIds.put(url, entry.id);
        bansOrLinksChanged();
        return entry;
    }

    public LinkEntry findLink(String url) {
        return links.get(linkIds.getInt(url));
    }

    public boolean attachLink(int id, Place place) {
        final LinkEntry entry = links.get(id);
        return linksChanged(entry != null && entry.attach(place));
    }

    public boolean detachLink(int id, Place place, long now) {
        final LinkEntry entry = links.get(id);
        return linksChanged(entry != null && entry.detach(place, now));
    }

    // Banned links are kept, so they stay refused.
    public int expireLinks(long now, long unusedMs, BiPredicate<Integer, Place> stillShows) {
        int removed = 0;
        for (LinkEntry entry : new ObjectArrayList<>(links.values())) {
            linksChanged(entry.prune(place -> stillShows.test(entry.id, place), now));
            if (entry.banned || !entry.places.isEmpty() || now - entry.unusedSince < unusedMs) continue;
            links.remove(entry.id);
            linkIds.removeInt(entry.url);
            bansOrLinksChanged();
            removed++;
        }
        return removed;
    }

    public Collection<Entry> values() {
        return entries.values();
    }

    private static NBTTagList writePlaces(Collection<Place> places) {
        final NBTTagList list = new NBTTagList();
        for (Place place : places) {
            list.appendTag(new NBTTagIntArray(new int[] { place.dimension, place.x, place.y, place.z }));
        }
        return list;
    }

    private static void readPlaces(NBTTagCompound tag, Collection<Place> places) {
        final NBTTagList list = tag.getTagList(TAG_PLACES, Constants.NBT.TAG_INT_ARRAY);
        for (int i = 0; i < list.tagCount(); i++) {
            final int[] at = list.func_150306_c(i);
            if (at.length == 4) places.add(new Place(at[0], at[1], at[2], at[3]));
        }
    }

    public NBTTagCompound write() {
        final NBTTagList list = new NBTTagList();
        for (Entry entry : entries.values()) {
            final NBTTagCompound tag = new NBTTagCompound();
            tag.setString(TAG_HASH, entry.hash);
            EditPermission.writeUuid(tag, TAG_ADDED_BY_MOST, TAG_ADDED_BY_LEAST, entry.uploader);
            tag.setLong(TAG_BYTES, entry.bytes);
            tag.setInteger(TAG_WIDTH, entry.width);
            tag.setInteger(TAG_HEIGHT, entry.height);
            tag.setInteger(TAG_FRAMES, entry.frames);
            tag.setTag(TAG_PLACES, writePlaces(entry.places));
            tag.setLong(TAG_CREATED, entry.created);
            tag.setLong(TAG_UNUSED, entry.unusedSince);
            list.appendTag(tag);
        }
        final NBTTagCompound root = writeBansAndLinks();
        root.setTag(TAG_IMAGES, list);
        return root;
    }

    // Stored images can be listed again from their files; these cannot, so they are also saved on their own.
    public NBTTagCompound writeBansAndLinks() {
        final NBTTagCompound root = new NBTTagCompound();
        final NBTTagList bannedImagesList = new NBTTagList();
        for (String hash : bannedImages) bannedImagesList.appendTag(new NBTTagString(hash));
        root.setTag(TAG_BANNED_IMAGES, bannedImagesList);
        final NBTTagList bannedPlayersList = new NBTTagList();
        for (UUID id : bannedPlayers) {
            final NBTTagCompound tag = new NBTTagCompound();
            EditPermission.writeUuid(tag, TAG_MOST, TAG_LEAST, id);
            bannedPlayersList.appendTag(tag);
        }
        root.setTag(TAG_BANNED_PLAYERS, bannedPlayersList);
        final NBTTagList linkList = new NBTTagList();
        for (LinkEntry entry : links.values()) {
            final NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger(TAG_ID, entry.id);
            tag.setString(TAG_URL, entry.url);
            EditPermission.writeUuid(tag, TAG_ADDED_BY_MOST, TAG_ADDED_BY_LEAST, entry.addedBy);
            tag.setLong(TAG_CREATED, entry.created);
            tag.setLong(TAG_UNUSED, entry.unusedSince);
            tag.setBoolean(TAG_BANNED, entry.banned);
            tag.setTag(TAG_PLACES, writePlaces(entry.places));
            linkList.appendTag(tag);
        }
        root.setTag(TAG_LINKS, linkList);
        root.setInteger(TAG_NEXT_LINK, nextLinkId);
        root.setInteger(TAG_REVISION, revision);
        return root;
    }

    public void read(NBTTagCompound root) {
        entries.clear();
        usedBy.clear();
        totalBytes = 0;
        final NBTTagList list = root.getTagList(TAG_IMAGES, Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            final NBTTagCompound tag = list.getCompoundTagAt(i);
            final Entry entry = new Entry();
            entry.hash = tag.getString(TAG_HASH);
            if (!ImageHash.isValid(entry.hash) || entries.containsKey(entry.hash)) continue;
            entry.uploader = EditPermission.readUuid(tag, TAG_ADDED_BY_MOST, TAG_ADDED_BY_LEAST);
            entry.bytes = Math.max(0, tag.getLong(TAG_BYTES));
            entry.width = tag.getInteger(TAG_WIDTH);
            entry.height = tag.getInteger(TAG_HEIGHT);
            entry.frames = Math.max(1, tag.getInteger(TAG_FRAMES));
            readPlaces(tag, entry.places);
            entry.created = tag.getLong(TAG_CREATED);
            entry.unusedSince = tag.getLong(TAG_UNUSED);
            put(entry);
        }
        readBansAndLinks(root);
        dirty = false;
    }

    // A save that fails halfway leaves an index older than the separate file. An index without a revision comes from a
    // version that does not write that file, so there the index is the newer one.
    public void readNewerBansAndLinks(NBTTagCompound root, boolean hasIndex) {
        final int known = revision, separate = root.getInteger(TAG_REVISION);
        if (separate > known && (known > 0 || !hasIndex)) readBansAndLinks(root);
        revision = Math.max(known, separate);
    }

    private void readBansAndLinks(NBTTagCompound root) {
        bannedImages.clear();
        bannedPlayers.clear();
        links.clear();
        linkIds.clear();
        nextLinkId = 1;
        final NBTTagList bannedImagesList = root.getTagList(TAG_BANNED_IMAGES, Constants.NBT.TAG_STRING);
        for (int i = 0; i < bannedImagesList.tagCount(); i++) {
            final String hash = bannedImagesList.getStringTagAt(i);
            if (ImageHash.isValid(hash)) bannedImages.add(hash);
        }
        final NBTTagList bannedPlayersList = root.getTagList(TAG_BANNED_PLAYERS, Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < bannedPlayersList.tagCount(); i++) {
            final UUID id = EditPermission.readUuid(bannedPlayersList.getCompoundTagAt(i), TAG_MOST, TAG_LEAST);
            if (id != null) bannedPlayers.add(id);
        }
        final NBTTagList linkList = root.getTagList(TAG_LINKS, Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < linkList.tagCount(); i++) {
            final NBTTagCompound tag = linkList.getCompoundTagAt(i);
            final LinkEntry entry = new LinkEntry();
            entry.id = tag.getInteger(TAG_ID);
            entry.url = tag.getString(TAG_URL);
            if (entry.id <= 0 || links.containsKey(entry.id) || ImageLinks.problem(entry.url) != null) continue;
            entry.addedBy = EditPermission.readUuid(tag, TAG_ADDED_BY_MOST, TAG_ADDED_BY_LEAST);
            entry.created = tag.getLong(TAG_CREATED);
            entry.unusedSince = tag.getLong(TAG_UNUSED);
            entry.banned = tag.getBoolean(TAG_BANNED);
            readPlaces(tag, entry.places);
            links.put(entry.id, entry);
            linkIds.put(entry.url, entry.id);
            nextLinkId = Math.max(nextLinkId, entry.id + 1);
        }
        nextLinkId = Math.max(nextLinkId, root.getInteger(TAG_NEXT_LINK));
        revision = root.getInteger(TAG_REVISION);
        bansOrLinksDirty = false;
    }
}
