package com.example.tasktracker.service;

import com.example.tasktracker.common.EmailUtils;
import com.example.tasktracker.domain.Member;

public final class MemberEmailHelper {

    private MemberEmailHelper() {
    }

    public static String applyEmail(Member member, String email) {
        String emailKey = EmailUtils.toKey(email);
        member.setEmail(email);
        member.setEmailKey(emailKey);
        return emailKey;
    }
}
