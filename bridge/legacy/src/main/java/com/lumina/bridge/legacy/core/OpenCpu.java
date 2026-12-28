package com.lumina.bridge.legacy.core;

//? if >=1.8 {
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

import net.minecraft.launchwrapper.IClassTransformer;

/**
 * Takes the "final" off AE2's crafting CPU, so that the hub can be one ({@code HubCpu}): AE2's status screen shows and cancels nothing
 * else. Nothing in the class itself is changed.
 */
public final class OpenCpu implements IClassTransformer {
    @Override
    public byte @Nullable [] transform(String name, String transformedName, byte @Nullable [] bytes) {
        if (bytes == null || !transformedName.equals("appeng.me.cluster.implementations.CraftingCPUCluster"))
            return bytes;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        node.access &= ~Opcodes.ACC_FINAL;
        ClassWriter out = new ClassWriter(0);
        node.accept(out);
        return out.toByteArray();
    }
}
//?}
