package com.example.library.summary;

import com.example.library.domain.Member;
import com.example.library.service.EntityService;

public interface MemberSummaryService extends EntityService<Member, Long> {

    /** The member's current standing at the time of the call. Unknown or removed members give 404. */
    MemberSummaryView summarize(Long memberId);
}
