package com.yourname.birdnear.ui;

import androidx.annotation.Nullable;

/** Finds the Wikimedia Commons page of a picture or sound, where its author and licence are. */
final class CommonsPage {

    private static final String FILES = "/wikipedia/commons/";

    private CommonsPage() {
    }

    /**
     * For ".../commons/thumb/1/12/Bird.jpg/640px-Bird.jpg" or ".../commons/1/12/Bird.ogg" this is
     * ".../wiki/File:Bird.jpg". Null if the file is not from Commons.
     */
    @Nullable
    static String of(String fileUrl) {
        int start = fileUrl.indexOf(FILES);
        if (start < 0) {
            return null;
        }
        int question = fileUrl.indexOf('?');
        String[] parts = fileUrl.substring(start + FILES.length(),
                question < 0 ? fileUrl.length() : question).split("/");
        // After "commons/" come two folders and the name, with "thumb" or "transcoded" before them.
        int name = parts[0].equals("thumb") || parts[0].equals("transcoded") ? 3 : 2;
        return parts.length > name ? "https://commons.wikimedia.org/wiki/File:" + parts[name] : null;
    }
}
