package android.accessibilityservice;
import android.view.KeyEvent;
public abstract class AccessibilityService extends android.app.Service {
    public abstract void onAccessibilityEvent(android.view.accessibility.AccessibilityEvent e);
    public abstract void onInterrupt();
    protected void onServiceConnected() {}
    protected boolean onKeyEvent(KeyEvent e) { return false; }
    public final android.os.IBinder onBind(android.content.Intent i) { return null; }
    public final boolean dispatchGesture(GestureDescription g, GestureResultCallback c, android.os.Handler h) { return false; }
    public static abstract class GestureResultCallback {
        public void onCompleted(GestureDescription g) {}
        public void onCancelled(GestureDescription g) {}
    }
}
