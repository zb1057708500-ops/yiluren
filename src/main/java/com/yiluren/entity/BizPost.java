package com.yiluren.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("biz_post")
public class BizPost {
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 1 失物 / 2 招领 */
    private Integer type;
    private Long userId;
    private String category;
    private String title;
    private String description;
    private String color;
    private String tags;
    private String lostPlace;
    private String secretQ;
    @JsonIgnore
    private String secretHash;

    /** 提交上来的隐藏特征答案（不落库，发布时转成 hash） */
    @TableField(exist = false)
    private String secretA;
    private Integer status;
    private Integer matchCount;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lostTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    /** 核销时间（发布者确认已找到 / 已归还） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime verifyTime;
    /** 核销人 */
    private Long verifyBy;

    /** 连表带出的发布人昵称（非数据库字段） */
    @TableField(exist = false)
    private String ownerName;
}
