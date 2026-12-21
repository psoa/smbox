package br.com.psoa.smbox;

import java.util.Locale;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LocalizedDateFormatterTest {

    private final LocalizedDateFormatter formatter = new LocalizedDateFormatter();

    @Test
    void anInvalidDateIsReturnedAsStored() {
        assertEquals("soon", formatter.formatIsoDate("soon", Locale.ENGLISH));
        assertEquals("2024-13-45", formatter.formatIsoDate("2024-13-45", Locale.ENGLISH));
    }

    @Test
    void aValidDateIsLongAndLocalised() {
        assertEquals("March 15, 2024", formatter.formatIsoDate("2024-03-15", Locale.ENGLISH));
        assertEquals("", formatter.formatIsoDate(null, Locale.ENGLISH));
    }
}
