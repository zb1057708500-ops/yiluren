package com.yiluren.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 认领申请
 * status: 0 待拾获者确认 / 1 已通过 / 2 已拒绝 / 3 已完成归还
 */
@Data
@TableName("biz_claim")
public class BizClaim {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long postId;
    /** 认领人（失主） */
    private Long claimantId;
    private Integer tryCount;
    private Integer status;
    /** 失主提交的答案文本 */
    private String answer;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime answerTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime judgeTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;

    @TableField(exist = false)
    private String postTitle;
    @TableField(exist = false)
    private String claimantName;
    @TableField(exist = false)
    private String postPlace;
    @TableField(exist = false)
    private String question;
}
