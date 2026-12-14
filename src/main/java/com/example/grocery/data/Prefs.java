package com.example.grocery.data;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("grocery_prefs", Context.MODE_PRIVATE);
    }

    public String getRepo() { return sp.getString("repo", ""); }
    public String getToken() { return sp.getString("token", ""); }
    public String getBranch() {
        String b = sp.getString("branch", "main");
        return b.isEmpty() ? "main" : b;
    }

    public void save(String repo, String token, String branch) {
        sp.edit()
                .putString("repo", repo.trim())
                .putString("token", token.trim())
                .putString("branch", branch.trim())
                .apply();
    }

    public boolean isConfigured() {
        String r = getRepo();
        int slash = r.indexOf('/');
        return slash > 0 && slash < r.length() - 1 && !getToken().isEmpty();
    }

    public String owner() { return getRepo().split("/")[0]; }
    public String repoName() { return getRepo().split("/")[1]; }
}
