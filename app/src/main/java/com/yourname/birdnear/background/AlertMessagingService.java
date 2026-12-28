package com.yourname.birdnear.background;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.yourname.birdnear.R;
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
        if (code == null || !preferences.areAlertsOn()) {
            return;
        }
        String name = data.get("nameEn");
        String hebrew = data.get("nameHe");
        if (getString(R.string.language_code).equals("he") && hebrew != null && !hebrew.isEmpty()) {
            name = hebrew;
        }
        Alerts.birdNearby(this, code, name,
                getString(R.string.alert_text, preferences.getAlertRadiusKm()));
    }

    /** Google sometimes gives the phone a new address for push messages. */
    @Override
    public void onNewToken(@NonNull String token) {
        UserProfile.publish(this);
    }
}
