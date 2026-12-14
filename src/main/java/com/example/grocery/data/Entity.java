package com.example.grocery.data;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Something that is stored as one JSON file in the GitHub repo (a list, a recipe or a receipt).
 * updatedAt / deleted are synced. sha / dirty / version are local-only sync bookkeeping.
 */
public abstract class Entity {
    public String id = "";
    public long updatedAt;
    public boolean deleted;

    // ---- local only (never written to GitHub) ----
    public String sha;       // blob sha of the version we last saw on GitHub
    public boolean dirty;    // local changes not yet pushed
    public long version;     // bumped on every local edit

    protected abstract JSONObject build() throws JSONException;

    /** Merge another copy of the same entity into this one (never loses newer data). */
    public abstract void mergeFrom(Entity other);

    public abstract Entity copy();

    public final JSONObject toJson() {
        try {
            return build();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    protected void copyMetaTo(Entity o) {
        o.sha = sha;
        o.dirty = dirty;
        o.version = version;
    }
}
