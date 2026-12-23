package app.trofeo.calendario;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** Widget «Prossima sessione» (D&D) della schermata Home. */
public class SessionWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        CalWidgets.refreshAsync(context, goAsync(), true);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager mgr, int id, Bundle options) {
        CalWidgets.refreshAsync(context, goAsync(), false);
    }
}
