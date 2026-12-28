package app.trofeo.icone;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

/** Ospita i widget delle altre app. La pressione lunga apre il menu della home, anche sopra un widget. */
final class Ospite extends AppWidgetHost {
    Ospite(Context c) { super(c, 1); }

    @Override protected AppWidgetHostView onCreateView(Context c, int id, AppWidgetProviderInfo info) {
        return new Vista(c);
    }

    static final class Vista extends AppWidgetHostView {
        private float x, y;
        private boolean lunga;
        private final Runnable scatta = () -> lunga = performLongClick();

        Vista(Context c) { super(c); }

        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lunga = false;
                    x = e.getX();
                    y = e.getY();
                    postDelayed(scatta, ViewConfiguration.getLongPressTimeout());
                    break;
                case MotionEvent.ACTION_MOVE:
                    float soglia = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                    if (Math.abs(e.getX() - x) > soglia || Math.abs(e.getY() - y) > soglia) removeCallbacks(scatta);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    removeCallbacks(scatta);
                    break;
                default:
            }
            return lunga;
        }

        @Override public void cancelLongPress() {
            super.cancelLongPress();
            removeCallbacks(scatta);
        }
    }
}
