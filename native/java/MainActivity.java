package com.nightcafe.app;

import android.content.Intent;
import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
  @Override public void onCreate(Bundle b) {
    registerPlugin(NightCafePlugin.class);
    super.onCreate(b);
    handle(getIntent());
  }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); handle(i); }
  void handle(Intent i) {
    if (i != null && i.getData() != null && "nightcafe".equals(i.getData().getScheme())) {
      String c = i.getData().getQueryParameter("c");
      if (c != null) NightCafePlugin.dispatch(c);
      i.setData(null);
    }
  }
  @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
    super.onRequestPermissionsResult(code, perms, res);
    if (code == 7701 && NightCafePlugin.inst != null) NightCafePlugin.inst.afterPerms();
  }
  @Override public void onPause() {
    super.onPause();
    try { getBridge().getWebView().resumeTimers(); } catch (Exception e) { }
  }
}
