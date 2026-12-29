package id.baca.draft;

import android.app.*;
import android.content.Intent;
import android.content.Context;
import android.graphics.Bitmap;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.util.DisplayMetrics;
import android.webkit.JavascriptInterface;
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
            MediaProjectionManager m = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            startActivityForResult(m.createScreenCaptureIntent(), 1);
        });
        setContentView(mulai);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (res != RESULT_OK) return;
        startForegroundService(new Intent(this, Svc.class).putExtra("res", res).putExtra("data", data));
        moveTaskToBack(true);
    }

    public static class Svc extends Service {
        private WindowManager wm;
        private Button tombol;
        private WebView web;
        private boolean buka;
        private MediaProjection mp;
        private VirtualDisplay vd;
        private final Handler h = new Handler(Looper.getMainLooper());

        @Override public int onStartCommand(Intent i, int flags, int id) {
            if (i == null || mp != null) return START_NOT_STICKY;
            mp = getSystemService(MediaProjectionManager.class)
                    .getMediaProjection(i.getIntExtra("res", 0), i.getParcelableExtra("data"));
            mp.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { stopSelf(); }
            }, h);
            DisplayMetrics d = ukuran();
            vd = mp.createVirtualDisplay("draft", d.widthPixels, d.heightPixels, d.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, null, null, h);
            return START_NOT_STICKY;
        }

        private DisplayMetrics ukuran() {
            DisplayMetrics d = new DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(d);
            return d;
        }

        @JavascriptInterface public void scan() {
            h.post(() -> {
                if (buka) geser();
                tombol.setVisibility(View.INVISIBLE);
                h.postDelayed(this::ambil, 350);
            });
        }

        private void ambil() {
            DisplayMetrics d = ukuran();
            int w = d.widthPixels, t = d.heightPixels;
            ImageReader r = ImageReader.newInstance(w, t, PixelFormat.RGBA_8888, 2);
            r.setOnImageAvailableListener(x -> {
                x.setOnImageAvailableListener(null, null);
                Image img = x.acquireLatestImage();
                Image.Plane pl = img.getPlanes()[0];
                Bitmap bm = Bitmap.createBitmap(pl.getRowStride() / pl.getPixelStride(), t, Bitmap.Config.ARGB_8888);
                bm.copyPixelsFromBuffer(pl.getBuffer());
                img.close();
                vd.setSurface(null);
                x.close();
                StringBuilder js = new StringBuilder("hasilScan([");
                for (int n = 0; n < 20; n++) {
                    // 0-4 pick musuh (kanan), 5-9 tim kita (kiri), diukur dari layar 1600x720
                    // 10-19: ikon ban di baris atas (kiri lalu kanan)
                    int cx = n < 15 ? 90 + 73 * (n - 10) : 1217 + 73 * (n - 15);
                    Bitmap k = n >= 10 ? Bitmap.createBitmap(bm, w * (cx - 16) / 1600, t * 10 / 720,
                            w * 32 / 1600, t * 32 / 720) : Bitmap.createBitmap(bm, w * (n < 5 ? 1440 : 90) / 1600, t * (89 + 115 * (n % 5)) / 720,
                            w * (n < 5 ? 110 : 82) / 1600, t * 85 / 720);
                    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
                    Bitmap.createScaledBitmap(k, 66, 51, true).compress(Bitmap.CompressFormat.PNG, 100, o);
                    js.append("'data:image/png;base64,")
                      .append(android.util.Base64.encodeToString(o.toByteArray(), android.util.Base64.NO_WRAP))
                      .append("',");
                }
                tombol.setVisibility(View.VISIBLE);
                geser();
                web.evaluateJavascript(js.append("])").toString(), null);
            }, h);
            vd.resize(w, t, d.densityDpi);
            vd.setSurface(r.getSurface());
        }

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
            web.getSettings().setDomStorageEnabled(true);
            web.addJavascriptInterface(this, "Android");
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
            if (vd != null) vd.release();
            if (mp != null) mp.stop();
            wm.removeView(tombol);
            web.destroy();
        }
    }
}
