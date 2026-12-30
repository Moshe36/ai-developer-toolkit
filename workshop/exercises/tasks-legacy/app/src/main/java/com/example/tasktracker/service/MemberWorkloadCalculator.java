package com.example.tasktracker.service;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.MemberWorkload;
import com.example.tasktracker.mapper.MemberWorkloadMapper;
import com.example.tasktracker.repository.MemberStatusCount;
import com.example.tasktracker.web.dto.MemberWorkloadView;

@Component
public class MemberWorkloadCalculator {

    private static final Comparator<MemberWorkload> ORDER = Comparator
            .comparingLong(MemberWorkload::getOpen).reversed()
            .thenComparing(MemberWorkload::getName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(MemberWorkload::getMemberId);

    private final MemberWorkloadMapper mapper;

    public MemberWorkloadCalculator(MemberWorkloadMapper mapper) {
        this.mapper = mapper;
    }

    public List<MemberWorkloadView> calculate(List<Member> members, List<MemberStatusCount> counts) {
        return calculateRows(members, counts).stream().map(mapper::toView).toList();
    }

    public List<MemberWorkload> calculateRows(List<Member> members, List<MemberStatusCount> counts) {
        Map<Long, Map<WorkloadBucket, Long>> byMember = new HashMap<>();
        for (MemberStatusCount count : counts) {
            byMember.computeIfAbsent(count.getMemberId(), id -> emptyBuckets())
                    .merge(WorkloadBucket.of(count.getStatus()), count.getTotal(), Long::sum);
        }
        return members.stream()
                .map(member -> toRow(member, byMember.getOrDefault(member.getId(), emptyBuckets())))
                .sorted(ORDER)
                .toList();
    }

    private MemberWorkload toRow(Member member, Map<WorkloadBucket, Long> buckets) {
        MemberWorkload row = new MemberWorkload();
        row.setMemberId(member.getId());
        row.setName(member.getName());
        row.setOpen(buckets.get(WorkloadBucket.OPEN));
        row.setDone(buckets.get(WorkloadBucket.DONE));
        return row;
    }

    private Map<WorkloadBucket, Long> emptyBuckets() {
        Map<WorkloadBucket, Long> buckets = new EnumMap<>(WorkloadBucket.class);
        for (WorkloadBucket bucket : WorkloadBucket.values()) {
            buckets.put(bucket, 0L);
        }
        return buckets;
    }
}
