package com.cargoco.service;

import com.cargoco.entity.Product;
import com.cargoco.entity.User;
import com.cargoco.mapper.ChatMessageMapper;
import com.cargoco.mapper.OrderInfoMapper;
import com.cargoco.mapper.ReportMapper;
import com.cargoco.mapper.UserMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class RiskFeatureSnapshotServiceTest {

    @Mock
    private OrderInfoMapper orderInfoMapper;
    @Mock
    private ReportMapper reportMapper;
    @Mock
    private ChatMessageMapper chatMessageMapper;
    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private RiskFeatureSnapshotService riskFeatureSnapshotService;

    @Test
    @DisplayName("builds unified snapshot with tradeCount from trade participation SQL")
    public void shouldBuildUnifiedSnapshot() {
        User buyer = new User();
        buyer.setId(1L);
        buyer.setCreditScore(88);
        buyer.setRealName("Buyer");
        buyer.setIdCard("420101199001010001");
        buyer.setCreateTime(new Date(System.currentTimeMillis() - 15L * 24 * 60 * 60 * 1000));

        User seller = new User();
        seller.setId(2L);
        seller.setCreditScore(92);

        Product product = new Product();
        product.setUserId(2L);

        when(userMapper.findById(2L)).thenReturn(seller);
        when(orderInfoMapper.countTradeParticipationByUserId(1L)).thenReturn(7L);
        when(orderInfoMapper.countCompletedByUserId(1L)).thenReturn(2L);
        when(reportMapper.countGlobalReports(1L)).thenReturn(3L);
        when(chatMessageMapper.findAverageReplyHoursByUserId(1L)).thenReturn(4.5f);

        RiskFeatureSnapshot snapshot = riskFeatureSnapshotService.capture(buyer, product, 520.0f);

        assertTrue(snapshot.getRegisterDays() >= 14.0f);
        assertEquals(7.0f, snapshot.getTradeCount(), 0.001f);
        assertEquals(3.0f, snapshot.getReportCount(), 0.001f);
        assertEquals(4.5f, snapshot.getAvgReplyHours(), 0.001f);
        assertEquals(88, snapshot.getPublicCreditScore());
        assertEquals(520.0f, snapshot.getTransactionAmount(), 0.001f);
        assertTrue(snapshot.isRealNameVerified());
        assertEquals(92, snapshot.getSellerCreditScore());
        assertEquals(2.0f, snapshot.getCompletedTradeCount(), 0.001f);
        verify(orderInfoMapper).countTradeParticipationByUserId(1L);
    }

    @Test
    @DisplayName("demo accounts stay out of training sample eligibility")
    public void shouldMarkDemoParticipantsAsIneligibleForTrainingSamples() {
        User buyer = new User();
        buyer.setId(1L);
        buyer.setUsername("risk_demo_1");
        buyer.setEmail("risk_demo_1@demo.com");
        buyer.setCreditScore(60);

        Product product = new Product();
        product.setUserId(2L);

        when(orderInfoMapper.countTradeParticipationByUserId(1L)).thenReturn(0L);
        when(orderInfoMapper.countCompletedByUserId(1L)).thenReturn(0L);
        when(reportMapper.countGlobalReports(1L)).thenReturn(0L);
        when(chatMessageMapper.findAverageReplyHoursByUserId(1L)).thenReturn(null);
        when(userMapper.findById(2L)).thenReturn(null);

        RiskFeatureSnapshot snapshot = riskFeatureSnapshotService.capture(buyer, product, 100.0f);

        assertTrue(snapshot.isDemoParticipant());
        assertFalse(snapshot.isTrainingSampleEligible());
    }
}
