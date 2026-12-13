package com.example.library.damaged;

import java.util.Comparator;
import java.util.List;

import com.example.library.domain.Copy;
import com.example.library.lending.Processor;
import com.example.library.repository.CopyRepository;

import org.springframework.stereotype.Component;

@Component
public class DamagedCopiesProcessor implements Processor<DamagedCopiesCommand, List<Copy>> {

    private final CopyRepository copies;

    public DamagedCopiesProcessor(CopyRepository copies) {
        this.copies = copies;
    }

    @Override
    public List<Copy> process(DamagedCopiesCommand command) {
        return copies.findWithConditionExceptStatus(DamagedCopiesConstants.LISTED_CONDITION,
                DamagedCopiesConstants.EXCLUDED_STATUS).stream()
                .filter(DamagedCopyRules::isListed)
                .sorted(Comparator.comparing(Copy::getId))
                .toList();
    }
}