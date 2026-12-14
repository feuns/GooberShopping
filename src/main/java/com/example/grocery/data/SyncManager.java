package com.example.grocery.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Keeps the local DataStore and the private GitHub repo in step.
 *
 * Repo layout:  lists/<id>.json   recipes/<id>.json   receipts/<id>.json   images/<id>.jpg
 *
 * Two people editing at once: every list/recipe/receipt is its own file, so you rarely touch the
 * same file. When you do (GitHub answers 409/422 because the file changed under you) we download
 * the other person's version, merge it item-by-item with ours, and push the merged result.
 * Every few seconds (while the app is open) we ask GitHub what changed, using ETags so that
 * "nothing changed" answers are free and don't count against the API rate limit.
 */
public class SyncManager {

    public interface StatusListener {
        void onStatus(String text);   // main thread
    }

    private static final long POLL_SECONDS = 5;

    private static SyncManager instance;

    public static synchronized SyncManager get(Context c) {
        if (instance == null) instance = new SyncManager(c.getApplicationContext());
        return instance;
    }

    private final DataStore store;
    private final Prefs prefs;
    private final ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, String> etags = new HashMap<>();
    private final AtomicBoolean queued = new AtomicBoolean(false);
    private volatile boolean foreground;
    private volatile StatusListener listener;
    private volatile String status = "";

    private SyncManager(Context ctx) {
        store = DataStore.get(ctx);
        prefs = new Prefs(ctx);
        store.setSyncTrigger(this::requestSync);
        ex.scheduleWithFixedDelay(this::tickSafely, 2, POLL_SECONDS, TimeUnit.SECONDS);
    }

    public void setStatusListener(StatusListener l) {
        listener = l;
        if (l != null) l.onStatus(status);
    }

    public void setForeground(boolean f) {
        foreground = f;
        if (f) requestSync();
    }

    /** Call after the GitHub settings changed. */
    public void restart() {
        ex.execute(etags::clear);
        requestSync();
    }

    public void requestSync() {
        if (queued.compareAndSet(false, true)) {
            ex.schedule(() -> {
                queued.set(false);
                tickSafely();
            }, 500, TimeUnit.MILLISECONDS);
        }
    }

    private void setStatus(String s) {
        if (s.equals(status)) return;
        status = s;
        main.post(() -> {
            StatusListener l = listener;
            if (l != null) l.onStatus(s);
        });
    }

    private void tickSafely() {
        try {
            tick();
        } catch (Throwable t) {
            Log.w("SyncManager", "tick failed", t);
        }
    }

    private void tick() {
        if (!prefs.isConfigured()) {
            setStatus("Not connected");
            return;
        }
        GitHubClient c = new GitHubClient(prefs.owner(), prefs.repoName(), prefs.getBranch(), prefs.getToken());
        try {
            if (store.hasDirty()) setStatus("Syncing…");
            pushAll(c);
            if (foreground) pullAll(c);
            setStatus(store.hasDirty() ? "Waiting to sync" : "Synced");
        } catch (GitHubClient.ApiException e) {
            if (e.code == 401 || e.code == 403 || e.code == 404) setStatus("Check token / repo in settings");
            else setStatus("Sync error (" + e.code + ")");
        } catch (IOException e) {
            setStatus("Offline");
        } catch (Exception e) {
            Log.w("SyncManager", "sync error", e);
            setStatus("Sync error");
        }
    }

    // ------------------------------------------------------------------ push

    private void pushAll(GitHubClient c) throws Exception {
        for (String kind : DataStore.KINDS) {
            for (Entity e : store.dirtyCopies(kind)) pushEntity(c, kind, e);
        }
    }

