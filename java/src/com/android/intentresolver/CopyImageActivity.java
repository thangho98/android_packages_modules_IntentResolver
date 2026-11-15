/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.intentresolver;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Process;
import android.util.Log;
import android.widget.Toast;

/**
 * Puts a shared image on the clipboard. Started by the Sharesheet "Copy image" action as the
 * sharing app, so it holds that app's read grant for the image.
 */
public class CopyImageActivity extends Activity {
    private static final String TAG = "CopyImageActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final Intent intent = getIntent();
        final Uri src = Intent.ACTION_SEND.equals(intent.getAction())
                ? intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class) : null;
        // This activity is exported; only copy what the launching app may read itself, so it
        // can't be used to read content through the Sharesheet's own permissions.
        final int caller = getLaunchedFromUid();
        if (src == null || caller == Process.INVALID_UID
                || checkUriPermission(src, -1, caller, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Refusing to copy " + src + " for uid " + caller);
            done(false);
            return;
        }
        final String intentType = intent.getType();
        new Thread(() -> {
            boolean ok = false;
            try {
                String mime = getContentResolver().getType(src);
                if (mime == null || !mime.startsWith("image/")) mime = intentType;
                if (mime == null || !mime.startsWith("image/") || mime.endsWith("/*")) {
                    mime = "image/png";
                }
                Uri copy = ClipImageProvider.copy(this, src, mime);
                getSystemService(ClipboardManager.class).setPrimaryClip(
                        new ClipData(null, new String[] {mime}, new ClipData.Item(copy)));
                ok = true;
            } catch (Exception e) {
                Log.e(TAG, "Failed to copy image " + src, e);
            }
            final boolean result = ok;
            runOnUiThread(() -> done(result));
        }, "CopyImage").start();
    }

    private void done(boolean ok) {
        // On success SystemUI shows its clipboard preview, so only failures need a message.
        if (!ok) {
            Toast.makeText(getApplicationContext(), R.string.copy_image_failed,
                    Toast.LENGTH_SHORT).show();
        }
        finish();
    }
}
