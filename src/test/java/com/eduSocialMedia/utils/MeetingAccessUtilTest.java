package com.eduSocialMedia.utils;

import static com.eduSocialMedia.enums.MeetingAccessTypeEnum.OPEN;
import static com.eduSocialMedia.enums.MeetingAccessTypeEnum.TRUSTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.eduSocialMedia.enums.MeetingAccessTypeEnum;
import com.eduSocialMedia.enums.MeetingAdmissionStatusEnum;
import com.eduSocialMedia.enums.MeetingJoinModeEnum;
import com.eduSocialMedia.enums.MeetingParticipantRoleEnum;
import com.eduSocialMedia.enums.MeetingRoleEnum;
import com.eduSocialMedia.repositories.MeetingAdmissionRepository;
import com.eduSocialMedia.repositories.MeetingParticipantRepository;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.MeetingAdmissionEntity;
import com.eduSocialMedia.repositories.entities.MeetingEntity;
import com.eduSocialMedia.repositories.entities.MeetingParticipantEntity;
import com.eduSocialMedia.repositories.entities.MeetingSessionEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;

@ExtendWith(MockitoExtension.class)
class MeetingAccessUtilTest {
  private static final Long MEETING_ID = 12L;
  private static final Long GROUP_ID = 5L;
  private static final Long SESSION_ID = 44L;

  /** Everyone a test can act as. TEACHER and MEMBER belong to the group, so they are strangers when personal. */
  private enum Caller {
    HOST, CO_HOST, TEACHER, MEMBER, INVITEE, STRANGER;

    Long id() {
      return ordinal() + 1L;
    }
  }

  @Mock
  private MeetingParticipantRepository meetingParticipantRepository;
  @Mock
  private MeetingAdmissionRepository meetingAdmissionRepository;
  @Mock
  private GroupMembershipUtil groupMembershipUtil;

  private MeetingAccessUtil meetingAccessUtil;

  @BeforeEach
  void setUp() {
    this.meetingAccessUtil = new MeetingAccessUtil(meetingParticipantRepository, meetingAdmissionRepository,
        groupMembershipUtil);

    lenient().when(meetingParticipantRepository.existsByMeetingIdAndUserIdAndRoleIn(MEETING_ID, Caller.CO_HOST.id(),
        List.of(MeetingParticipantRoleEnum.CO_HOST))).thenReturn(true);
    lenient().when(meetingParticipantRepository.existsByMeetingIdAndUserIdAndRoleIn(MEETING_ID, Caller.INVITEE.id(),
        List.of(MeetingParticipantRoleEnum.INVITEE))).thenReturn(true);
    lenient().when(groupMembershipUtil.isManager(GROUP_ID, Caller.TEACHER.id())).thenReturn(true);
    lenient().when(groupMembershipUtil.isMember(GROUP_ID, Caller.TEACHER.id())).thenReturn(true);
    lenient().when(groupMembershipUtil.isMember(GROUP_ID, Caller.MEMBER.id())).thenReturn(true);
  }

  @ParameterizedTest
  @CsvSource({
      "HOST,     true,  HOST,        true",
      "CO_HOST,  true,  CO_HOST,     true",
      "TEACHER,  true,  CO_HOST,     true",
      "MEMBER,   true,  PARTICIPANT, true",
      "INVITEE,  true,  PARTICIPANT, true",
      "STRANGER, true,  PARTICIPANT, false",
      "HOST,     false, HOST,        true",
      "CO_HOST,  false, CO_HOST,     true",
      "TEACHER,  false, PARTICIPANT, false",
      "MEMBER,   false, PARTICIPANT, false",
      "INVITEE,  false, PARTICIPANT, true",
  })
  void resolvesRoleAndTrust(Caller caller, boolean inGroup, MeetingRoleEnum role, boolean trusted) {
    MeetingEntity meeting = meeting(TRUSTED, inGroup, false);

    assertThat(meetingAccessUtil.resolveRole(meeting, caller.id())).isEqualTo(role);
    assertThat(meetingAccessUtil.hasHostRights(meeting, caller.id())).isEqualTo(role != MeetingRoleEnum.PARTICIPANT);
    assertThat(meetingAccessUtil.isTrusted(meeting, caller.id())).isEqualTo(trusted);
  }

