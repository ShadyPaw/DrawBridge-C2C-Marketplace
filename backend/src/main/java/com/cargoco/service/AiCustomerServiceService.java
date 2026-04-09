package com.cargoco.service;

import com.cargoco.vo.AiCustomerServiceChatVO;

public interface AiCustomerServiceService {

    AiCustomerServiceChatVO chat(Long userId, Integer role, String message, Long orderId, String scene);
}
