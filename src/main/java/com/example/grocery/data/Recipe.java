package com.example.grocery.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class Recipe extends Entity {
    public String name = "";
    public String servings = "";
    public String instructions = "";
    public List<String> ingredients = new ArrayList<>();
    public long createdAt;

    @Override
    protected JSONObject build() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("servings", servings);
        o.put("instructions", instructions);
        o.put("createdAt", createdAt);
        o.put("updatedAt", updatedAt);
        o.put("deleted", deleted);
        JSONArray arr = new JSONArray();
        for (String s : ingredients) arr.put(s);
        o.put("ingredients", arr);
        return o;
    }

    public static Recipe fromJson(JSONObject o) {
        Recipe r = new Recipe();
        r.id = o.optString("id", "");
        r.name = o.optString("name", "");
        r.servings = o.optString("servings", "");
        r.instructions = o.optString("instructions", "");
        r.createdAt = o.optLong("createdAt", 0);
        r.updatedAt = o.optLong("updatedAt", 0);
        r.deleted = o.optBoolean("deleted", false);
        JSONArray arr = o.optJSONArray("ingredients");
        if (arr != null) for (int i = 0; i < arr.length(); i++) r.ingredients.add(arr.optString(i, ""));
        return r;
    }

    /** Whole-recipe last-writer-wins; a delete always sticks. */
    @Override
    public void mergeFrom(Entity e) {
        Recipe o = (Recipe) e;
        boolean del = deleted || o.deleted;
        if (o.updatedAt > updatedAt) {
            name = o.name;
            servings = o.servings;
            instructions = o.instructions;
            ingredients = new ArrayList<>(o.ingredients);
            createdAt = o.createdAt;
            updatedAt = o.updatedAt;
        }
        deleted = del;
    }

    @Override
    public Entity copy() {
        Recipe c = fromJson(toJson());
        copyMetaTo(c);
        return c;
    }
}
