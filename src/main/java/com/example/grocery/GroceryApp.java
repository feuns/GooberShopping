package com.example.grocery;

import android.app.Application;

import com.example.grocery.data.DataStore;
import com.example.grocery.data.SyncManager;

public class GroceryApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        DataStore.get(this);
        SyncManager.get(this);
    }
}
