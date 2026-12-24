package com.example.library.fees.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.asm.ClassReader;
import org.springframework.asm.ClassVisitor;
import org.springframework.asm.MethodVisitor;
import org.springframework.asm.Opcodes;

class SharedFeeScaleCheckTest {
    @Test
    void waiverLedgerUsesTheSharedExactScaleHelper() throws IOException {
        AtomicBoolean usesSharedHelper = new AtomicBoolean();
        ClassReader reader = new ClassReader(WaiverLedgerServiceImpl.class.getName());
        reader.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                if (!name.equals("totalWaivedFor")) {
                    return null;
                }
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String method, String desc, boolean isInterface) {
                        if (owner.equals("com/example/library/fees/service/LateFeeUtils") && method.equals("exactScale")) {
                            usesSharedHelper.set(true);
                        }
                    }
                };
            }
        }, 0);
        assertThat(usesSharedHelper).as("waiver ledger must use the shared exact-scale helper").isTrue();
    }
}