    private void pushEntity(GitHubClient c, String kind, Entity e) throws Exception {
        // Receipt photo first, so nobody ever sees a receipt without its image.
        if (e instanceof Receipt && ((Receipt) e).imagePending) {
            Receipt r = (Receipt) e;
            File f = store.imageFile(r.imageName);
            if (f.exists()) {
                GitHubClient.Response pr = c.putFile("images/" + r.imageName, IoUtil.readFile(f), null, "Add receipt image");
                // 422 = it's already there (an earlier attempt whose answer got lost)
                if (pr.code != 200 && pr.code != 201 && pr.code != 422) throw new GitHubClient.ApiException(pr.code);
            }
            store.clearImagePending(r.id);
        }

        String path = kind + "/" + e.id + ".json";
        Entity toPush = e;
        String sha = e.sha;
        for (int attempt = 0; attempt < 5; attempt++) {
            byte[] bytes = toPush.toJson().toString().getBytes(StandardCharsets.UTF_8);
            GitHubClient.Response r = c.putFile(path, bytes, sha, "Update " + kind);
            if (r.code == 200 || r.code == 201) {
                String newSha = new JSONObject(r.body).getJSONObject("content").getString("sha");
                store.markPushed(kind, e.id, toPush, newSha, e.version);
                return;
            }
            if (r.code == 409 || r.code == 422) {
                // Someone else changed (or created) this file. Fetch theirs, merge, try again.
                Remote remote = fetch(c, kind, e.id);
                if (remote == null) {
                    sha = null;
                } else {
                    Entity merged = toPush.copy();
                    merged.mergeFrom(remote.entity);
                    toPush = merged;
                    sha = remote.sha;
                }
                continue;
            }
            throw new GitHubClient.ApiException(r.code);
        }
        // Still conflicting after 5 tries: leave it dirty, the next tick will try again.
    }

    // ------------------------------------------------------------------ pull

    private static class Remote {
        Entity entity;
        String sha;
    }

    private Remote fetch(GitHubClient c, String kind, String id) throws Exception {
        GitHubClient.Response r = c.getFile(kind + "/" + id + ".json");
        if (r.code == 404) return null;
        if (r.code != 200) throw new GitHubClient.ApiException(r.code);
        JSONObject o = new JSONObject(r.body);
        byte[] data = Base64.decode(o.getString("content"), Base64.DEFAULT);
        Remote rm = new Remote();
        rm.sha = o.getString("sha");
        rm.entity = DataStore.parse(kind, new JSONObject(new String(data, StandardCharsets.UTF_8)));
        return rm;
    }

    private void pullAll(GitHubClient c) throws Exception {
        for (String kind : DataStore.KINDS) {
            GitHubClient.Response r = c.listDir(kind, etags.get(kind));
            if (r.code == 304 || r.code == 404) continue;   // unchanged / folder doesn't exist yet
            if (r.code != 200) throw new GitHubClient.ApiException(r.code);

            JSONArray arr = new JSONArray(r.body);
            boolean announced = false;
            boolean allFresh = true;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject f = arr.getJSONObject(i);
                String name = f.getString("name");
                if (!name.endsWith(".json")) continue;
                String id = name.substring(0, name.length() - 5);
                String sha = f.getString("sha");
                if (sha.equals(store.knownSha(kind, id))) continue;     // already have this version
                if (!announced) {
                    setStatus("Syncing…");
                    announced = true;
                }
                try {
                    Remote rm = fetch(c, kind, id);
                    if (rm != null) {
                        store.applyRemote(kind, rm.entity, rm.sha);
                        if (!rm.sha.equals(sha)) allFresh = false;       // GitHub served a slightly stale copy
                    }
                } catch (JSONException bad) {
                    Log.w("SyncManager", "skipping unreadable file " + name, bad);
                }
            }
            if (allFresh && r.etag != null) etags.put(kind, r.etag);
        }

        // Download any receipt photos we don't have yet.
        List<Receipt> missing = store.receiptsMissingImage();
        for (Receipt rc : missing) {
            try {
                byte[] bytes = c.getRaw("images/" + rc.imageName);
                store.saveImage(rc.imageName, bytes);
            } catch (GitHubClient.ApiException e) {
                if (e.code != 404) throw e;
            }
        }
    }
}
