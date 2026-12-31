package com.yourname.birdnear.data;

import android.content.Context;
import android.content.SharedPreferences;

/** The small settings of the app, saved on the phone. */
public class AppPreferences {

    private static final String FILE_NAME = "birdnear_settings";
    private static final String ONBOARDING_DONE = "onboarding_done";
    // A new name whenever the rules change, so that sharing stops until the user agrees again.
    private static final String SHARE = "share_sightings_terms";
    private static final String ALERTS = "alerts_on";
    private static final String RADIUS = "alert_radius_km";
    private static final String THRESHOLD = "confidence_percent";
    private static final String BLOCKED = "blocked_users";

    private final SharedPreferences preferences;

    public AppPreferences(Context context) {
        preferences = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE);
    }

    /** True once the user has gone through the welcome screens. */
    public boolean isOnboardingDone() {
        return preferences.getBoolean(ONBOARDING_DONE, false);
    }

    public void setOnboardingDone() {
        preferences.edit().putBoolean(ONBOARDING_DONE, true).apply();
    }

    /** True if new sightings are posted for everyone to see. Off until the user agrees to it. */
    public boolean isSharing() {
        return preferences.getBoolean(SHARE, false);
    }

    /** True after "I agree" or "Not now". From then on only the switch in the settings changes it. */
    public boolean wasAskedToShare() {
        return preferences.contains(SHARE);
    }

    public void setSharing(boolean on) {
        preferences.edit().putBoolean(SHARE, on).apply();
    }

    public boolean areAlertsOn() {
        return preferences.getBoolean(ALERTS, false);
    }

    public void setAlertsOn(boolean on) {
        preferences.edit().putBoolean(ALERTS, on).apply();
    }

    /** From 1 to 50 kilometres. */
    public int getAlertRadiusKm() {
        return preferences.getInt(RADIUS, 10);
    }

    public void setAlertRadiusKm(int km) {
        preferences.edit().putInt(RADIUS, km).apply();
    }

    /** How sure the app must be to stop listening, from 0.2 to 0.9. */
    public float getThreshold() {
        return preferences.getInt(THRESHOLD, 50) / 100f;
    }

    public void setThresholdPercent(int percent) {
        preferences.edit().putInt(THRESHOLD, percent).apply();
    }

    /** Where the app was last used, as {lat, lng}, or null. Kept for the alerts. */
    public double[] getLastPlace() {
        if (!preferences.contains("last_lat")) {
            return null;
        }
        return new double[] {preferences.getFloat("last_lat", 0), preferences.getFloat("last_lng", 0)};
    }

    public void setLastPlace(double lat, double lng) {
        preferences.edit().putFloat("last_lat", (float) lat).putFloat("last_lng", (float) lng)
                .putLong("last_place_time", System.currentTimeMillis()).apply();
    }

    /**
     * The last place only if it is from the last half hour, otherwise null. The user may have walked
     * away since, and a sighting must not be shared at a place where nobody saw it.
     */
    public double[] getFreshPlace() {
        long age = System.currentTimeMillis() - preferences.getLong("last_place_time", 0);
        return age >= 0 && age < 30L * 60 * 1000 ? getLastPlace() : null;
    }

    /** True once the user has read how to play safely. */
    public boolean wasSafetyShown() {
        return preferences.getBoolean("safety_shown", false);
    }

    public void setSafetyShown() {
        preferences.edit().putBoolean("safety_shown", true).apply();
    }

    /** When the shared sightings were last checked for alerts, or 0. */
    public long getLastAlertCheck() {
        return preferences.getLong("last_alert_check", 0);
    }

    public void setLastAlertCheck(long time) {
        preferences.edit().putLong("last_alert_check", time).apply();
    }

    /** When the sightings of a whole day were last checked for alerts, or 0. */
    public long getLastFullCheck() {
        return preferences.getLong("last_full_check", 0);
    }

    public void setLastFullCheck(long time) {
        preferences.edit().putLong("last_full_check", time).apply();
    }

    /** The ids of posts this user reported. They are not shown to this user again. */
    public java.util.Set<String> getReportedPosts() {
        return new java.util.HashSet<>(
                preferences.getStringSet("reported_posts", java.util.Set.of()));
    }

    public void addReportedPost(String sightingId) {
        java.util.Set<String> reported = getReportedPosts();
        reported.add(sightingId);
        preferences.edit().putStringSet("reported_posts", reported).apply();
    }

    /** When eBird was last asked, or 0. */
    public long getLastEbirdCheck() {
        return preferences.getLong("last_ebird_check", 0);
    }

    public void setLastEbirdCheck(long time) {
        preferences.edit().putLong("last_ebird_check", time).apply();
    }

    /** Always-on listening works between these two hours. Equal hours mean all day. */
    public int getListenFromHour() {
        return preferences.getInt("listen_from", 0);
    }

    public int getListenToHour() {
        return preferences.getInt("listen_to", 0);
    }

    public void setListenHours(int from, int to) {
        preferences.edit().putInt("listen_from", from).putInt("listen_to", to).apply();
    }

    /** The ids of users whose posts this user does not want to see. */
    public java.util.Set<String> getBlockedUsers() {
        return new java.util.HashSet<>(preferences.getStringSet(BLOCKED, java.util.Set.of()));
    }

    public void block(String userId) {
        java.util.Set<String> blocked = getBlockedUsers();
        blocked.add(userId);
        preferences.edit().putStringSet(BLOCKED, blocked).apply();
    }

    public void unblockAll() {
        preferences.edit().remove(BLOCKED).apply();
    }
}
