package com.zerokoo.gallery.caller;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** 빌려준 사진을 거둔다. */
public class TakeBackReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent order) {
        context.revokeUriPermission(Uri.parse(order.getStringExtra("uri")), Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }
}
