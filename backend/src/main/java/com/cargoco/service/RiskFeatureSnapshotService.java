package com.cargoco.service;

import com.cargoco.entity.Product;
import com.cargoco.entity.User;
import com.cargoco.mapper.ChatMessageMapper;
import com.cargoco.mapper.OrderInfoMapper;
import com.cargoco.mapper.ReportMapper;
import com.cargoco.mapper.UserMapper;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
public class RiskFeatureSnapshotService {

    private static final float DEFAULT_REPLY_HOURS = 6.0f;
    private static final int DEFAULT_PUBLIC_CREDIT_SCORE = 100;
    private static final String DEMO_EMAIL_SUFFIX = "@demo.com";
    private static final String USER_DEMO_PREFIX = "user_demo_";
    private static final String RISK_DEMO_PREFIX = "risk_demo_";

    private final OrderInfoMapper orderInfoMapper;
    private final ReportMapper reportMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final UserMapper userMapper;

    public RiskFeatureSnapshotService(OrderInfoMapper orderInfoMapper,
                                      ReportMapper reportMapper,
                                      ChatMessageMapper chatMessageMapper,
                                      UserMapper userMapper) {
        this.orderInfoMapper = orderInfoMapper;
        this.reportMapper = reportMapper;
        this.chatMessageMapper = chatMessageMapper;
        this.userMapper = userMapper;
    }

    public RiskFeatureSnapshot capture(User buyer, Product product, float transactionAmount) {
        if (buyer == null) {
            throw new IllegalArgumentException("buyer must not be null");
        }
        if (product == null) {
            throw new IllegalArgumentException("product must not be null");
        }

        User seller = userMapper.findById(product.getUserId());
        return new RiskFeatureSnapshot(
                calculateRegisterDays(buyer),
                toFloat(orderInfoMapper.countTradeParticipationByUserId(buyer.getId())),
                toFloat(reportMapper.countGlobalReports(buyer.getId())),
                calculateAverageReplyHours(buyer.getId()),
                resolvePublicCreditScore(buyer),
                transactionAmount,
                isRealNameVerified(buyer),
                resolveSellerCreditScore(seller),
                toFloat(orderInfoMapper.countCompletedByUserId(buyer.getId())),
                isDemoAccount(buyer) || isDemoAccount(seller)
        );
    }

    private int resolvePublicCreditScore(User buyer) {
        return buyer.getCreditScore() == null ? DEFAULT_PUBLIC_CREDIT_SCORE : buyer.getCreditScore();
    }

    private int resolveSellerCreditScore(User seller) {
        return seller != null && seller.getCreditScore() != null
                ? seller.getCreditScore()
                : DEFAULT_PUBLIC_CREDIT_SCORE;
    }

    private float calculateRegisterDays(User user) {
        if (user.getCreateTime() == null) {
            return 0.0f;
        }
        long durationMillis = System.currentTimeMillis() - user.getCreateTime().getTime();
        return Math.max(0.0f, durationMillis / (float) TimeUnit.DAYS.toMillis(1));
    }

    private float calculateAverageReplyHours(Long userId) {
        Float avgReplyHours = chatMessageMapper.findAverageReplyHoursByUserId(userId);
        if (avgReplyHours == null || avgReplyHours <= 0.0f) {
            return DEFAULT_REPLY_HOURS;
        }
        return avgReplyHours;
    }

    private boolean isRealNameVerified(User user) {
        return user != null
                && user.getRealName() != null
                && !user.getRealName().trim().isEmpty()
                && user.getIdCard() != null
                && !user.getIdCard().trim().isEmpty();
    }

    private boolean isDemoAccount(User user) {
        if (user == null) {
            return false;
        }
        String username = user.getUsername();
        if (username != null && (username.startsWith(USER_DEMO_PREFIX) || username.startsWith(RISK_DEMO_PREFIX))) {
            return true;
        }
        String email = user.getEmail();
        return email != null && email.endsWith(DEMO_EMAIL_SUFFIX);
    }

    private float toFloat(Long value) {
        return value == null ? 0.0f : value.floatValue();
    }
}
