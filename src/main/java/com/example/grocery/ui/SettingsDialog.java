package com.example.grocery.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import com.example.grocery.R;
import com.example.grocery.data.Prefs;
import com.example.grocery.data.SyncManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class SettingsDialog {
    private SettingsDialog() {}

    public static void show(Context ctx) {
        Prefs prefs = new Prefs(ctx);
        View v = LayoutInflater.from(ctx).inflate(R.layout.dialog_settings, null);
        EditText repo = v.findViewById(R.id.input_repo);
        EditText token = v.findViewById(R.id.input_token);
        EditText branch = v.findViewById(R.id.input_branch);
        repo.setText(prefs.getRepo());
        token.setText(prefs.getToken());
        branch.setText(prefs.getBranch());

        new MaterialAlertDialogBuilder(ctx)
                .setTitle("GitHub sync")
                .setView(v)
                .setPositiveButton("Save", (d, w) -> {
                    String r = repo.getText().toString().trim();
                    if (!r.matches("[^/\\s]+/[^/\\s]+")) {
                        Toast.makeText(ctx, "Repository must look like owner/name", Toast.LENGTH_LONG).show();
                        return;
                    }
                    prefs.save(r, token.getText().toString(), branch.getText().toString());
                    SyncManager.get(ctx).restart();
                })
                .setNegativeButton("Later", null)
                .show();
    }
}
