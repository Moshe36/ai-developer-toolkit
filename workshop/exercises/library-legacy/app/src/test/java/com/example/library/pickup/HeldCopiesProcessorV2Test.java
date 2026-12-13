package com.example.library.pickup;

import com.example.library.lending.Processor;

import java.util.List;

class HeldCopiesProcessorV2Test extends HeldCopiesProcessorTest {

    @Override
    Processor<HeldCopiesCommand, List<HeldCopyEntry>> processor() {
        return new HeldCopiesProcessorV2(held, names);
    }
}
