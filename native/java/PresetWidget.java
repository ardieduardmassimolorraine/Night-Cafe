package com.nightcafe.app;

import android.appwidget.*;
import android.content.Context;

public class PresetWidget extends AppWidgetProvider {
  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { WidgetUtil.refresh(c); }
}
