package com.example.library.pickup;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import com.example.library.domain.Copy;
import com.example.library.lending.Processor;
import com.example.library.pickup.port.out.PublishHeldCopiesReportPort;
import com.example.library.repository.CopyRepository;
import com.example.library.service.AbstractBaseEntityServiceImpl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Expired holds are ended by the facade before this runs; the processor leaves out a hold whose end is not after the
 * {@code Clock} instant as well, with the same comparison the expiry uses.
 */
@Service
@Transactional(readOnly = true)
public class HeldCopiesServiceImpl extends AbstractBaseEntityServiceImpl<Copy, Long> implements HeldCopiesService {

    private final Processor<HeldCopiesCommand, List<HeldCopyEntry>> processor;
    private final PublishHeldCopiesReportPort reportPublisher;
    private final Clock clock;

    public HeldCopiesServiceImpl(CopyRepository repository,
            Processor<HeldCopiesCommand, List<HeldCopyEntry>> processor, PublishHeldCopiesReportPort reportPublisher,
            Clock clock) {
        super(repository, "Copy");
        this.processor = processor;
        this.reportPublisher = reportPublisher;
        this.clock = clock;
    }

    @Override
    public List<HeldCopyEntry> findHeld() {
        Instant now = clock.instant();
        List<HeldCopyEntry> entries = processor.process(new HeldCopiesCommand(now));
        reportPublisher.reportProduced(entries, now);
        return entries;
    }
}
