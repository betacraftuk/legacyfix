package uk.betacraft.legacyfix.patch.impl.misc;

import javassist.CtClass;
import javassist.CtMethod;
import javassist.bytecode.*;
import javassist.compiler.Javac;
import uk.betacraft.legacyfix.Logger;
import uk.betacraft.legacyfix.patch.api.Patch;
import uk.betacraft.legacyfix.patch.api.PatchPool;
import uk.betacraft.legacyfix.patch.api.Transformer;

public class GuiScalePatch extends Patch {
    private static final String SCALE_AUTO_KEY = "options.guiScale.auto";

    public GuiScalePatch() {
        super("gui-scale", "Fixes video settings crashing when guiScale is out of bounds (b1.5 - 12w08a)", true);
    }

    @Override
    public void apply(PatchPool patchPool) throws Exception {
        patchPool.addTransformer(new Transformer() {
            private boolean applied = false;

            public byte[] transform(String name, byte[] bytecode) throws Exception {
                if (this.applied || name.startsWith("org.lwjgl") || !mentions(bytecode, SCALE_AUTO_KEY)) {
                    return null;
                }

                CtClass ctClass = ctFromBytes(name, bytecode);
                try {
                    String labelsFieldName = findLabelsField(ctClass);
                    if (labelsFieldName == null) {
                        return null;
                    }

                    if (!patchLabelLookups(ctClass, labelsFieldName)) {
                        return null;
                    }

                    this.applied = true;
                    return ctClass.toBytecode();
                } catch (Throwable t) {
                    Logger.error(GuiScalePatch.this, t);
                    return null;
                } finally {
                    ctClass.detach();
                }
            }
        });
    }

    private String findLabelsField(CtClass ctClass) throws BadBytecode {
        MethodInfo clinit = ctClass.getClassFile().getStaticInitializer();
        if (clinit == null || clinit.getCodeAttribute() == null) {
            return null;
        }

        ConstPool cp = clinit.getConstPool();
        CodeIterator it = clinit.getCodeAttribute().iterator();
        boolean seenKey = false;

        while (it.hasNext()) {
            int pos = it.next();
            int opcode = it.byteAt(pos);

            if (opcode == Opcode.LDC || opcode == Opcode.LDC_W) {
                int index = opcode == Opcode.LDC
                    ? it.byteAt(pos + 1)
                    : it.u16bitAt(pos + 1);
                if (isString(cp, index) && SCALE_AUTO_KEY.equals(cp.getStringInfo(index))) {
                    seenKey = true;
                }
            } else if (seenKey && opcode == Opcode.PUTSTATIC) {
                int index = it.u16bitAt(pos + 1);
                if ("[Ljava/lang/String;".equals(cp.getFieldrefType(index))) {
                    return cp.getFieldrefName(index);
                }
            }
        }

        return null;
    }

    private boolean patchLabelLookups(CtClass ctClass, String labelsFieldName) throws Exception {
        String className = ctClass.getName();
        boolean patched = false;

        for (CtMethod method : ctClass.getDeclaredMethods()) {
            MethodInfo mi = method.getMethodInfo();
            CodeAttribute ca = mi.getCodeAttribute();
            if (ca == null) {
                continue;
            }

            ConstPool cp = mi.getConstPool();
            CodeIterator it = ca.iterator();

            while (it.hasNext()) {
                int pos = it.next();
                if (it.byteAt(pos) != Opcode.GETSTATIC || !it.hasNext()) {
                    continue;
                }

                int fieldIndex = it.u16bitAt(pos + 1);
                if (!className.equals(cp.getFieldrefClassName(fieldIndex))
                    || !labelsFieldName.equals(cp.getFieldrefName(fieldIndex))
                ) {
                    continue;
                }

                pos = it.next();
                if (it.byteAt(pos) != Opcode.ALOAD_0 || !it.hasNext()) {
                    continue;
                }

                pos = it.next();
                if (it.byteAt(pos) != Opcode.GETFIELD || !it.hasNext()) {
                    continue;
                }

                if (!"I".equals(cp.getFieldrefType(it.u16bitAt(pos + 1)))) {
                    continue;
                }

                int aaloadPos = it.next();
                if (it.byteAt(aaloadPos) != Opcode.AALOAD) {
                    continue;
                }

                it.writeByte(Opcode.NOP, aaloadPos);
                it.insert(aaloadPos, buildScaleKeyCall(ctClass, ca));
                ca.computeMaxStack();

                patched = true;
                Logger.debug(this.getId(), "Patched guiScale label lookup in " + className + "." + mi.getName() + mi.getDescriptor());
            }
        }

        return patched;
    }

    private static byte[] buildScaleKeyCall(CtClass ctClass, CodeAttribute ca) throws Exception {
        Bytecode code = new Bytecode(ca.getConstPool(), 0, ca.getMaxLocals());
        Javac javac = new Javac(code, ctClass);
        int keysVar = javac.recordVariable(ctClass.getClassPool().get("java.lang.String[]"), "keys");
        int indexVar = javac.recordVariable(CtClass.intType, "index");

        code.addIstore(indexVar);
        code.addAstore(keysVar);

        javac.compileExpr("(java.lang.String) " + invokeStatic(
            GuiScalePatch.class.getName(),
            "getScaleKey",
            new String[] { "java.lang.Class.forName(\"[Ljava.lang.String;\")", "java.lang.Integer.TYPE" },
            new String[] { "keys", "new java.lang.Integer(index)" }
        ));

        ca.setMaxLocals(code.getMaxLocals());
        return code.get();
    }

    @SuppressWarnings("unused")
    public static String getScaleKey(String[] keys, int index) {
        if (index >= 0 && index < keys.length) {
            return keys[index];
        }

        return String.valueOf(index);
    }
}
