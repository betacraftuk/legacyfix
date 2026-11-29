package uk.betacraft.legacyfix.patch.impl.lwjgl;

import javassist.CtClass;
import uk.betacraft.legacyfix.patch.api.CtTransformer;
import uk.betacraft.legacyfix.patch.api.Patch;
import uk.betacraft.legacyfix.patch.api.PatchPool;
import uk.betacraft.legacyfix.util.OSUtils;

public class MacKeyboardPatch extends Patch {
    public MacKeyboardPatch() {
        super("mac-keyboard", "Fixes Backspace, arrow and function keys typing characters on macOS", true);
    }

    @Override
    public void apply(PatchPool patchPool) throws Exception {
        patchPool.addCtTransformer("org.lwjgl.input.Keyboard", new CtTransformer() {
            public void transform(CtClass ctClass) throws Exception {
                // Without an AWT parent, LWJGL reports the characters macOS assigns to keys as they are:
                // DEL (127) for Backspace, where AWT and other platforms give '\b' (8), and a private use
                // character (0xF700 - 0xF8FF) for arrow and function keys, where they give none.
                // Text fields type either, as they accept any character above 32.
                ctClass.getDeclaredMethod("getEventCharacter").insertAfter("" +
                    "if ($_ == (char) 127) {" +
                    "    $_ = (char) 8;" +
                    "} else if ($_ >= (char) 0xF700 && $_ <= (char) 0xF8FF) {" +
                    "    $_ = (char) 0;" +
                    "}"
                );
            }
        });
    }

    @Override
    public boolean shouldApply(PatchPool patchPool) {
        return super.shouldApply(patchPool) && OSUtils.getOS() == OSUtils.OS.MACOS;
    }
}
