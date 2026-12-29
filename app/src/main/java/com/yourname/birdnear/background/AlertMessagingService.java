package com.yourname.birdnear.background;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.yourname.birdnear.R;
import com.yourname.birdnear.data.AlertBirds;
import com.yourname.birdnear.data.AppPreferences;
import com.yourname.birdnear.data.remote.UserProfile;

import java.util.Map;

/** Receives the push messages that the server sends when somebody sees a bird nearby. */
public class AlertMessagingService extends FirebaseMessagingService {

    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        Map<String, String> data = message.getData();
        String code = data.get("speciesCode");
        AppPreferences preferences = new AppPreferences(this);
        if (code == null || !preferences.areAlertsOn()
                || preferences.getBlockedUsers().contains(data.get("userId"))) {
            return;
        }
        String name = data.get("nameEn");
        String hebrew = data.get("nameHe");
        if (getString(R.string.language_code).equals("he") && hebrew != null && !hebrew.isEmpty()) {
            name = hebrew;
        }
        AlertBirds.record(this, code, name, number(data.get("lat")), number(data.get("lng")),
                System.currentTimeMillis());
        Alerts.birdNearby(this, code, name,
                getString(R.string.alert_text, preferences.getAlertRadiusKm()));
    }

    /** The place of the report. An older server does not send it. */
    private static Double number(String text) {
        try {
            return text == null ? null : Double.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Google sometimes gives the phone a new address for push messages. */
    @Override
    public void onNewToken(@NonNull String token) {
        UserProfile.publish(this);
    }
}
