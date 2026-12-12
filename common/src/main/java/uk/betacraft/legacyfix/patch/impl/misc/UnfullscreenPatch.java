package uk.betacraft.legacyfix.patch.impl.misc;

import javassist.CtClass;
import javassist.CtMethod;
import javassist.NotFoundException;
import javassist.bytecode.*;
import uk.betacraft.legacyfix.Agent;
import uk.betacraft.legacyfix.Logger;
import uk.betacraft.legacyfix.patch.GameClasses;
import uk.betacraft.legacyfix.patch.api.*;

public class UnfullscreenPatch extends Patch {
    public UnfullscreenPatch() {
        super("unfullscreen-patch", "Fixes un-fullscreening not returning to the original window dimensions in b1.6-1.5.2 and crashing in b1.0-b1.5_01", true, false);
    }

    public void apply(PatchPool patchPool) throws PatchException, NotFoundException, BadBytecode {
        String minecraftClassName = GameClasses.findMinecraftClass(patchPool);

        patchPool.addCtTransformer(minecraftClassName, new CtTransformer() {
            public void transform(CtClass ctClass) throws Exception {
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

                        if (it.byteAt(pos) != Opcode.INVOKESTATIC || !it.hasNext()) {
                            continue;
                        }

                        int desktopDisplayModeIndex = it.u16bitAt(pos + 1);
                        if (!"getDesktopDisplayMode".equals(cp.getMethodrefName(desktopDisplayModeIndex))) {
                            continue;
                        }

                        if (!"org.lwjgl.opengl.Display".equals(cp.getMethodrefClassName(desktopDisplayModeIndex))) {
                            continue;
                        }

                        if (!"()Lorg/lwjgl/opengl/DisplayMode;".equals(cp.getMethodrefType(desktopDisplayModeIndex))) {
                            continue;
                        }

                        pos = it.next();

                        if (it.byteAt(pos) != Opcode.INVOKESTATIC || !it.hasNext()) {
                            continue;
                        }

                        int setDisplayModeIndex = it.u16bitAt(pos + 1);
                        if (!"setDisplayMode".equals(cp.getMethodrefName(setDisplayModeIndex))) {
                            continue;
                        }

                        if (!"org.lwjgl.opengl.Display".equals(cp.getMethodrefClassName(setDisplayModeIndex))) {
                            continue;
                        }

                        if (!"(Lorg/lwjgl/opengl/DisplayMode;)V".equals(cp.getMethodrefType(setDisplayModeIndex))) {
                            continue;
                        }

                        pos = it.next();

                        if (it.byteAt(pos) != Opcode.ALOAD_0 || !it.hasNext()) {
                            continue;
                        }

                        int ifgtPos = -1;
                        int gotoPos = -1;
                        while (it.hasNext()) {
                            pos = it.next();

                            if (!it.hasNext()) {
                                break;
                            }

                            if (it.byteAt(pos) == Opcode.IFGT) {
                                ifgtPos = pos;
                            } else if (it.byteAt(pos) == Opcode.GOTO) {
                                gotoPos = pos;
                                break;
                            }
                        }

                        String widthName = null;
                        String heightName = null;
                        while (it.hasNext()) {
                            pos = it.next();

                            if (!it.hasNext()) {
                                break;
                            }

                            if (it.byteAt(pos) != Opcode.GETFIELD) {
                                continue;
                            }

                            pos = it.next();
                            if (it.byteAt(pos) != Opcode.PUTFIELD || !it.hasNext()) {
                                continue;
                            }

                            int index = it.u16bitAt(pos + 1);
                            if (widthName == null) {
                                widthName = cp.getFieldrefName(index);
                            } else {
                                heightName = cp.getFieldrefName(index);
                                break;
                            }
                        }

                        if (widthName == null || heightName == null) {
                            Logger.error(UnfullscreenPatch.this.getId(), "Failed to find width or/and height");
                            return;
                        }

                        while (it.hasNext()) {
                            pos = it.next();
                            if (it.byteAt(pos) != Opcode.NEW || !it.hasNext()) {
                                continue;
                            }

                            String className = cp.getClassInfo(it.u16bitAt(pos + 1));
                            if (!"org.lwjgl.opengl.DisplayMode".equals(className)) {
                                continue;
                            }

                            if (it.byteAt(it.next()) != Opcode.DUP || !it.hasNext()) {
                                continue;
                            }

                            if (it.byteAt(it.next()) != Opcode.ALOAD_0 || !it.hasNext()) {
                                continue;
                            }

                            int initWidthGetField = pos = it.next();
                            if (it.byteAt(pos) != Opcode.GETFIELD || !it.hasNext()) {
                                continue;
                            }

                            if (it.byteAt(it.next()) != Opcode.ALOAD_0 || !it.hasNext()) {
                                continue;
                            }

                            int initHeightGetField = pos = it.next();
                            if (it.byteAt(pos) != Opcode.GETFIELD || !it.hasNext()) {
                                continue;
                            }

                            int initWidthFieldRefIndex = it.u16bitAt(initWidthGetField + 1);
                            String initWithFieldName = cp.getFieldrefName(initWidthFieldRefIndex);

                            if (!widthName.equals(initWithFieldName)) {
                                int classIndex = cp.getFieldrefClass(initWidthFieldRefIndex);
                                int widthFieldRefIndex = cp.addFieldrefInfo(classIndex, widthName, "I");
                                it.write16bit(widthFieldRefIndex, initWidthGetField + 1);
                            }

                            int initHeightFieldRefIndex = it.u16bitAt(initHeightGetField + 1);
                            String initHeightFieldName = cp.getFieldrefName(initHeightFieldRefIndex);

                            if (!heightName.equals(initHeightFieldName)) {
                                int classIndex = cp.getFieldrefClass(initHeightFieldRefIndex);
                                int heightFieldRefIndex = cp.addFieldrefInfo(classIndex, heightName, "I");
                                it.write16bit(heightFieldRefIndex, initHeightGetField + 1);
                            }

                            Logger.debug(UnfullscreenPatch.this.getId(), "Patched Minecraft." + method.getName() + "() to fix un-fullscreening (divide by zero crash)");
                            return;
                        }

                        Bytecode code = new Bytecode(cp);
                        code.addNew("org.lwjgl.opengl.DisplayMode");
                        code.addOpcode(Opcode.DUP);
                        code.addAload(0);
                        code.addGetfield(ctClass, widthName, "I");
                        code.addAload(0);
                        code.addGetfield(ctClass, heightName, "I");
                        code.addInvokespecial("org.lwjgl.opengl.DisplayMode", "<init>", "(II)V");
                        code.addInvokestatic("org.lwjgl.opengl.Display", "setDisplayMode", "(Lorg/lwjgl/opengl/DisplayMode;)V");

                        byte[] newBytes = code.get();

                        int ifgtOffset = it.s16bitAt(ifgtPos + 1);
                        int gotoOffset = it.s16bitAt(gotoPos + 1);
                        int offsetTarget = ifgtPos + ifgtOffset;

                        it.insert(offsetTarget, newBytes);
                        it.write16bit(ifgtOffset + newBytes.length, ifgtPos + 1);
                        it.write16bit(gotoOffset + newBytes.length, gotoPos + 1);

                        ca.computeMaxStack();
                        mi.rebuildStackMapIf6(ctClass.getClassPool(), ctClass.getClassFile());

                        Logger.debug(UnfullscreenPatch.this.getId(), "Patched Minecraft." + method.getName() + "() to fix un-fullscreening (wrong dimensions)");
                        return;
                    }
                }
            }
        });
    }

    @Override
    public boolean shouldApply(PatchPool patchPool) {
        return super.shouldApply(patchPool) && Agent.getBooleanSetting("lf.applet", false);
    }
}
