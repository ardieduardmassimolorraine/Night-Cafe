package com.nightcafe.app;

import android.Manifest;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import androidx.core.content.ContextCompat;
import com.getcapacitor.*;
import com.getcapacitor.annotation.*;

@CapacitorPlugin(name = "NightCafe", permissions = { @Permission(strings = { Manifest.permission.POST_NOTIFICATIONS }, alias = "notifications") })
public class NightCafePlugin extends Plugin {
  static NightCafePlugin inst;
  static String pending;

  @Override public void load() { inst = this; }

  static void dispatch(String cmd) {
    if (inst != null) {
      JSObject o = new JSObject(); o.put("cmd", cmd);
      inst.notifyListeners("control", o, true);
    } else pending = cmd;
  }

  @PluginMethod public void getPending(PluginCall c) {
    JSObject o = new JSObject(); o.put("cmd", pending == null ? "" : pending); pending = null; c.resolve(o);
  }

  void svc(String title, boolean playing) {
    Intent i = new Intent(getContext(), PlayService.class).putExtra("title", title).putExtra("playing", playing);
    try { ContextCompat.startForegroundService(getContext(), i); } catch (Exception e) { }
  }

  void save(PluginCall c) {
    SharedPreferences.Editor e = getContext().getSharedPreferences("nc", Context.MODE_PRIVATE).edit();
    if (c.hasOption("title")) e.putString("title", c.getString("title", "Night Café"));
    if (c.hasOption("playing")) e.putBoolean("playing", c.getBoolean("playing", false));
    if (c.hasOption("favs")) { try { e.putString("favs", c.getArray("favs").toString()); } catch (Exception x) { } }
    e.apply();
    WidgetUtil.refresh(getContext());
  }

  @PluginMethod public void start(PluginCall c) { save(c); svc(c.getString("title", "Night Café"), true); c.resolve(); }
  @PluginMethod public void update(PluginCall c) {
    save(c);
    svc(c.getString("title", "Night Café"), c.getBoolean("playing", false));
    c.resolve();
  }
  @PluginMethod public void stop(PluginCall c) {
    getContext().stopService(new Intent(getContext(), PlayService.class));
    save(c); c.resolve();
  }

  static PluginCall battCall;
  @Override protected void handleOnDestroy() { if (inst == this) inst = null; }
  private boolean has(String p) { return ContextCompat.checkSelfPermission(getContext(), p) == android.content.pm.PackageManager.PERMISSION_GRANTED; }
  @PluginMethod public void requestAll(PluginCall c) {
    java.util.ArrayList<String> need = new java.util.ArrayList<>();
    if (Build.VERSION.SDK_INT >= 33) {
      if (!has(Manifest.permission.POST_NOTIFICATIONS)) need.add(Manifest.permission.POST_NOTIFICATIONS);
      if (!has("android.permission.READ_MEDIA_AUDIO")) need.add("android.permission.READ_MEDIA_AUDIO");
    } else if (!has(Manifest.permission.READ_EXTERNAL_STORAGE)) need.add(Manifest.permission.READ_EXTERNAL_STORAGE);
    if (need.isEmpty() || getActivity() == null) { battery(c); return; }
    battCall = c;
    androidx.core.app.ActivityCompat.requestPermissions(getActivity(), need.toArray(new String[0]), 7701);
  }
  void afterPerms() { if (battCall != null) { PluginCall c = battCall; battCall = null; battery(c); } }
  private void battery(PluginCall c) {
    try {
      Context x = getContext();
      PowerManager pm = (PowerManager) x.getSystemService(Context.POWER_SERVICE);
      if (!pm.isIgnoringBatteryOptimizations(x.getPackageName())) {
        Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + x.getPackageName()));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        x.startActivity(i);
      }
    } catch (Exception e) { }
    c.resolve();
  }
}
