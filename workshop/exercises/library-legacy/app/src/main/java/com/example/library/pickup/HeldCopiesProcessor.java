package com.example.library.pickup;

import java.util.List;
import java.util.Map;

import com.example.library.domain.Copy;
import com.example.library.lending.Processor;
import com.example.library.pickup.port.out.LoadHeldCopiesPort;
import com.example.library.pickup.port.out.LoadMemberNamesPort;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Legacy path (the default): the names of all holders are loaded with one call. */
@Component
@ConditionalOnProperty(name = PickupConstants.V2_ENABLED_PROPERTY, havingValue = "false", matchIfMissing = true)
public class HeldCopiesProcessor implements Processor<HeldCopiesCommand, List<HeldCopyEntry>> {

    private final LoadHeldCopiesPort heldCopies;
    private final LoadMemberNamesPort memberNames;

    public HeldCopiesProcessor(LoadHeldCopiesPort heldCopies, LoadMemberNamesPort memberNames) {
        this.heldCopies = heldCopies;
        this.memberNames = memberNames;
    }

    @Override
    public List<HeldCopyEntry> process(HeldCopiesCommand command) {
        List<Copy> running = heldCopies.loadHeld().stream()
                .filter(copy -> HeldCopyRules.isRunning(copy, command.now()))
                .toList();
        Map<Long, String> names = memberNames
                .loadNames(running.stream().map(Copy::getHeldForMemberId).distinct().toList());
        return running.stream()
                .map(copy -> new HeldCopyEntry(copy, names.get(copy.getHeldForMemberId())))
                .sorted(HeldCopyOrdering.SOONEST_EXPIRY_FIRST)
                .toList();
    }
}
