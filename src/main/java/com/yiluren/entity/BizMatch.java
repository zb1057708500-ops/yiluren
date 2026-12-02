package com.yiluren.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("biz_match")
public class BizMatch {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long postId;
    private Long candidateId;
    private Double textScore;
    private Double tagScore;
    private Double ctxScore;
    private Double score;
    private String reason;
    private Integer action;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /** 展示用：候选信息的标题与地点 */
    @TableField(exist = false)
    private String candidateTitle;
    @TableField(exist = false)
    private String candidatePlace;
    @TableField(exist = false)
    private Integer candidateType;
}
