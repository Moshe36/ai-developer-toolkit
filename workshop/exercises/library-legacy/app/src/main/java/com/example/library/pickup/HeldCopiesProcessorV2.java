package com.example.library.pickup;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.example.library.domain.Copy;
import com.example.library.lending.Processor;
import com.example.library.pickup.port.out.LoadHeldCopiesPort;
import com.example.library.pickup.port.out.LoadMemberNamesPort;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * V2 path, selected with {@code library.pickup.v2-enabled=true}: asks for the holder's name of each copy on its own.
 * Gives the same list as {@link HeldCopiesProcessor}.
 */
@Component
@ConditionalOnProperty(name = PickupConstants.V2_ENABLED_PROPERTY, havingValue = "true")
public class HeldCopiesProcessorV2 implements Processor<HeldCopiesCommand, List<HeldCopyEntry>> {

    private final LoadHeldCopiesPort heldCopies;
    private final LoadMemberNamesPort memberNames;

    public HeldCopiesProcessorV2(LoadHeldCopiesPort heldCopies, LoadMemberNamesPort memberNames) {
        this.heldCopies = heldCopies;
        this.memberNames = memberNames;
    }

    @Override
    public List<HeldCopyEntry> process(HeldCopiesCommand command) {
        List<HeldCopyEntry> entries = new ArrayList<>();
        for (Copy copy : heldCopies.loadHeld()) {
            if (HeldCopyRules.isRunning(copy, command.now())) {
                String name = memberNames.loadNames(Set.of(copy.getHeldForMemberId())).get(copy.getHeldForMemberId());
                entries.add(new HeldCopyEntry(copy, name));
            }
        }
        entries.sort(HeldCopyOrdering.SOONEST_EXPIRY_FIRST);
        return List.copyOf(entries);
    }
}
