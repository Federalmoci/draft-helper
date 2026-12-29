package id.baca.draft;

import android.app.*;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.webkit.WebView;
import android.widget.Button;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Button mulai = new Button(this);
        mulai.setText("Mulai Draft Helper");
        mulai.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
                return;
            }
            startForegroundService(new Intent(this, Svc.class));
            moveTaskToBack(true);
        });
        setContentView(mulai);
    }

    public static class Svc extends Service {
        private WindowManager wm;
        private Button tombol;
        private WebView web;
        private boolean buka;

        @Override public IBinder onBind(Intent i) { return null; }

        @Override public void onCreate() {
            super.onCreate();
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel("d", "Draft", NotificationManager.IMPORTANCE_LOW));
            startForeground(1, new Notification.Builder(this, "d")
                    .setSmallIcon(android.R.drawable.ic_menu_view)
                    .setContentTitle("Draft Helper aktif").build());
            wm = getSystemService(WindowManager.class);
            web = new WebView(this);
            web.getSettings().setJavaScriptEnabled(true);
            web.loadUrl("file:///android_asset/index.html");

            tombol = new Button(this);
            tombol.setText("⚔");
            tombol.setTextSize(22);
            android.graphics.drawable.GradientDrawable bulat = new android.graphics.drawable.GradientDrawable();
            bulat.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            bulat.setColor(0xEE1B1140);
            bulat.setStroke(6, 0xFFFFC233);
            tombol.setBackground(bulat);
            tombol.setTextColor(0xFFFFD35A);
            WindowManager.LayoutParams p = params(150, 150);
            float[] s = new float[4];
            tombol.setOnTouchListener((v, e) -> {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    s[0] = e.getRawX(); s[1] = e.getRawY(); s[2] = p.x; s[3] = p.y;
                } else {
                    float dx = e.getRawX() - s[0], dy = e.getRawY() - s[1];
                    if (Math.hypot(dx, dy) > 20) {
                        p.x = (int) (s[2] + dx); p.y = (int) (s[3] + dy);
                        wm.updateViewLayout(tombol, p);
                    } else if (e.getAction() == MotionEvent.ACTION_UP) {
                        if (e.getEventTime() - e.getDownTime() > 800) stopSelf();
                        else geser();
                    }
                }
                return true;
            });
            wm.addView(tombol, p);
        }

        private WindowManager.LayoutParams params(int w, int h) {
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
            p.gravity = Gravity.TOP | Gravity.START;
            return p;
        }

        private void geser() {
            if (buka) wm.removeView(web);
            else {
                int lebar = getResources().getDisplayMetrics().widthPixels;
                WindowManager.LayoutParams p = params((int) (lebar * 0.65), -1);
                p.gravity = Gravity.END;
                wm.addView(web, p);
            }
            buka = !buka;
        }

        @Override public void onDestroy() {
            if (buka) wm.removeView(web);
            wm.removeView(tombol);
            web.destroy();
        }
    }
}
