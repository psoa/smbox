package br.com.psoa.smbox.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ContentFormatConverterTest {

    private final ContentFormatConverter converter = new ContentFormatConverter();

    @Test
    void nullMapsToNullBothWays() {
        assertNull(converter.convertToDatabaseColumn(null));
        assertNull(converter.convertToEntityAttribute(null));
    }

    @ParameterizedTest
    @CsvSource({"PLAIN", "MARKDOWN"})
    void knownValuesRoundTrip(ContentFormat format) {
        String column = converter.convertToDatabaseColumn(format);
        assertEquals(format.name(), column);
        assertEquals(format, converter.convertToEntityAttribute(column));
    }

    @ParameterizedTest
    @CsvSource({"HTML", "markdown", "''", "' MARKDOWN'"})
    void unknownValuesMapToPlain(String column) {
        assertEquals(ContentFormat.PLAIN, converter.convertToEntityAttribute(column));
    }
}