  @ParameterizedTest
  @CsvSource({
      // caller, access type, live, host must join first, expected
      "HOST,     RESTRICTED, false, true,  DIRECT",
      "CO_HOST,  RESTRICTED, false, true,  DIRECT",
      "TEACHER,  RESTRICTED, false, true,  DIRECT",
      "STRANGER, OPEN,       true,  true,  DIRECT",
      "STRANGER, OPEN,       false, false, DIRECT",
      "STRANGER, OPEN,       false, true,  WAIT_FOR_HOST",
      "MEMBER,   TRUSTED,    true,  true,  DIRECT",
      "MEMBER,   TRUSTED,    false, false, DIRECT",
      "MEMBER,   TRUSTED,    false, true,  WAIT_FOR_HOST",
      "INVITEE,  TRUSTED,    true,  false, DIRECT",
      "STRANGER, TRUSTED,    true,  false, ASK",
      "STRANGER, TRUSTED,    true,  true,  ASK",
      "STRANGER, TRUSTED,    false, false, WAIT_FOR_HOST",
      "MEMBER,   RESTRICTED, true,  false, DIRECT",
      "INVITEE,  RESTRICTED, false, false, DIRECT",
      "STRANGER, RESTRICTED, true,  false, DENIED",
      "STRANGER, RESTRICTED, false, false, DENIED",
      "STRANGER, RESTRICTED, false, true,  WAIT_FOR_HOST",
  })
  void resolvesJoinModeWithoutAdmission(Caller caller, MeetingAccessTypeEnum accessType, boolean live,
      boolean hostMustJoinFirst, MeetingJoinModeEnum expected) {
    MeetingEntity meeting = meeting(accessType, true, hostMustJoinFirst);

    assertThat(meetingAccessUtil.resolveJoinMode(meeting, caller.id(), live ? session() : null)).isEqualTo(expected);
  }

  @ParameterizedTest
  @CsvSource({
      // caller, access type, admission, request count, expected
      "STRANGER, TRUSTED,    ADMITTED, 1, DIRECT",
      "STRANGER, RESTRICTED, ADMITTED, 3, DIRECT",
      "STRANGER, TRUSTED,    PENDING,  1, ASK",
      "STRANGER, TRUSTED,    DENIED,   2, ASK",
      "STRANGER, TRUSTED,    DENIED,   3, DENIED",
      "STRANGER, OPEN,       REMOVED,  0, ASK",
      "STRANGER, OPEN,       REMOVED,  3, DENIED",
      "MEMBER,   TRUSTED,    REMOVED,  0, ASK",
      "MEMBER,   RESTRICTED, REMOVED,  0, DENIED",
      "INVITEE,  RESTRICTED, DENIED,   1, DENIED",
      "CO_HOST,  TRUSTED,    REMOVED,  3, DIRECT",
  })
  void resolvesJoinModeWithAdmission(Caller caller, MeetingAccessTypeEnum accessType,
      MeetingAdmissionStatusEnum status, int requestCount, MeetingJoinModeEnum expected) {
    lenient().when(meetingAdmissionRepository.findBySessionIdAndUserId(SESSION_ID, caller.id()))
        .thenReturn(Optional.of(MeetingAdmissionEntity.builder().status(status).requestCount(requestCount).build()));

    assertThat(meetingAccessUtil.resolveJoinMode(meeting(accessType, true, true), caller.id(), session()))
        .isEqualTo(expected);
  }

  @Test
  void hostUserIdsAreMergedWithoutDuplicates() {
    lenient().when(meetingParticipantRepository.findAllByMeetingIdAndRole(MEETING_ID,
        MeetingParticipantRoleEnum.CO_HOST)).thenReturn(List.of(participant(2L), participant(3L)));
    lenient().when(groupMembershipUtil.findManagerIds(GROUP_ID)).thenReturn(List.of(1L, 3L, 9L));

    assertThat(meetingAccessUtil.findHostUserIds(meeting(TRUSTED, true, false))).containsExactly(1L, 2L, 3L, 9L);
    assertThat(meetingAccessUtil.findHostUserIds(meeting(TRUSTED, false, false))).containsExactly(1L, 2L, 3L);
  }

  @Test
  void audienceIsTheGroupOrThePeopleOfAPersonalMeeting() {
    lenient().when(groupMembershipUtil.findMemberIds(GROUP_ID)).thenReturn(List.of(1L, 7L, 8L));
    lenient().when(meetingParticipantRepository.findAllByMeetingId(MEETING_ID))
        .thenReturn(List.of(participant(1L), participant(2L), participant(5L)));

    assertThat(meetingAccessUtil.findAudienceUserIds(meeting(TRUSTED, true, false))).containsExactly(1L, 7L, 8L);
    assertThat(meetingAccessUtil.findAudienceUserIds(meeting(TRUSTED, false, false))).containsExactly(1L, 2L, 5L);
  }

