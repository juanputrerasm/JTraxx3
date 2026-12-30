package com.mtm2.jtraxx.ui.dialog;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class HelpWindowTest {
    @Test
    void everyPageAndLinkExists() throws IOException {
        assertTrue(HelpWindow.pages().size() > 10);
        for (HelpWindow.Page page : HelpWindow.pages()) {
            byte[] file = HelpWindow.resource(page.name() + ".html").openStream().readAllBytes();
            Matcher link = Pattern.compile("(?:href|src)=\"([^\"]*)\"").matcher(new String(file, StandardCharsets.UTF_8));
            while (link.find()) {
                assertNotNull(HelpWindow.resource(link.group(1)), page.name() + " needs " + link.group(1));
            }
        }
    }
}
