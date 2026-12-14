package com.example.grocery.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class ShoppingList extends Entity {
    public String name = "";
    public long nameUpdatedAt;
    public long createdAt;
    public final List<ListItem> items = new ArrayList<>();

    private static final Comparator<ListItem> ITEM_ORDER = (a, b) -> {
        int c = Long.compare(a.createdAt, b.createdAt);
        return c != 0 ? c : a.id.compareTo(b.id);
    };

    public boolean isMain() {
        return DataStore.MAIN_ID.equals(id);
    }

    public ListItem findItem(String itemId) {
        for (ListItem i : items) if (i.id.equals(itemId)) return i;
        return null;
    }

    /** Non-deleted items, oldest first (copies, safe to hand to the UI). */
    public List<ListItem> visibleItems() {
        List<ListItem> out = new ArrayList<>();
        for (ListItem i : items) if (!i.deleted) out.add(i.copy());
        Collections.sort(out, ITEM_ORDER);
        return out;
    }

    @Override
    protected JSONObject build() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("nameUpdatedAt", nameUpdatedAt);
        o.put("createdAt", createdAt);
        o.put("updatedAt", updatedAt);
        o.put("deleted", deleted);
        List<ListItem> sorted = new ArrayList<>(items);
        Collections.sort(sorted, ITEM_ORDER);
        JSONArray arr = new JSONArray();
        for (ListItem i : sorted) arr.put(i.toJson());
        o.put("items", arr);
        return o;
    }

    public static ShoppingList fromJson(JSONObject o) {
        ShoppingList l = new ShoppingList();
        l.id = o.optString("id", "");
        l.name = o.optString("name", "");
        l.nameUpdatedAt = o.optLong("nameUpdatedAt", 0);
        l.createdAt = o.optLong("createdAt", 0);
        l.updatedAt = o.optLong("updatedAt", 0);
        l.deleted = o.optBoolean("deleted", false);
        JSONArray arr = o.optJSONArray("items");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject io = arr.optJSONObject(i);
                if (io != null) l.items.add(ListItem.fromJson(io));
            }
        }
        return l;
    }

    @Override
    public void mergeFrom(Entity e) {
        ShoppingList o = (ShoppingList) e;
        if (o.nameUpdatedAt > nameUpdatedAt) {
            name = o.name;
            nameUpdatedAt = o.nameUpdatedAt;
        }
        deleted = deleted || o.deleted;
        updatedAt = Math.max(updatedAt, o.updatedAt);
        // Item-level merge: newest edit of each item wins, so two people can
        // tick/add/edit different items at the same time without clobbering.
        for (ListItem theirs : o.items) {
            ListItem mine = findItem(theirs.id);
            if (mine == null) {
                items.add(theirs.copy());
            } else if (theirs.updatedAt > mine.updatedAt) {
                mine.text = theirs.text;
                mine.checked = theirs.checked;
                mine.deleted = theirs.deleted;
                mine.createdAt = theirs.createdAt;
                mine.updatedAt = theirs.updatedAt;
            }
        }
    }

    @Override
    public Entity copy() {
        ShoppingList c = fromJson(toJson());
        copyMetaTo(c);
        return c;
    }
}
