package com.aprey.jira.plugin.openpoker.api;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.Assert.*;

public class PokerFormSecurityTest {
    @Test
    public void everyPokerPostFormContainsAnXsrfToken() throws IOException {
        String template;
        try (var input = getClass().getResourceAsStream("/templates/planning-poker.vm")) {
            assertNotNull(input);
            template = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        Matcher forms = Pattern.compile("<form\\b[^>]*method=\"post\"[^>]*>(.*?)</form>",
                Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(template);
        int count = 0;
        while (forms.find()) {
            assertTrue(forms.group(1).contains("name=\"atl_token\""));
            count++;
        }
        assertEquals(3, count);
    }
}
