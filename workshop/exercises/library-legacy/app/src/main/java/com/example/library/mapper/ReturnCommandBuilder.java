package com.example.library.mapper;

import com.example.library.domain.CopyCondition;
import com.example.library.lending.ReturnCommand;

public final class ReturnCommandBuilder {

    private Long copyId;
    private CopyCondition condition;

    private ReturnCommandBuilder() {
    }

    public static ReturnCommandBuilder aReturnCommand() {
        return new ReturnCommandBuilder();
    }

    public ReturnCommandBuilder copyId(Long copyId) {
        this.copyId = copyId;
        return this;
    }

    public ReturnCommandBuilder condition(CopyCondition condition) {
        this.condition = condition;
        return this;
    }

    public ReturnCommand build() {
        return new ReturnCommand(copyId, condition);
    }
}
