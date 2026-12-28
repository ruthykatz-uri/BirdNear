package com.yourname.birdnear.data.local;

import androidx.annotation.Nullable;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Made-up sightings that fill the list until real ones can be saved in week 2. The birds, their
 * names and their eBird codes are real. Every id starts with "sample-", so the made-up rows are easy
 * to find and delete later.
 */
final class SampleData {

    /** A private constructor, because this class is only a group of methods and is never created. */
    private SampleData() {
    }

    static void insertInto(AppDatabase database) {
        // A transaction saves both lists together or not at all, so the screen never shows a
        // sighting whose bird name is still missing.
        database.runInTransaction(() -> {
            database.speciesDao().insertAll(species());
            database.sightingDao().insertAll(sightings(System.currentTimeMillis()));
        });
    }

    private static List<SpeciesEntity> species() {
        return List.of(
                bird("hoopoe", "Upupa epops", "Eurasian Hoopoe", "דוכיפת"),
                bird("whsbul1", "Pycnonotus xanthopygos", "White-spectacled Bulbul", "בולבול ממושקף"),
                bird("palsun2", "Cinnyris osea", "Palestine Sunbird", "צופית בוהקת"),
                bird("whtkin2", "Halcyon smyrnensis", "White-throated Kingfisher", "שלדג לבן-חזה"),
                bird("spwlap1", "Vanellus spinosus", "Spur-winged Lapwing", "סיקסק"),
                bird("rorpar", "Psittacula krameri", "Rose-ringed Parakeet", "דררה"),
                bird("eurrob1", "Erithacus rubecula", "European Robin", "אדום חזה"),
                bird("comcra", "Grus grus", "Common Crane", "עגור אפור"),
                bird("eurkes", "Falco tinnunculus", "Eurasian Kestrel", "בז מצוי"));
    }

    private static List<SightingEntity> sightings(long now) {
        return List.of(
                sighting("sample-1", "whsbul1", "Pycnonotus xanthopygos",
                        now - TimeUnit.MINUTES.toMillis(25), SightingSource.SOUND, 0.94f, 32.098, 34.809),
                sighting("sample-2", "hoopoe", "Upupa epops",
                        now - TimeUnit.HOURS.toMillis(3), SightingSource.PHOTO, 0.97f, 32.103, 34.817),
                sighting("sample-3", "rorpar", "Psittacula krameri",
                        now - TimeUnit.HOURS.toMillis(4), SightingSource.SOUND, 0.88f, 32.101, 34.811),
                sighting("sample-4", "palsun2", "Cinnyris osea",
                        now - TimeUnit.HOURS.toMillis(27), SightingSource.SOUND, 0.71f, 31.782, 35.206),
                sighting("sample-5", "eurrob1", "Erithacus rubecula",
                        now - TimeUnit.HOURS.toMillis(28), SightingSource.SOUND, 0.63f, 31.781, 35.207),
                sighting("sample-6", "comcra", "Grus grus",
                        now - TimeUnit.DAYS.toMillis(5), SightingSource.MANUAL, 1f, 33.104, 35.609),
                sighting("sample-7", "whtkin2", "Halcyon smyrnensis",
                        now - TimeUnit.DAYS.toMillis(5) - TimeUnit.HOURS.toMillis(2),
                        SightingSource.PHOTO, 0.91f, 33.101, 35.605),
                sighting("sample-8", "hoopoe", "Upupa epops",
                        now - TimeUnit.DAYS.toMillis(12), SightingSource.SOUND, 0.82f, 32.794, 34.989),
                // No place: this is how a sighting looks when location is not allowed.
                sighting("sample-9", "spwlap1", "Vanellus spinosus",
                        now - TimeUnit.DAYS.toMillis(19), SightingSource.SOUND, 0.9f, null, null),
                sighting("sample-10", "eurkes", "Falco tinnunculus",
                        now - TimeUnit.DAYS.toMillis(33), SightingSource.PHOTO, 0.58f, 31.252, 34.791));
    }

    private static SpeciesEntity bird(
            String code, String scientificName, String nameEn, String nameHe) {
        SpeciesEntity species = new SpeciesEntity();
        species.speciesCode = code;
        species.scientificName = scientificName;
        species.nameEn = nameEn;
        species.nameHe = nameHe;
        return species;
    }

    private static SightingEntity sighting(
            String id, String speciesCode, String scientificName, long timestamp,
            SightingSource source, float confidence, @Nullable Double lat, @Nullable Double lng) {
        SightingEntity sighting = new SightingEntity();
        sighting.id = id;
        sighting.speciesCode = speciesCode;
        sighting.scientificName = scientificName;
        sighting.timestamp = timestamp;
        sighting.source = source;
        sighting.confidence = confidence;
        sighting.lat = lat;
        sighting.lng = lng;
        return sighting;
    }
}
