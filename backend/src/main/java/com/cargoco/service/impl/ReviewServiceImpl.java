package com.cargoco.service.impl;

import com.cargoco.entity.CreditRecord;
import com.cargoco.entity.Review;
import com.cargoco.entity.User;
import com.cargoco.mapper.CreditRecordMapper;
import com.cargoco.mapper.ReviewMapper;
import com.cargoco.mapper.UserMapper;
import com.cargoco.service.ReviewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ReviewServiceImpl implements ReviewService {

    @Autowired
    private ReviewMapper reviewMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private CreditRecordMapper creditRecordMapper;

    @Override
    @Transactional
    public Review addReview(Review review) {
        Review existing = reviewMapper.findByOrderIdAndFromUserId(review.getOrderId(), review.getFromUserId());
        if (existing != null) {
            throw new RuntimeException("您已对该订单进行过评价");
        }

        reviewMapper.insert(review);

        User toUser = userMapper.findById(review.getToUserId());
        if (toUser != null) {
            int changeValue;
            int changeType;
            String remark;
            if (review.getRating() == 3) {
                changeValue = 5;
                changeType = 2;
                remark = "获得好评 +5";
            } else if (review.getRating() == 1) {
                changeValue = -10;
                changeType = 3;
                remark = "获得差评 -10";
            } else {
                changeValue = 0;
                changeType = 2;
                remark = "获得中评";
            }

            if (changeValue != 0) {
                int beforeScore = toUser.getCreditScore();
                int afterScore = Math.min(100, Math.max(0, beforeScore + changeValue));
                int actualChange = afterScore - beforeScore;
                int level = afterScore > 90 ? 3 : (afterScore >= 60 ? 2 : 1);
                userMapper.updateCreditScore(toUser.getId(), afterScore, level);

                CreditRecord record = new CreditRecord();
                record.setUserId(toUser.getId());
                record.setChangeType(changeType);
                record.setChangeValue(actualChange);
                record.setBeforeScore(beforeScore);
                record.setAfterScore(afterScore);
                record.setRelatedId(review.getOrderId());
                record.setRecordType(0);
                record.setRiskLevel(null);
                record.setRiskFeatures(null);
                record.setRequestId(null);
                record.setRemark(remark + " (实际变动: " + (actualChange >= 0 ? "+" : "") + actualChange + ")");
                creditRecordMapper.insert(record);
            }
        }

        return review;
    }

    @Override
    public List<Review> getByToUserId(Long toUserId) {
        return reviewMapper.findByToUserId(toUserId);
    }

    @Override
    public List<Review> getByOrderId(Long orderId) {
        return reviewMapper.findByOrderId(orderId);
    }
}