  @Test
  void publishSourcesFollowTheSettingsForParticipantsOnly() {
    MeetingEntity meeting = meeting(OPEN, false, false);
    String[] all = { "camera", "microphone", "screen_share", "screen_share_audio" };
    assertThat(meetingAccessUtil.publishSources(meeting, MeetingRoleEnum.PARTICIPANT)).containsExactly(all);

    meeting.setAllowScreenShare(false);
    assertThat(meetingAccessUtil.publishSources(meeting, MeetingRoleEnum.PARTICIPANT))
        .containsExactly("camera", "microphone");

    meeting.setAllowCamera(false);
    meeting.setAllowMicrophone(false);
    assertThat(meetingAccessUtil.publishSources(meeting, MeetingRoleEnum.PARTICIPANT)).isEmpty();
    assertThat(meetingAccessUtil.publishSources(meeting, MeetingRoleEnum.CO_HOST)).containsExactly(all);
    assertThat(meetingAccessUtil.publishSources(meeting, MeetingRoleEnum.HOST)).containsExactly(all);
  }

  private static MeetingEntity meeting(MeetingAccessTypeEnum accessType, boolean inGroup, boolean hostMustJoinFirst) {
    return MeetingEntity.builder()
        .id(MEETING_ID)
        .host(user(Caller.HOST.id()))
        .group(inGroup ? GroupEntity.builder().id(GROUP_ID).build() : null)
        .accessType(accessType)
        .hostMustJoinFirst(hostMustJoinFirst)
        .build();
  }

  private static MeetingSessionEntity session() {
    return MeetingSessionEntity.builder().id(SESSION_ID).build();
  }

  private static MeetingParticipantEntity participant(Long userId) {
    return MeetingParticipantEntity.builder().user(user(userId)).build();
  }

  private static UserEntity user(Long id) {
    return UserEntity.builder().id(id).build();
  }

  @ParameterizedTest
  @CsvSource({
      // caller, access type, refused or removed before, expected
      "MEMBER,   TRUSTED,    true,  ASK",
      "STRANGER, OPEN,       true,  ASK",
      "MEMBER,   RESTRICTED, true,  DENIED",
      "INVITEE,  TRUSTED,    false, DIRECT",
  })
  void askingAgainAfterARefusalNeverOpensTheDoor(Caller caller, MeetingAccessTypeEnum accessType, boolean refused,
      MeetingJoinModeEnum expected) {
    lenient().when(meetingAdmissionRepository.findBySessionIdAndUserId(SESSION_ID, caller.id()))
        .thenReturn(Optional.of(MeetingAdmissionEntity.builder().status(MeetingAdmissionStatusEnum.PENDING)
            .requestCount(1).resolvedAt(refused ? LocalDateTime.of(2026, 12, 20, 19, 0) : null).build()));

    assertThat(meetingAccessUtil.resolveJoinMode(meeting(accessType, true, false), caller.id(), session()))
        .isEqualTo(expected);
  }

  @ParameterizedTest
  @CsvSource({
      // actor, target, may mute and lower the hand, may remove
      "HOST,        HOST,        true,  false",
      "HOST,        CO_HOST,     true,  true",
      "HOST,        PARTICIPANT, true,  true",
      "CO_HOST,     HOST,        false, false",
      "CO_HOST,     CO_HOST,     true,  false",
      "CO_HOST,     PARTICIPANT, true,  true",
      "PARTICIPANT, HOST,        false, false",
      "PARTICIPANT, CO_HOST,     false, false",
      "PARTICIPANT, PARTICIPANT, false, false",
  })
  void decidesWhoActsOnWhom(MeetingRoleEnum actor, MeetingRoleEnum target, boolean canModerate, boolean canRemove) {
    assertThat(meetingAccessUtil.canModerate(actor, target)).isEqualTo(canModerate);
    assertThat(meetingAccessUtil.canRemove(actor, target)).isEqualTo(canRemove);
  }

  @ParameterizedTest
  @CsvSource({
      // caller, admission, decided before, expected
      "MEMBER,  REMOVED,  true,  true",
      "MEMBER,  DENIED,   true,  true",
      "MEMBER,  PENDING,  true,  true",
      "MEMBER,  PENDING,  false, false",
      "MEMBER,  ADMITTED, true,  false",
      "CO_HOST, REMOVED,  true,  false",
  })
  void knowsWhoWasRefused(Caller caller, MeetingAdmissionStatusEnum status, boolean decided, boolean expected) {
    lenient().when(meetingAdmissionRepository.findBySessionIdAndUserId(SESSION_ID, caller.id()))
        .thenReturn(Optional.of(MeetingAdmissionEntity.builder().status(status)
            .resolvedAt(decided ? LocalDateTime.of(2026, 12, 20, 19, 0) : null).build()));

    assertThat(meetingAccessUtil.isRefused(meeting(TRUSTED, true, false), caller.id(), SESSION_ID))
        .isEqualTo(expected);
  }
}
