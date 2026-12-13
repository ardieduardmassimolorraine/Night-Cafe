package com.nightcafe.app;

import android.appwidget.*;
import android.content.Context;

public class MiniWidget extends AppWidgetProvider {
  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { WidgetUtil.refresh(c); }
}
