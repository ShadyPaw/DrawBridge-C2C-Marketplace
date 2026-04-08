package com.cargoco.service.impl;

import com.cargoco.entity.Notice;
import com.cargoco.mapper.NoticeMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class NoticeServiceImplTest {

    @Mock
    private NoticeMapper noticeMapper;

    @InjectMocks
    private NoticeServiceImpl noticeService;

    @Test
    @DisplayName("transaction unread count should use transaction-only statistics")
    public void shouldCountOnlyTransactionUnread() {
        when(noticeMapper.countUnreadTransaction(1001L)).thenReturn(3L);

        Long count = noticeService.countUnreadTransaction(1001L);

        assertEquals(3L, count);
        verify(noticeMapper).countUnreadTransaction(1001L);
        verify(noticeMapper, never()).countUnread(1001L);
    }

    @Test
    @DisplayName("mark all transaction notices read should use transaction-only update")
    public void shouldMarkOnlyTransactionNoticesRead() {
        noticeService.markAllTransactionRead(1002L);

        verify(noticeMapper).markAllTransactionRead(1002L);
        verify(noticeMapper, never()).markAllRead(1002L);
    }

    @Test
    @DisplayName("transaction notice list should use isolated transaction query instead of mixed notice list")
    public void shouldLoadOnlyTransactionNoticeSubset() {
        Notice notice = new Notice();
        notice.setId(88L);
        when(noticeMapper.findTransactionNoticesByTargetUserId(1003L)).thenReturn(Collections.singletonList(notice));

        List<Notice> result = noticeService.getTransactionNotices(1003L);

        assertEquals(1, result.size());
        assertEquals(88L, result.get(0).getId());
        verify(noticeMapper).findTransactionNoticesByTargetUserId(1003L);
        verify(noticeMapper, never()).findByTargetUserId(1003L);
    }
}
