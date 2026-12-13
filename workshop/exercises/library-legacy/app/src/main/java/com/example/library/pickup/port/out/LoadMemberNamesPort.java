package com.example.library.pickup.port.out;

import java.util.Collection;
import java.util.Map;

/** Outbound port: loads member names by member id. */
public interface LoadMemberNamesPort {

    Map<Long, String> loadNames(Collection<Long> memberIds);
}
