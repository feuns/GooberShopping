package com.example.grocery.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Single source of truth. Everything is saved locally first (so the app works offline),
 * edits mark entities "dirty", and SyncManager pushes/pulls them to the GitHub repo.
 * All getters return copies, so the UI can't race with the sync thread.
 */
public class DataStore {

    public interface Listener {
        void onDataChanged();   // always called on the main thread
    }

    public static final String MAIN_ID = "main";
    public static final String LISTS = "lists";
    public static final String RECIPES = "recipes";
    public static final String RECEIPTS = "receipts";
    public static final String[] KINDS = {LISTS, RECIPES, RECEIPTS};

    private static DataStore instance;

    public static synchronized DataStore get(Context c) {
        if (instance == null) instance = new DataStore(c.getApplicationContext());
        return instance;
    }

    private final File localFile;
    private final File imageDir;
    private final Map<String, Map<String, Entity>> data = new HashMap<>();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private volatile Runnable syncTrigger;

    private DataStore(Context ctx) {
        for (String k : KINDS) data.put(k, new HashMap<>());
        localFile = new File(ctx.getFilesDir(), "local-data.json");
        imageDir = new File(ctx.getFilesDir(), "receipt-images");
        //noinspection ResultOfMethodCallIgnored
        imageDir.mkdirs();
        load();
        if (!data.get(LISTS).containsKey(MAIN_ID)) {
            // The one permanent list. Same fixed id on every phone, so both phones share it.
            // Not dirty / updatedAt 0, so it only reaches GitHub once someone actually edits it.
            ShoppingList main = new ShoppingList();
            main.id = MAIN_ID;
            main.name = "Main list";
            Objects.requireNonNull(data.get(LISTS)).put(MAIN_ID, main);
            persist();
        }
    }

    // ------------------------------------------------------------------ plumbing

    public void addListener(Listener l) { listeners.add(l); }
    public void removeListener(Listener l) { listeners.remove(l); }
    public void setSyncTrigger(Runnable r) { syncTrigger = r; }

    private void notifyChanged() {
        mainHandler.post(() -> {
            for (Listener l : listeners) l.onDataChanged();
        });
    }

    private void commit() {
        persist();
        notifyChanged();
        Runnable t = syncTrigger;
        if (t != null) t.run();
    }

    private static String newId() { return UUID.randomUUID().toString(); }

    private static long bump(long prev) { return Math.max(System.currentTimeMillis(), prev + 1); }

    private void touch(Entity e) {
        e.updatedAt = bump(e.updatedAt);
        e.dirty = true;
        e.version++;
    }

    public static Entity parse(String kind, JSONObject o) {
        switch (kind) {
            case LISTS: return ShoppingList.fromJson(o);
            case RECIPES: return Recipe.fromJson(o);
            default: return Receipt.fromJson(o);
        }
    }

