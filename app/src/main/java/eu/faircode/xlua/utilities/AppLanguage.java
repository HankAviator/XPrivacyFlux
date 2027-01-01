package eu.faircode.xlua.utilities;

import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

/** Keeps the manager in English without changing Android's system locale. */
public final class AppLanguage {
    private AppLanguage() { }

    public static Context wrap(Context base) {
        if (base == null)
            return null;
        Locale locale = Locale.ENGLISH;
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(locale);
        configuration.setLayoutDirection(locale);
        return base.createConfigurationContext(configuration);
    }
}
