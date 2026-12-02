package com.yiluren.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yiluren.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
}