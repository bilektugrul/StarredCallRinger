package com.aliarslan.starredcallringer;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Person;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import java.util.ArrayList;

public class CallListenerService extends NotificationListenerService {

    static final String TAG = "StarredCallRinger";

    private static final String WHATSAPP = "com.whatsapp";
    private static final long TIMEOUT_MS = 90_000;
    private static final String PREF_CALL_KEY = "call_key";
    private static final String PREF_PREVIOUS_FILTER = "previous_filter";
    private static final String PREF_STARTED_AT = "started_at";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = () -> {
        Log.i(TAG, "Timeout reached");
        restore();
    };
    private NotificationManager notificationManager;
    private SharedPreferences prefs;

    @Override
    public void onCreate() {
        super.onCreate();
        notificationManager = getSystemService(NotificationManager.class);
        prefs = getSharedPreferences("state", MODE_PRIVATE);
    }

    @Override
    public void onListenerConnected() {
        String key = prefs.getString(PREF_CALL_KEY, null);
        if (key == null) {
            return;
        }
        long remaining = prefs.getLong(PREF_STARTED_AT, 0) + TIMEOUT_MS - SystemClock.elapsedRealtime();
        if (remaining <= 0 || !isRinging(key)) {
            restore();
        } else {
            handler.postDelayed(timeout, remaining);
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (!isWhatsAppCall(sbn)) {
            return;
        }
        Notification notification = sbn.getNotification();
        boolean incoming = isIncomingCall(notification);
        logNotification("Posted", sbn, incoming);

        String activeKey = prefs.getString(PREF_CALL_KEY, null);
        if (activeKey != null) {
            if (activeKey.equals(sbn.getKey()) && hasStoppedRinging(notification)) {
                Log.i(TAG, "Call is no longer ringing");
                restore();
            }
            return;
        }
        if (!incoming) {
            return;
        }
        int filter = notificationManager.getCurrentInterruptionFilter();
        if (filter != NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
            Log.i(TAG, "Interruption filter is " + filter + ", nothing to do");
            return;
        }
        if (!notificationManager.isNotificationPolicyAccessGranted()) {
            Log.w(TAG, "No Do Not Disturb access");
            return;
        }
        if (!StarredContacts.isCallerStarred(this, notification)) {
            Log.i(TAG, "Caller is not starred");
            return;
        }
        prefs.edit()
                .putString(PREF_CALL_KEY, sbn.getKey())
                .putInt(PREF_PREVIOUS_FILTER, filter)
                .putLong(PREF_STARTED_AT, SystemClock.elapsedRealtime())
                .commit();
        notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
        handler.postDelayed(timeout, TIMEOUT_MS);
        Log.i(TAG, "Starred caller, interruption filter set to all");
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (!isWhatsAppCall(sbn)) {
            return;
        }
        logNotification("Removed", sbn, isIncomingCall(sbn.getNotification()));
        if (sbn.getKey().equals(prefs.getString(PREF_CALL_KEY, null))) {
            restore();
        }
    }

    @Override
    public void onInterruptionFilterChanged(int interruptionFilter) {
        Log.i(TAG, "Interruption filter changed to " + interruptionFilter);
        if (interruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
                && prefs.getString(PREF_CALL_KEY, null) != null) {
            Log.i(TAG, "Do Not Disturb changed by someone else, not restoring");
            clear();
        }
    }

    private void restore() {
        if (prefs.getString(PREF_CALL_KEY, null) == null) {
            return;
        }
        int previous = prefs.getInt(PREF_PREVIOUS_FILTER, NotificationManager.INTERRUPTION_FILTER_PRIORITY);
        clear();
        if (notificationManager.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_ALL
                && notificationManager.isNotificationPolicyAccessGranted()) {
            notificationManager.setInterruptionFilter(previous);
            Log.i(TAG, "Interruption filter restored to " + previous);
        }
    }

    private void clear() {
        handler.removeCallbacks(timeout);
        prefs.edit().clear().commit();
    }

    private boolean isRinging(String key) {
        StatusBarNotification[] active = getActiveNotifications();
        if (active == null) {
            return false;
        }
        for (StatusBarNotification sbn : active) {
            if (sbn.getKey().equals(key)) {
                return !hasStoppedRinging(sbn.getNotification());
            }
        }
        return false;
    }

    private static boolean isWhatsAppCall(StatusBarNotification sbn) {
        return WHATSAPP.equals(sbn.getPackageName())
                && Notification.CATEGORY_CALL.equals(sbn.getNotification().category);
    }

    private static boolean isIncomingCall(Notification notification) {
        return callType(notification) == Notification.CallStyle.CALL_TYPE_INCOMING;
    }

    private static boolean hasStoppedRinging(Notification notification) {
        int callType = callType(notification);
        return callType != Notification.CallStyle.CALL_TYPE_UNKNOWN
                && callType != Notification.CallStyle.CALL_TYPE_INCOMING;
    }

    private static int callType(Notification notification) {
        return notification.extras.getInt(Notification.EXTRA_CALL_TYPE, Notification.CallStyle.CALL_TYPE_UNKNOWN);
    }

    private static void logNotification(String event, StatusBarNotification sbn, boolean incoming) {
        if (!Log.isLoggable(TAG, Log.DEBUG)) {
            return;
        }
        Notification notification = sbn.getNotification();
        StringBuilder sb = new StringBuilder();
        sb.append(event).append(" key=").append(sbn.getKey())
                .append(" channel=").append(notification.getChannelId())
                .append(" flags=0x").append(Integer.toHexString(notification.flags))
                .append(" fullScreen=").append(notification.fullScreenIntent != null)
                .append(" incoming=").append(incoming);
        if (notification.actions != null) {
            for (Notification.Action action : notification.actions) {
                sb.append("\n  action=").append(action.title);
            }
        }
        Bundle extras = notification.extras;
        for (String key : extras.keySet()) {
            Object value = extras.get(key);
            sb.append("\n  ").append(key).append('=').append(describe(value));
        }
        Log.d(TAG, sb.toString());
    }

    private static String describe(Object value) {
        if (value instanceof Person person) {
            return "Person{name=" + person.getName() + ", uri=" + person.getUri() + ", key=" + person.getKey()
                    + ", important=" + person.isImportant() + "}";
        }
        if (value instanceof ArrayList<?> list) {
            StringBuilder sb = new StringBuilder("[");
            for (Object item : list) {
                sb.append(describe(item)).append(", ");
            }
            return sb.append(']').toString();
        }
        if (value instanceof Object[] array) {
            StringBuilder sb = new StringBuilder("[");
            for (Object item : array) {
                sb.append(describe(item)).append(", ");
            }
            return sb.append(']').toString();
        }
        return String.valueOf(value);
    }
}
