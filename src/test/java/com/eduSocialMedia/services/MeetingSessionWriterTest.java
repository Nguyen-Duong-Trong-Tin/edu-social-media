package com.eduSocialMedia.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;

import com.eduSocialMedia.events.MeetingSessionStartedEvent;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.MeetingSessionRepository;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.utils.MeetingCodeUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

class MeetingSessionWriterTest {
  private final MeetingSessionRepository sessionRepository = mock(MeetingSessionRepository.class);
  private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
  private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
  private final MeetingEntity meeting = MeetingEntity.builder().id(12L).code("abc-defg-hij").build();
  private final UserEntity user = UserEntity.builder().id(3L).build();

  private MeetingSessionWriter writer;

  @BeforeEach
  void setUp() {
    this.writer = new MeetingSessionWriter(sessionRepository, new MeetingCodeUtil(mock(MeetingRepository.class)),
        new MeetingTimeUtil("Asia/Ho_Chi_Minh"), eventPublisher, transactionManager);
  }

  @Test
  void createsASessionAndAnnouncesIt() {
    when(sessionRepository.saveAndFlush(any())).thenAnswer(call -> {
      MeetingSessionEntity session = call.getArgument(0);
      session.setId(44L);
      return session;
    });

    MeetingSessionEntity session = writer.createSession(meeting, user);

    assertThat(session.getLivekitRoom()).matches("abc-defg-hij-[a-z0-9]{6}");
    verify(eventPublisher).publishEvent(eq(new MeetingSessionStartedEvent(44L, 12L, 3L)));
  }

  @Test
  void returnsTheSessionSomeoneElseStartedAtTheSameTime() {
    MeetingSessionEntity other = MeetingSessionEntity.builder().id(43L).build();
    when(sessionRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("active"));
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.of(other));

    assertThat(writer.createSession(meeting, user)).isSameAs(other);

    // PostgreSQL rejects reads in the failed transaction, so it must be rolled back first
    InOrder order = inOrder(transactionManager, sessionRepository);
    order.verify(transactionManager).rollback(any());
    order.verify(sessionRepository).findFirstByMeetingIdAndEndedAtIsNull(12L);
    verify(eventPublisher, never()).publishEvent(any());
  }

  @Test
  void rethrowsWhenTheViolationHadAnotherCause() {
    when(sessionRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("other"));
    when(sessionRepository.findFirstByMeetingIdAndEndedAtIsNull(12L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> writer.createSession(meeting, user))
        .isInstanceOf(DataIntegrityViolationException.class);
  }
}
