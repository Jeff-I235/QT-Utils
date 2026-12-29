package com.qtutils.client.record;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Names a head's skin by the start of its texture's hash. No game code.
 */
final class SkinText {

    private static final Pattern TEXTURE = Pattern.compile("/texture/([0-9a-f]{12})");

    private SkinText() {
    }

    //From the value of the profile's textures property. "none" if there is no texture in it
    static String of(String textures) {
        try {
            Matcher found = TEXTURE.matcher(new String(Base64.getDecoder().decode(textures), StandardCharsets.UTF_8));
            return found.find() ? found.group(1) : "none";
        } catch (IllegalArgumentException e) {
            return "unreadable";
        }
    }
}
