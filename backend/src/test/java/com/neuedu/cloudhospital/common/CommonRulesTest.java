package com.neuedu.cloudhospital.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.exception.ErrorCode;
import com.neuedu.cloudhospital.common.result.ApiResponses;
import com.neuedu.cloudhospital.common.util.Ids;
import com.neuedu.cloudhospital.common.util.PageQuery;
import com.neuedu.cloudhospital.modules.base.converter.BaseConverter;
import org.junit.jupiter.api.Test;

/** 公共工具规则：分页默认值与边界、编号解析、序列化字段约定。 */
class CommonRulesTest {

    @Test
    void pageQueryDefaultsToFirstPageOfTwenty() {
        PageQuery query = PageQuery.of(null, null);

        assertThat(query.pageNum()).isEqualTo(1);
        assertThat(query.pageSize()).isEqualTo(20);
        assertThat(query.limitClause()).isEqualTo("LIMIT 20 OFFSET 0");
    }

    @Test
    void pageQueryRejectsOutOfRangeValues() {
        assertThatThrownBy(() -> PageQuery.of(0, 20)).isInstanceOf(BizException.class);
        assertThatThrownBy(() -> PageQuery.of(1, 0)).isInstanceOf(BizException.class);
        assertThatThrownBy(() -> PageQuery.of(1, 101)).isInstanceOf(BizException.class);
        assertThat(PageQuery.of(3, 100).limitClause()).isEqualTo("LIMIT 100 OFFSET 200");
    }

    @Test
    void idParsingFollowsContractPattern() {
        assertThat(Ids.parse("101", "患者编号")).isEqualTo(101L);
        assertThat(Ids.parseOptional(null, "医生编号")).isNull();
        assertThat(Ids.parse(String.valueOf(Long.MAX_VALUE), "患者编号")).isEqualTo(Long.MAX_VALUE);

        assertThatThrownBy(() -> Ids.parse("0", "患者编号"))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.PARAM_INVALID);
        assertThatThrownBy(() -> Ids.parse("-1", "患者编号")).isInstanceOf(BizException.class);
        assertThatThrownBy(() -> Ids.parse("9223372036854775808", "患者编号")).isInstanceOf(BizException.class);
    }

    @Test
    void totalIsClampedToContractIntRange() {
        var page = ApiResponses.page(java.util.List.of(), (long) Integer.MAX_VALUE + 10L, 1, 20);

        assertThat(page.total()).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void invalidTimeSlotIsExposedAsDataProblem() {
        assertThat(BaseConverter.visitSlot("MORNING").name()).isEqualTo("MORNING");
        assertThatThrownBy(() -> BaseConverter.visitSlot("NIGHT")).isInstanceOf(IllegalStateException.class);
    }
}
