package com.example.library.pickup.adapter.out.persistence;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import com.example.library.domain.Member;
import com.example.library.pickup.port.out.LoadMemberNamesPort;
import com.example.library.repository.MemberRepository;

import org.springframework.stereotype.Component;

@Component
public class JpaMemberNamesAdapter implements LoadMemberNamesPort {

    private final MemberRepository repository;

    public JpaMemberNamesAdapter(MemberRepository repository) {
        this.repository = repository;
    }

    @Override
    public Map<Long, String> loadNames(Collection<Long> memberIds) {
        Map<Long, String> names = new HashMap<>();
        for (Member member : repository.findAllById(memberIds)) {
            names.put(member.getId(), member.getName());
        }
        return names;
    }
}
