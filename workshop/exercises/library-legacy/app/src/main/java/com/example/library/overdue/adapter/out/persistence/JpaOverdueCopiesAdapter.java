package com.example.library.overdue.adapter.out.persistence;

import java.time.Instant;
import java.util.List;

import com.example.library.constants.OverdueConstants;
import com.example.library.domain.Copy;
import com.example.library.overdue.port.out.LoadOverdueCopiesPort;
import com.example.library.repository.CopyRepository;

import org.springframework.stereotype.Component;

@Component
public class JpaOverdueCopiesAdapter implements LoadOverdueCopiesPort {

    private final CopyRepository repository;

    public JpaOverdueCopiesAdapter(CopyRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Copy> loadCheckedOutDueBefore(Instant now) {
        return repository.findOverdue(OverdueConstants.REPORTED_STATUS, now);
    }
}
