package com.fs.traceweb.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.fs.traceweb.data.AccountManager;
import com.fs.traceweb.data.AnalyticsStore;
import com.fs.traceweb.data.BrowserDataStore;
import com.fs.traceweb.downloads.DownloadManagerPro;
import com.fs.traceweb.har.HarRecorder;
import com.fs.traceweb.resources.ResourceManager;
import com.fs.traceweb.settings.SettingsManager;
import com.fs.traceweb.storage.StorageManager;
import com.fs.traceweb.theme.ThemeManager;
import com.fs.traceweb.updates.UpdateManager;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppContainer {
    public final Context context;
    public final ExecutorService executor;
    public final Handler mainHandler;
    public final SettingsManager settings;
    public final ThemeManager theme;
    public final StorageManager storage;
    public final BrowserDataStore dataStore;
    public final AccountManager accounts;
    public final AnalyticsStore analytics;
    public final HarRecorder recorder;
    public final ResourceManager resources;
    public final DownloadManagerPro downloads;
    public final UpdateManager updates;

    public AppContainer(Context context) {
        this.context = context.getApplicationContext();
        this.executor = Executors.newCachedThreadPool();
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.settings = new SettingsManager(this.context);
        this.theme = new ThemeManager(this.context, this.settings);
        this.storage = new StorageManager(this.context);
        this.dataStore = new BrowserDataStore(this.storage);
        this.accounts = new AccountManager(this.storage);
        this.analytics = new AnalyticsStore(this.storage);
        this.recorder = new HarRecorder(this.storage, this.settings);
        this.resources = new ResourceManager(this.storage);
        this.downloads = new DownloadManagerPro(this.storage, this.executor);
        this.updates = new UpdateManager(this.context, this.storage, this.settings);

        this.recorder.setListener(meta -> analytics.record(meta));
    }

    public void runOnUi(Runnable r) {
        mainHandler.post(r);
    }

    public void runBg(Runnable r) {
        executor.execute(r);
    }
}
