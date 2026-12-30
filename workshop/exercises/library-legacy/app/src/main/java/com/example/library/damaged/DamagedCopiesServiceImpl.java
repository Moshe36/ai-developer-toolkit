package com.example.library.damaged;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import com.example.library.domain.Copy;
import com.example.library.lending.Processor;
import com.example.library.repository.CopyRepository;
import com.example.library.service.AbstractBaseEntityServiceImpl;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DamagedCopiesServiceImpl extends AbstractBaseEntityServiceImpl<Copy, Long>
        implements DamagedCopiesService {

    private final Processor<DamagedCopiesCommand, List<Copy>> processor;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public DamagedCopiesServiceImpl(CopyRepository repository, Processor<DamagedCopiesCommand, List<Copy>> processor,
            ApplicationEventPublisher events, Clock clock) {
        super(repository, "Copy");
        this.processor = processor;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public List<Copy> findDamaged() {
        Instant now = clock.instant();
        List<Copy> copies = processor.process(new DamagedCopiesCommand(now));
        events.publishEvent(new DamagedCopiesReportedEvent(copies, now));
        return copies;
    }
}