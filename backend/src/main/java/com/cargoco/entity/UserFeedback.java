package com.cargoco.entity;

import lombok.Data;

import java.util.Date;
import java.util.List;

@Data
public class UserFeedback {
    private Long id;
    private Long userId;
    private String username;
    private Integer feedbackType;
    private String content;
    private String contact;
    private String pagePath;
    private String imageUrls;
    private Integer status;
    private String adminReply;
    private Long handlerId;
    private Date handleTime;
    private Date createTime;
    private Date updateTime;
    private Integer deleted;

    /** 非数据库字段 */
    private String handlerUsername;
    private List<String> imageUrlList;
}
