package com.example.library.pickup;

import java.util.List;

import com.example.library.pickup.port.in.HeldCopiesUseCase;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class HeldCopiesApplicationService implements HeldCopiesUseCase {

    private final HeldCopiesService heldCopiesService;

    public HeldCopiesApplicationService(HeldCopiesService heldCopiesService) {
        this.heldCopiesService = heldCopiesService;
    }

    @Override
    public List<HeldCopyEntry> produceList() {
        return heldCopiesService.findHeld();
    }
}
