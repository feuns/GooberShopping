package com.example.grocery;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.example.grocery.data.Prefs;
import com.example.grocery.data.SyncManager;
import com.example.grocery.ui.HomeFragment;
import com.example.grocery.ui.ReceiptsFragment;
import com.example.grocery.ui.RecipesFragment;
import com.example.grocery.ui.SettingsDialog;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    private TextView statusView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        View root = findViewById(R.id.root);
        View bottomBar = findViewById(R.id.bottom_bar);
        BottomNavigationView nav = findViewById(R.id.bottom_nav);
        statusView = findViewById(R.id.sync_status);

        // Keep content clear of the status bar / gesture bar / keyboard, and hide the
        // bottom navigation while the keyboard is up.
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            boolean imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime());
            v.setPadding(sys.left, sys.top, sys.right, imeVisible ? ime.bottom : sys.bottom);
            bottomBar.setVisibility(imeVisible ? View.GONE : View.VISIBLE);
            return WindowInsetsCompat.CONSUMED;
        });

        findViewById(R.id.btn_settings).setOnClickListener(v -> SettingsDialog.show(this));

        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
            Fragment f;
            if (id == R.id.nav_home) {
                if (current instanceof HomeFragment) return true;
                f = new HomeFragment();
            } else if (id == R.id.nav_recipes) {
                if (current instanceof RecipesFragment) return true;
                f = new RecipesFragment();
            } else {
                if (current instanceof ReceiptsFragment) return true;
                f = new ReceiptsFragment();
            }
            getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, f)
                    .commit();
            return true;
        });
        // Tapping the current tab again returns to that tab's first screen.
        nav.setOnItemReselectedListener(item ->
                getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE));

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new HomeFragment())
                    .commit();
            if (!new Prefs(this).isConfigured()) SettingsDialog.show(this);   // first launch
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        SyncManager sync = SyncManager.get(this);
        sync.setStatusListener(text -> statusView.setText(text));
        sync.setForeground(true);
    }

    @Override
    protected void onStop() {
        super.onStop();
        SyncManager sync = SyncManager.get(this);
        sync.setForeground(false);
        sync.setStatusListener(null);
        sync.requestSync();   // flush anything still waiting to be pushed
    }

    /** Opens a detail screen on top of the current tab (system Back returns). */
    public void openFragment(Fragment f) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, f)
                .addToBackStack(null)
                .commit();
    }
}
