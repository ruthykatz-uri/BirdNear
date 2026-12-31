package com.yourname.birdnear.data.local;

/** One species of the life list. The names match the columns of the query that fills it. */
public class LifeListEntry {
    public String speciesCode;
    public String scientificName;
    public String nameEn;
    public String nameHe;
    /** When it was found for the first time, in milliseconds since 1970. */
    public long firstSeen;
    /** How many times it was saved. */
    public int times;
    /** The id of the user's newest sighting with a photo, or null. */
    public String photoId;
    /** The picture from Wikipedia, or null as long as the bird's page was never opened. */
    public String imageUrl;

    public String getName(String language) {
        if (language.equals("he") && nameHe != null) {
            return nameHe;
        }
        return nameEn != null ? nameEn : scientificName;
    }
}
