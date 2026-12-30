package com.example.library.overdue;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import com.example.library.domain.Copy;
import com.example.library.overdue.adapter.out.event.SpringEventOverdueReportAdapter;
import com.example.library.overdue.adapter.out.persistence.JpaOverdueCopiesAdapter;
import com.example.library.overdue.port.out.LoadOverdueCopiesPort;
import com.example.library.overdue.port.out.PublishOverdueReportPort;
import com.example.library.repository.CopyRepository;
import com.example.library.service.AbstractBaseEntityServiceImpl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OverdueServiceImpl extends AbstractBaseEntityServiceImpl<Copy, Long> implements OverdueService {

    private final LoadOverdueCopiesPort overdueCopies;
    private final PublishOverdueReportPort reportPublisher;
    private final OverdueCalculator calculator;
    private final Clock clock;

    @Autowired
    public OverdueServiceImpl(CopyRepository repository, LoadOverdueCopiesPort overdueCopies,
            PublishOverdueReportPort reportPublisher, OverdueCalculator calculator, Clock clock) {
        super(repository, "Copy");
        this.overdueCopies = overdueCopies;
        this.reportPublisher = reportPublisher;
        this.calculator = calculator;
        this.clock = clock;
    }

    public OverdueServiceImpl(CopyRepository repository, OverdueCalculator calculator, Clock clock,
            ApplicationEventPublisher events) {
        this(repository, new JpaOverdueCopiesAdapter(repository), new SpringEventOverdueReportAdapter(events),
                calculator, clock);
    }

    @Override
    public List<OverdueEntry> findOverdue() {
        Instant now = clock.instant();
        List<OverdueEntry> entries = overdueCopies.loadCheckedOutDueBefore(now).stream()
                .filter(copy -> calculator.isOverdue(copy.getDueAt(), now))
                .map(copy -> new OverdueEntry(copy, calculator.daysOverdue(copy.getDueAt(), now)))
                .toList();
        reportPublisher.reportProduced(entries.size(), now);
        return entries;
    }
}
