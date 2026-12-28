package com.yourname.birdnear.data.remote;

/**
 * A sighting that everyone can see, as it is stored in Firestore. Firestore fills the fields by their
 * names, and it needs the empty constructor that Java gives every class without one.
 */
public class SharedSighting {
    /** The id of the document. It is not a field inside it. */
    @com.google.firebase.firestore.Exclude
    public String id;

    public String speciesCode;
    public String scientificName;
    public String nameEn;
    public String nameHe;
    public double confidence;
    public String source;
    public long timestamp;
    /** Rounded, or null. */
    public Double lat;
    public Double lng;
    public String geohash;
    public String userId;
    public String userName;
    /** Paths in Firebase Storage, or null. */
    public String photoUrl;
    public String audioUrl;
    public long reportCount;
    public boolean hidden;

    public String name(String language) {
        if (language.equals("he") && nameHe != null && !nameHe.isEmpty()) {
            return nameHe;
        }
        return nameEn != null && !nameEn.isEmpty() ? nameEn : scientificName;
    }
}
