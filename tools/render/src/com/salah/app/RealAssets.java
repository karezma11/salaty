package com.salah.app;

import com.android.ide.common.rendering.api.AssetRepository;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/** getAssets().open("quran/93.txt") reads the app's assets folder; fonts and pictures are read by path. */
final class RealAssets extends AssetRepository {

    @Override
    public boolean isSupported() {
        return true;
    }

    @Override
    public InputStream openAsset(String path, int mode) throws IOException {
        return new FileInputStream(new File(System.getProperty("real.assets"), path));
    }

    @Override
    public InputStream openNonAsset(int cookie, String path, int mode) throws IOException {
        return new FileInputStream(path);
    }

    @Override
    public boolean isFileResource(String path) {
        return new File(path).isFile();
    }
}
