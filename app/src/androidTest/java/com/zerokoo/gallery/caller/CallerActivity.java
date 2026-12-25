package com.zerokoo.gallery.caller;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.StrictMode;
import androidx.annotation.Nullable;

/**
 * 셸이나 테스트가 시키는 대로 이 앱을 부른다. "intent" 로 받은 것은 그대로 부른다. 테스트의 APK 에는 앱과 겹치는 코틀린이 빠져 있어 자바로 쓴다.
 */
public class CallerActivity extends Activity {
    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (state == null) act(getIntent());
    }

    private void act(Intent order) {
        Intent whole = order.getParcelableExtra("intent");
        if (whole != null) {
            if (order.getBooleanExtra("unreadable", false)) {
                Bundle extras = new Bundle();
                extras.putSerializable("photoId", new Unreadable());
                whole.putExtra("android-support-nav:controller:deepLinkExtras", extras);
            }
            startActivity(whole);
            return;
        }
        if (order.getStringExtra("open") == null) return;
        Intent open = new Intent(order.getStringExtra("action"));
        open.setDataAndType(Uri.parse(order.getStringExtra("open")), "image/png");
        open.setClassName("com.zerokoo.gallery", "com.zerokoo.gallery.app.OpenPhotoActivity");
        open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (order.getBooleanExtra("newTask", false)) open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        // 앱이 풀 수 없는 덤과, Navigation 이 읽는 덤.
        open.putExtra("photoId", new Unreadable());
        open.putExtra("android-support-nav:controller:deepLinkIds", new int[] {1, 2, 3});
        // 남의 앱은 file 주소를 넘기지 않는다는 규칙을 스스로 끌 수 있다.
        StrictMode.setVmPolicy(StrictMode.VmPolicy.LAX);
        startActivity(open);
    }

    /** 이 앱에는 없는 클래스. */
    private static class Unreadable implements java.io.Serializable {}
}