    private void load() {
        if (!localFile.exists()) return;
        try {
            JSONObject root = new JSONObject(new String(IoUtil.readFile(localFile), StandardCharsets.UTF_8));
            for (String kind : KINDS) {
                JSONArray arr = root.optJSONArray(kind);
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    Entity e = parse(kind, o);
                    String sha = o.optString("_sha", "");
                    e.sha = sha.isEmpty() ? null : sha;
                    e.dirty = o.optBoolean("_dirty", false);
                    e.version = o.optLong("_ver", 0);
                    if (e instanceof Receipt) ((Receipt) e).imagePending = o.optBoolean("_img", false);
                    if (!e.id.isEmpty()) data.get(kind).put(e.id, e);
                }
            }
        } catch (IOException | JSONException ignored) {
            // corrupt cache: start empty, the next pull will refill it from GitHub
        }
    }

    private void persist() {
        try {
            JSONObject root = new JSONObject();
            for (String kind : KINDS) {
                JSONArray arr = new JSONArray();
                for (Entity e : Objects.requireNonNull(data.get(kind)).values()) {
                    JSONObject o = e.toJson();
                    o.put("_sha", e.sha == null ? "" : e.sha);
                    o.put("_dirty", e.dirty);
                    o.put("_ver", e.version);
                    if (e instanceof Receipt) o.put("_img", ((Receipt) e).imagePending);
                    arr.put(o);
                }
                root.put(kind, arr);
            }
            final byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);
            io.execute(() -> {
                try {
                    File tmp = new File(localFile.getPath() + ".tmp");
                    IoUtil.writeFile(tmp, bytes);
                    //noinspection ResultOfMethodCallIgnored
                    tmp.renameTo(localFile);
                } catch (IOException ignored) {
                }
            });
        } catch (JSONException ignored) {
        }
    }

    // ------------------------------------------------------------------ shopping lists

    public synchronized List<ShoppingList> getLists() {
        List<ShoppingList> out = new ArrayList<>();
        for (Entity e : data.get(LISTS).values()) if (!e.deleted) out.add((ShoppingList) e.copy());
        Collections.sort(out, (a, b) -> {
            if (a.isMain() != b.isMain()) return a.isMain() ? -1 : 1;
            return Long.compare(b.createdAt, a.createdAt);
        });
        return out;
    }

    public synchronized ShoppingList getList(String id) {
        Entity e = data.get(LISTS).get(id);
        return (e == null || e.deleted) ? null : (ShoppingList) e.copy();
    }

    private ShoppingList list(String id) {
        Entity e = data.get(LISTS).get(id);
        return (e == null || e.deleted) ? null : (ShoppingList) e;
    }

    public synchronized ShoppingList createList(String name) {
        long now = System.currentTimeMillis();
        ShoppingList l = new ShoppingList();
        l.id = newId();
        l.name = name;
        l.nameUpdatedAt = now;
        l.createdAt = now;
        touch(l);
        data.get(LISTS).put(l.id, l);
        commit();
        return (ShoppingList) l.copy();
    }

    public synchronized void renameList(String listId, String name) {
        ShoppingList l = list(listId);
        if (l == null) return;
        l.name = name;
        l.nameUpdatedAt = bump(l.nameUpdatedAt);
        touch(l);
        commit();
    }

    public synchronized void deleteList(String listId) {
        if (MAIN_ID.equals(listId)) return;     // the main list can never be removed
        ShoppingList l = list(listId);
        if (l == null) return;
        l.deleted = true;
        touch(l);
        commit();
    }

    public synchronized void addItem(String listId, String text) {
        ShoppingList l = list(listId);
        text = text == null ? "" : text.trim();
        if (l == null || text.isEmpty()) return;
        long now = System.currentTimeMillis();
        ListItem it = new ListItem();
        it.id = newId();
        it.text = text;
        it.createdAt = now;
        it.updatedAt = now;
        l.items.add(it);
        touch(l);
        commit();
    }

    public synchronized void setItemChecked(String listId, String itemId, boolean checked) {
        ShoppingList l = list(listId);
        ListItem it = l == null ? null : l.findItem(itemId);
        if (it == null) return;
        it.checked = checked;
        it.updatedAt = bump(it.updatedAt);
        touch(l);
        commit();
    }

    public synchronized void editItem(String listId, String itemId, String text) {
        ShoppingList l = list(listId);
        ListItem it = l == null ? null : l.findItem(itemId);
        text = text == null ? "" : text.trim();
        if (it == null || text.isEmpty()) return;
        it.text = text;
        it.updatedAt = bump(it.updatedAt);
        touch(l);
        commit();
    }

    public synchronized void deleteItem(String listId, String itemId) {
        ShoppingList l = list(listId);
        ListItem it = l == null ? null : l.findItem(itemId);
        if (it == null) return;
        it.deleted = true;
        it.updatedAt = bump(it.updatedAt);
        touch(l);
        commit();
    }

    public synchronized void clearChecked(String listId) {
        ShoppingList l = list(listId);
        if (l == null) return;
        boolean any = false;
        for (ListItem it : l.items) {
            if (!it.deleted && it.checked) {
                it.deleted = true;
                it.updatedAt = bump(it.updatedAt);
                any = true;
            }
        }
        if (any) {
            touch(l);
            commit();
        }
    }

    /** Adds ingredients to the main list. Returns how many were actually added/restored. */
    public synchronized int addIngredientsToMain(List<String> ingredients) {
        ShoppingList main = list(MAIN_ID);
        if (main == null) return 0;
        int added = 0;
        long now = System.currentTimeMillis();
        for (String raw : ingredients) {
            String t = raw == null ? "" : raw.trim();
            if (t.isEmpty()) continue;
            ListItem existing = null;
            for (ListItem it : main.items) {
                if (!it.deleted && it.text.equalsIgnoreCase(t)) { existing = it; break; }
            }
            if (existing != null) {
                if (existing.checked) {            // already there but ticked: put it back on the list
                    existing.checked = false;
                    existing.updatedAt = bump(existing.updatedAt);
                    added++;
                }
                continue;
            }
            ListItem it = new ListItem();
            it.id = newId();
            it.text = t;
            it.createdAt = now + added;
            it.updatedAt = now + added;
            main.items.add(it);
            added++;
        }
        if (added > 0) {
            touch(main);
            commit();
        }
        return added;
    }

    // ------------------------------------------------------------------ recipes

    public synchronized List<Recipe> getRecipes() {
        List<Recipe> out = new ArrayList<>();
        for (Entity e : data.get(RECIPES).values()) if (!e.deleted) out.add((Recipe) e.copy());
        Collections.sort(out, (a, b) -> a.name.toLowerCase(Locale.ROOT).compareTo(b.name.toLowerCase(Locale.ROOT)));
        return out;
    }

    public synchronized Recipe getRecipe(String id) {
        Entity e = data.get(RECIPES).get(id);
        return (e == null || e.deleted) ? null : (Recipe) e.copy();
    }

    /** Create (id == null) or update a recipe. Returns its id. */
    public synchronized String saveRecipe(String id, String name, String servings,
                                          List<String> ingredients, String instructions) {
        Recipe r = id == null ? null : (Recipe) data.get(RECIPES).get(id);
        if (r == null) {
            r = new Recipe();
            r.id = newId();
            r.createdAt = System.currentTimeMillis();
            data.get(RECIPES).put(r.id, r);
        }
        r.name = name;
        r.servings = servings;
        r.ingredients = new ArrayList<>(ingredients);
        r.instructions = instructions;
        r.deleted = false;
        touch(r);
        commit();
        return r.id;
    }

    public synchronized void deleteRecipe(String id) {
        Recipe r = (Recipe) data.get(RECIPES).get(id);
        if (r == null) return;
        r.deleted = true;
        touch(r);
        commit();
    }

    // ------------------------------------------------------------------ receipts

    public synchronized List<Receipt> getReceipts() {
        List<Receipt> out = new ArrayList<>();
        for (Entity e : data.get(RECEIPTS).values()) if (!e.deleted) out.add((Receipt) e.copy());
        Collections.sort(out, (a, b) -> Long.compare(b.createdAt, a.createdAt));
        return out;
    }

    public File imageFile(String imageName) {
        return new File(imageDir, imageName);
    }

    public synchronized void addReceipt(byte[] jpeg) throws IOException {
        String id = newId();
        Receipt r = new Receipt();
        r.id = id;
        r.imageName = id + ".jpg";
        r.createdAt = System.currentTimeMillis();
        r.imagePending = true;
        IoUtil.writeFile(imageFile(r.imageName), jpeg);
        touch(r);
        data.get(RECEIPTS).put(id, r);
        commit();
    }

    public synchronized void setReceiptEmoji(String id, String emoji) {
        Receipt r = (Receipt) data.get(RECEIPTS).get(id);
        if (r == null || r.deleted) return;
        r.emoji = emoji == null ? "" : emoji;
        touch(r);
        commit();
    }

    public synchronized void deleteReceipt(String id) {
        Receipt r = (Receipt) data.get(RECEIPTS).get(id);
        if (r == null) return;
        r.deleted = true;
        touch(r);
        //noinspection ResultOfMethodCallIgnored
        imageFile(r.imageName).delete();
        commit();
    }

    // ------------------------------------------------------------------ used by SyncManager

    public synchronized boolean hasDirty() {
        for (String kind : KINDS) for (Entity e : data.get(kind).values()) if (e.dirty) return true;
        return false;
    }

    public synchronized List<Entity> dirtyCopies(String kind) {
        List<Entity> out = new ArrayList<>();
        for (Entity e : data.get(kind).values()) if (e.dirty) out.add(e.copy());
        return out;
    }

    public synchronized String knownSha(String kind, String id) {
        Entity e = data.get(kind).get(id);
        return e == null ? null : e.sha;
    }

    private static String canon(Entity e) {
        return e.toJson().toString();
    }

    /** Merge a version we just downloaded from GitHub into the local copy. */
    public synchronized void applyRemote(String kind, Entity remote, String sha) {
        Map<String, Entity> m = data.get(kind);
        Entity local = m.get(remote.id);
        if (local == null) {
            remote.sha = sha;
            remote.dirty = false;
            remote.version = 0;
            m.put(remote.id, remote);
        } else {
            local.mergeFrom(remote);
            local.sha = sha;
            // If the merge ended up different from what's on GitHub, we still owe it a push.
            if (!canon(local).equals(canon(remote))) local.dirty = true;
        }
        persist();
        notifyChanged();
    }

    /** Called after a successful push of a snapshot taken at `versionAtSnapshot`. */
    public synchronized void markPushed(String kind, String id, Entity pushed, String newSha, long versionAtSnapshot) {
        Entity cur = data.get(kind).get(id);
        if (cur == null) return;
        cur.mergeFrom(pushed);
        cur.sha = newSha;
        if (cur.version == versionAtSnapshot) cur.dirty = false;   // untouched since the snapshot
        persist();
        notifyChanged();
    }

    public synchronized void clearImagePending(String id) {
        Entity e = data.get(RECEIPTS).get(id);
        if (e instanceof Receipt) {
            ((Receipt) e).imagePending = false;
            persist();
        }
    }

    public synchronized List<Receipt> receiptsMissingImage() {
        List<Receipt> out = new ArrayList<>();
        for (Entity e : data.get(RECEIPTS).values()) {
            Receipt r = (Receipt) e;
            if (!r.deleted && !r.imagePending && !r.imageName.isEmpty() && !imageFile(r.imageName).exists()) {
                out.add((Receipt) r.copy());
            }
        }
        return out;
    }

    public void saveImage(String imageName, byte[] bytes) throws IOException {
        IoUtil.writeFile(imageFile(imageName), bytes);
        notifyChanged();
    }
}
