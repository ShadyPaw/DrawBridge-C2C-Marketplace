package com.cargoco.vo;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class AiCustomerServiceChatVO {
    private String answer;
    private List<String> suggestions;
    private Map<String, Object> relatedStatus;
}
