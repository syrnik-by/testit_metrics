package ru.psb.testit.metrics.models;

import java.util.prefs.Preferences;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class UserPreferences {

    @Getter
    private Preferences userPrefs;

    public UserPreferences(String rootName) {
        userPrefs = Preferences.userRoot().node(rootName);
    }

    public String getUserPreference(String prefName, String def) {
        return userPrefs.get(prefName, def);
    }
}
