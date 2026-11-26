package br.com.psoa.smbox;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every UI string exists in English and Portuguese: both message files have the same keys. */
class MessagesParityTest {

    @Test
    void englishAndPortugueseHaveTheSameKeys() throws IOException {
        Set<String> english = keys("/messages.properties");
        Set<String> portuguese = keys("/messages_pt.properties");

        Set<String> missingInPortuguese = new TreeSet<>(english);
        missingInPortuguese.removeAll(portuguese);
        Set<String> missingInEnglish = new TreeSet<>(portuguese);
        missingInEnglish.removeAll(english);

        assertEquals(Set.of(), missingInPortuguese, "keys missing in messages_pt.properties");
        assertEquals(Set.of(), missingInEnglish, "keys missing in messages.properties");
    }

    @Test
    void noValueIsBlank() throws IOException {
        for (String file : new String[] {"/messages.properties", "/messages_pt.properties"}) {
            Properties properties = load(file);
            for (String key : properties.stringPropertyNames()) {
                assertTrue(!properties.getProperty(key).isBlank(), file + ": " + key + " is blank");
            }
        }
    }

    private static Set<String> keys(String file) throws IOException {
        return new TreeSet<>(load(file).stringPropertyNames());
    }

    private static Properties load(String file) throws IOException {
        Properties properties = new Properties();
        try (InputStream in = MessagesParityTest.class.getResourceAsStream(file)) {
            properties.load(in);
        }
        return properties;
    }
}
