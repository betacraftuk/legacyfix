package uk.betacraft.legacyfix.proxy.handlers;

import uk.betacraft.legacyfix.Logger;

import java.io.ByteArrayInputStream;
import java.net.URL;
import java.util.*;
import java.util.regex.Pattern;

@SuppressWarnings("all")
public class SkinTextureHandler extends HandlerBase {
    private static List<Pattern> texturePatterns = new ArrayList<Pattern>();
    private static Map<String, byte[]> skinData = new HashMap<String, byte[]>();

    public SkinTextureHandler(URL u, Pattern patternUsed) {
        super(u, patternUsed);

        this.inputStream = new ByteArrayInputStream(skinData.get(this.getURLString()));
    }

    public static void addSkin(String skinUrl, byte[] data) {
        if (!skinData.containsKey(skinUrl)) {
            texturePatterns.add(Pattern.compile(skinUrl));
        }

        skinData.put(skinUrl, data);

        Logger.debug("Cached fixed skin: " + skinUrl);
    }

    public static List<Pattern> regexPatterns() {
        return texturePatterns;
    }
}
