package com.example.library.damaged;

import java.util.List;

import com.example.library.domain.Copy;

public interface DamagedCopiesService {

    /** Copies whose last return was DAMAGED, ordered by copy id; retired copies are left out. */
    List<Copy> findDamaged();
}