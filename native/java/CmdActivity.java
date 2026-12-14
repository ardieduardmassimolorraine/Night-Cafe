package com.nightcafe.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

public class CmdActivity extends Activity {
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    String cmd = getIntent().getStringExtra("cmd");
    if (cmd != null) {
      if (NightCafePlugin.inst != null) NightCafePlugin.dispatch(cmd);
      else {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("nightcafe://cmd?c=" + Uri.encode(cmd)));
        i.setClass(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(i);
      }
    }
    finish();
    overridePendingTransition(0, 0);
  }
}
