package br.com.psoa.smbox.model;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Maps {@link ContentFormat} to its name. Used instead of {@code @Enumerated(STRING)} because
 * Hibernate may emit a CHECK constraint for enums, and SQLite cannot alter one later.
 */
@Converter
public class ContentFormatConverter implements AttributeConverter<ContentFormat, String> {

    private static final Logger log = LoggerFactory.getLogger(ContentFormatConverter.class);

    @Override
    public String convertToDatabaseColumn(ContentFormat format) {
        return format == null ? null : format.name();
    }

    @Override
    public ContentFormat convertToEntityAttribute(String value) {
        if (value == null) {
            return null;
        }
        try {
            return ContentFormat.valueOf(value);
        } catch (IllegalArgumentException e) {
            log.warn("Unknown post_content_format '{}'; treating it as PLAIN", value);
            return ContentFormat.PLAIN;
        }
    }
}
