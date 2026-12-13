package com.example.library.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.library.condition.ConditionResolver;
import com.example.library.domain.CopyCondition;
import com.example.library.dto.ReturnRequest;
import com.example.library.exception.InvalidFieldException;

import org.junit.jupiter.api.Test;

class ReturnMapperV2Test {

    private final ReturnMapperV2 v2 = new ReturnMapperV2(new ConditionResolver());
    private final ReturnMapper legacy = new ReturnMapper(new ConditionResolver());

    @Test
    void missingBodyIsGood() {
        assertThat(v2.toCommand(7L, null)).isEqualTo(legacy.toCommand(7L, null));
        assertThat(v2.toCommand(7L, null).condition()).isEqualTo(CopyCondition.GOOD);
    }

    @Test
    void conditionIsCarried() {
        assertThat(v2.toCommand(7L, new ReturnRequest("WORN")).condition()).isEqualTo(CopyCondition.WORN);
        assertThat(v2.toCommand(7L, new ReturnRequest("WORN")).copyId()).isEqualTo(7L);
    }

    @Test
    void unknownConditionIsRefusedAsOnTheLegacyPath() {
        assertThatThrownBy(() -> v2.toCommand(7L, new ReturnRequest("BROKEN")))
                .isInstanceOf(InvalidFieldException.class);
    }

    @Test
    void builderDefaultsToGood() {
        assertThat(ReturnCommandBuilder.aReturnCommand().copyId(3L).build().condition())
                .isEqualTo(CopyCondition.GOOD);
    }
}
