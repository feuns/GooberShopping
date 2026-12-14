package com.example.grocery.data;

import org.json.JSONException;
import org.json.JSONObject;

public class Receipt extends Entity {
    public String imageName = "";   // file name under images/ in the repo
    public String emoji = "";       // "" = not marked, otherwise the reaction (e.g. a tick) = paid
    public long createdAt;

    // local only: image still has to be uploaded to GitHub
    public boolean imagePending;

    public boolean isPaid() {
        return emoji != null && !emoji.isEmpty();
    }

    @Override
    protected JSONObject build() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("imageName", imageName);
        o.put("emoji", emoji);
        o.put("createdAt", createdAt);
        o.put("updatedAt", updatedAt);
        o.put("deleted", deleted);
        return o;
    }

    public static Receipt fromJson(JSONObject o) {
        Receipt r = new Receipt();
        r.id = o.optString("id", "");
        r.imageName = o.optString("imageName", "");
        r.emoji = o.optString("emoji", "");
        r.createdAt = o.optLong("createdAt", 0);
        r.updatedAt = o.optLong("updatedAt", 0);
        r.deleted = o.optBoolean("deleted", false);
        return r;
    }

    @Override
    public void mergeFrom(Entity e) {
        Receipt o = (Receipt) e;
        boolean del = deleted || o.deleted;
        if (o.updatedAt > updatedAt) {
            emoji = o.emoji;
            updatedAt = o.updatedAt;
        }
        if (imageName.isEmpty()) imageName = o.imageName;
        deleted = del;
    }

    @Override
    public Entity copy() {
        Receipt c = fromJson(toJson());
        copyMetaTo(c);
        c.imagePending = imagePending;
        return c;
    }
}
