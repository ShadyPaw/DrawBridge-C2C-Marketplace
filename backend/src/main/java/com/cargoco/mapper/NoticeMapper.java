package com.cargoco.mapper;

import com.cargoco.entity.Notice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface NoticeMapper {
    Notice findById(Long id);
    List<Notice> findByTargetUserId(@Param("targetUserId") Long targetUserId);
    List<Notice> findTransactionNoticesByTargetUserId(@Param("targetUserId") Long targetUserId);
    List<Notice> findSystemNotices();
    Notice findTransactionNotice(@Param("targetUserId") Long targetUserId,
                                 @Param("eventCode") String eventCode,
                                 @Param("bizId") Long bizId);
    List<Notice> findAll(@Param("type") Integer type);
    int insert(Notice notice);
    int update(Notice notice);
    int deleteById(Long id);
    int markRead(Long id);
    int markAllRead(Long targetUserId);
    int markAllTransactionRead(@Param("targetUserId") Long targetUserId);
    Long countUnread(Long targetUserId);
    Long countUnreadTransaction(@Param("targetUserId") Long targetUserId);
}
