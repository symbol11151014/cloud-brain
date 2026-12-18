package com.neuedu.cloudhospital.common.result;

import java.util.List;

public record PageResult<T>(List<T> records, int total, int pageNum, int pageSize) {}
