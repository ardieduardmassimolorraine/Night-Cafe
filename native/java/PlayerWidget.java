package com.nightcafe.app;

import android.appwidget.*;
import android.content.Context;

public class PlayerWidget extends AppWidgetProvider {
  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { WidgetUtil.refresh(c); }
}
