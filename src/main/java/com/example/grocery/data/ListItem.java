package com.example.grocery.data;

import org.json.JSONException;
import org.json.JSONObject;

public class ListItem {
    public String id = "";
    public String text = "";
    public boolean checked;
    public boolean deleted;
    public long createdAt;
    public long updatedAt;

    public JSONObject toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("text", text);
            o.put("checked", checked);
            o.put("deleted", deleted);
            o.put("createdAt", createdAt);
            o.put("updatedAt", updatedAt);
            return o;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static ListItem fromJson(JSONObject o) {
        ListItem i = new ListItem();
        i.id = o.optString("id", "");
        i.text = o.optString("text", "");
        i.checked = o.optBoolean("checked", false);
        i.deleted = o.optBoolean("deleted", false);
        i.createdAt = o.optLong("createdAt", 0);
        i.updatedAt = o.optLong("updatedAt", 0);
        return i;
    }

    public ListItem copy() {
        ListItem c = new ListItem();
        c.id = id;
        c.text = text;
        c.checked = checked;
        c.deleted = deleted;
        c.createdAt = createdAt;
        c.updatedAt = updatedAt;
        return c;
    }
}
