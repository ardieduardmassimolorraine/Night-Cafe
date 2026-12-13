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
    ContextCompat.startForegroundService(getContext(), i);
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
    if (c.getBoolean("playing", false)) svc(c.getString("title", "Night Café"), true);
    c.resolve();
  }
  @PluginMethod public void stop(PluginCall c) {
    getContext().stopService(new Intent(getContext(), PlayService.class));
    save(c); c.resolve();
  }

  @PluginMethod public void requestAll(PluginCall c) {
    if (Build.VERSION.SDK_INT >= 33 && getPermissionState("notifications") != PermissionState.GRANTED)
      requestPermissionForAlias("notifications", c, "permDone");
    else battery(c);
  }
  @PermissionCallback private void permDone(PluginCall c) { battery(c); }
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
