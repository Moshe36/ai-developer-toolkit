package com.example.library.pickup.port.out;

import java.util.List;

import com.example.library.domain.Copy;

/** Outbound port: loads the copies in the held status, soonest hold expiry first. */
public interface LoadHeldCopiesPort {

    List<Copy> loadHeld();
}
