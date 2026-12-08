package com.ai.user.mapper;

import com.ai.user.pojo.entity.RegionCode;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface RegionCodeMapper extends BaseMapper<RegionCode> {

    String getRegionName(String provinceCode, String cityCode, String countyCode);
}




