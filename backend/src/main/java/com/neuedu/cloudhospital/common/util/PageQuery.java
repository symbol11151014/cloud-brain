package com.neuedu.cloudhospital.common.util;

import com.neuedu.cloudhospital.common.exception.BizException;

/**
 * 列表页参数：页码从 1 开始，每页默认 20 条、最多 100 条。
 * 超出范围一律按契约返回 400 / 10001，不做静默纠正。
 */
public record PageQuery(int pageNum, int pageSize) {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;

    public static PageQuery of(Integer pageNum, Integer pageSize) {
        int num = pageNum == null ? 1 : pageNum;
        int size = pageSize == null ? DEFAULT_PAGE_SIZE : pageSize;
        if (num < 1) {
            throw BizException.paramInvalid("pageNum 必须大于等于 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw BizException.paramInvalid("pageSize 取值范围为 1 到 " + MAX_PAGE_SIZE);
        }
        return new PageQuery(num, size);
    }

    /** MyBatis-Plus 的 offset，页码从 1 开始换算。 */
    public long offset() {
        return (long) (pageNum - 1) * pageSize;
    }

    /**
     * 显式分页片段。仓库未引入 mybatis-plus-jsqlparser，因此不使用分页插件，
     * 由这里拼接 LIMIT；两个参数都已校验为 1..100 与正整数，不存在注入风险。
     */
    public String limitClause() {
        return "LIMIT " + pageSize + " OFFSET " + offset();
    }
}
