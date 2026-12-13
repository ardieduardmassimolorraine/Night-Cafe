package com.nightcafe.app;

import android.content.*;
import android.net.Uri;

public class ControlReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context ctx, Intent in) {
    String cmd = in.getStringExtra("cmd");
    if (cmd == null) return;
    if (NightCafePlugin.inst != null) { NightCafePlugin.dispatch(cmd); return; }
    try {
      Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("nightcafe://cmd?c=" + Uri.encode(cmd)));
      i.setClass(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
      ctx.startActivity(i);
    } catch (Exception e) { }
  }
}
