package com.example.library.pickup.adapter.out.persistence;

import java.util.List;

import com.example.library.domain.Copy;
import com.example.library.pickup.PickupConstants;
import com.example.library.pickup.port.out.LoadHeldCopiesPort;
import com.example.library.repository.CopyRepository;

import org.springframework.stereotype.Component;

@Component
public class JpaHeldCopiesAdapter implements LoadHeldCopiesPort {

    private final CopyRepository repository;

    public JpaHeldCopiesAdapter(CopyRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Copy> loadHeld() {
        return repository.findHeld(PickupConstants.REPORTED_STATUS);
    }
}
