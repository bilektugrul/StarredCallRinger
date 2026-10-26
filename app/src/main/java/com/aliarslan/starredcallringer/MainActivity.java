package com.aliarslan.starredcallringer;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

public class MainActivity extends Activity {

    private TextView notificationAccessStatus;
    private TextView dndAccessStatus;
    private TextView contactsPermissionStatus;
    private Button notificationAccessButton;
    private Button dndAccessButton;
    private Button contactsPermissionButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        notificationAccessStatus = findViewById(R.id.notification_access_status);
        dndAccessStatus = findViewById(R.id.dnd_access_status);
        contactsPermissionStatus = findViewById(R.id.contacts_permission_status);
        notificationAccessButton = findViewById(R.id.notification_access_button);
        dndAccessButton = findViewById(R.id.dnd_access_button);
        contactsPermissionButton = findViewById(R.id.contacts_permission_button);

        notificationAccessButton.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS);
            intent.putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listenerComponent().flattenToString());
            startSettings(intent, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        });
        dndAccessButton.setOnClickListener(v ->
                startSettings(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS), null));
        contactsPermissionButton.setOnClickListener(v ->
                requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, 0));
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        updateStatus();
    }

    private void updateStatus() {
        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        show(notificationAccessStatus, notificationAccessButton, R.string.notification_access,
                notificationManager.isNotificationListenerAccessGranted(listenerComponent()));
        show(dndAccessStatus, dndAccessButton, R.string.dnd_access,
                notificationManager.isNotificationPolicyAccessGranted());
        show(contactsPermissionStatus, contactsPermissionButton, R.string.contacts_permission,
                checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED);
    }

    private void show(TextView status, Button button, int label, boolean granted) {
        status.setText(getString(R.string.status, getString(label), getString(granted ? R.string.granted : R.string.not_granted)));
        button.setVisibility(granted ? View.GONE : View.VISIBLE);
    }

    private ComponentName listenerComponent() {
        return new ComponentName(this, CallListenerService.class);
    }

    private void startSettings(Intent intent, Intent fallback) {
        try {
            startActivity(intent);
        } catch (Exception e) {
            if (fallback != null) {
                startActivity(fallback);
            }
        }
    }
}
