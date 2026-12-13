package com.example.library.pickup.port.in;

import java.util.List;

import com.example.library.pickup.HeldCopyEntry;

/** Inbound port: produces the list of copies waiting at the desk for the member they are held for. */
public interface HeldCopiesUseCase {

    List<HeldCopyEntry> produceList();
}
