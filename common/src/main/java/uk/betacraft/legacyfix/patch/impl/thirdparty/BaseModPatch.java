package uk.betacraft.legacyfix.patch.impl.thirdparty;

import javassist.CtClass;
import javassist.bytecode.ClassFile;
import uk.betacraft.legacyfix.Logger;
import uk.betacraft.legacyfix.patch.api.CtTransformer;
import uk.betacraft.legacyfix.patch.api.Patch;
import uk.betacraft.legacyfix.patch.api.PatchPool;

public class BaseModPatch extends Patch {
    private static final String MOD_CLASS = "mod_LegacyFix";
    private static final String OBF_BASE_MOD = "BaseMod";
    private static final String MCP_BASE_MOD = "net.minecraft.src.BaseMod";

    public BaseModPatch() {
        super("base-mod", "Remaps mod_LegacyFix's BaseMod superclass in deobfuscated environments", true);
    }

    @Override
    public void apply(PatchPool patchPool) {
        patchPool.addCtTransformer(MOD_CLASS, new CtTransformer() {
            public void transform(CtClass ctClass) throws Exception {
                ClassFile classFile = ctClass.getClassFile2();
                int superClassId = classFile.getSuperclassId();
                if (superClassId != 0 && OBF_BASE_MOD.equals(classFile.getConstPool().getClassInfo(superClassId))) {
                    ctClass.replaceClassName(OBF_BASE_MOD, MCP_BASE_MOD);
                    Logger.debug("base-mod", "Remapped " + OBF_BASE_MOD + " to " + MCP_BASE_MOD + " in " + MOD_CLASS);
                }
            }
        });
    }

    @Override
    public boolean shouldApply(PatchPool patchPool) {
        return super.shouldApply(patchPool)
            && patchPool.getRawClass(OBF_BASE_MOD) == null
            && patchPool.getRawClass(MCP_BASE_MOD) != null;
    }
}
