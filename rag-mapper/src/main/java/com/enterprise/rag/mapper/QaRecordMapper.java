package com.enterprise.rag.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.rag.domain.entity.QaRecord;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface QaRecordMapper extends BaseMapper<QaRecord> {
}
