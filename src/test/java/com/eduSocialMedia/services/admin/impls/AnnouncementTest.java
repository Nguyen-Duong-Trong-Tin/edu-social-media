package com.eduSocialMedia.services.admin.impls;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.AdminTestBase;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.announcements.ActiveAnnouncementDto;
import com.eduSocialMedia.dtos.announcements.AnnouncementFindDto;
import com.eduSocialMedia.dtos.announcements.AnnouncementResponseDto;
import com.eduSocialMedia.dtos.announcements.AnnouncementSaveDto;
import com.eduSocialMedia.enums.AnnouncementLevelEnum;
import com.eduSocialMedia.enums.AnnouncementStatusEnum;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.repositories.AnnouncementRepository;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;
import com.eduSocialMedia.services.admin.AdminAnnouncementService;
import com.eduSocialMedia.services.client.ClientAnnouncementService;
import com.eduSocialMedia.utils.ActiveAnnouncementUtil;
import com.eduSocialMedia.utils.MeetingTimeUtil;

class AnnouncementTest extends AdminTestBase {
  @Autowired
  private AdminAnnouncementService announcementService;
  @Autowired
  private ClientAnnouncementService clientAnnouncementService;
  @Autowired
  private AnnouncementRepository announcementRepository;
  @Autowired
  private ActiveAnnouncementUtil activeAnnouncementUtil;
  @Autowired
  private MeetingTimeUtil meetingTimeUtil;

  private AccountEntity admin;
  private LocalDateTime now;

  @BeforeEach
  void setUp() {
    announcementRepository.deleteAll();
    activeAnnouncementUtil.evict();
    admin = loginAsAdmin(PermissionCode.MANAGE_ANNOUNCEMENTS);
    now = meetingTimeUtil.now().truncatedTo(ChronoUnit.SECONDS);
  }

  // What these tests saved is rolled back
  @AfterEach
  void forget() {
    activeAnnouncementUtil.evict();
  }

  @Test
  void statusFollowsTheClock() {
    assertThat(create("Sắp", now.plusHours(1), null).getStatus()).isEqualTo(AnnouncementStatusEnum.UPCOMING);
    assertThat(create("Mãi", now.minusHours(1), null).getStatus()).isEqualTo(AnnouncementStatusEnum.ACTIVE);
    assertThat(create("Đang", now.minusHours(1), now.plusHours(1)).getStatus())
        .isEqualTo(AnnouncementStatusEnum.ACTIVE);
    assertThat(create("Hết", now.minusHours(2), now.minusHours(1)).getStatus())
        .isEqualTo(AnnouncementStatusEnum.ENDED);
    assertThat(titles()).containsExactlyInAnyOrder("Mãi", "Đang");
  }

  @Test
  void showsAtMostThreeWarningsFirstThenTheNewest() {
    create("Cũ", now.minusDays(3), null);
    create("Vừa", now.minusDays(2), null);
    create("Mới", now.minusDays(1), null);
    data(announcementService.update(create("Cảnh báo", now.minusDays(4), null).getId(),
        form("Cảnh báo", now.minusDays(4), null).level(AnnouncementLevelEnum.WARNING).build()));
    data(announcementService.update(create("Ẩn", now.minusHours(1), null).getId(),
        form("Ẩn", now.minusHours(1), null).isActive(false).build()));

    assertThat(titles()).containsExactly("Cảnh báo", "Mới", "Vừa");
  }

  @Test
  void readsTheDatabaseAtMostOnceAMinute() {
    create("Một", now.minusHours(1), null);
    assertThat(titles()).containsExactly("Một");
    create("Hai", now.minusHours(1), null);

    assertThat(data(clientAnnouncementService.findActive())).extracting(ActiveAnnouncementDto::title)
        .containsExactly("Một");
    assertThat(titles()).containsExactlyInAnyOrder("Một", "Hai");
  }

  @Test
  void anUpdateReplacesEverythingAndSaysWhatChanged() {
    Long id = create("Bảo trì", now, now.plusHours(1)).getId();

    AnnouncementResponseDto updated = data(announcementService.update(id, form("Bảo trì", now, null).build()));
    data(announcementService.update(id, form("Bảo trì", now, null).build()));
    data(announcementService.update(id, form("Bảo trì", now, null).isActive(false).build()));
    data(announcementService.delete(id));

    assertThat(updated.getEndsAt()).isNull();
    assertThat(logsOf(admin)).extracting(AdminAuditLogEntity::getAction).containsExactlyInAnyOrder(
        AuditActionEnum.CREATE, AuditActionEnum.UPDATE, AuditActionEnum.HIDE, AuditActionEnum.DELETE);
    assertThat(logsOf(admin)).filteredOn(log -> log.getAction() == AuditActionEnum.UPDATE).singleElement()
        .satisfies(log -> assertThat(log.getDetail()).isEqualTo("endsAt"));
  }

  @Test
  void refusesWhatEndsBeforeItStartsAndWhatDoesNotExist() {
    assertError(announcementService.create(form("Sai", now, now).build()), 400, "END_BEFORE_START");
    Long id = create("Đúng", now, null).getId();
    assertError(announcementService.update(id, form("Sai", now, now.minusMinutes(1)).build()), 400,
        "END_BEFORE_START");
    assertNotFound(announcementService.update(-1L, form("Không có", now, null).build()), "Announcement not found");
    assertNotFound(announcementService.delete(-1L), "Announcement not found");
    assertNotFound(announcementService.findById(-1L), "Announcement not found");
  }

  @Test
  void searchesTheTitleAndTheContent() {
    create("Nghỉ lễ", now, null);
    create("Bảo trì", now, null);

    assertThat(data(announcementService.find(AnnouncementFindDto.builder().keyword("NGHỈ").build(),
        PageRequest.of(0, 10))).getItems()).singleElement()
        .satisfies(item -> assertThat(item.getTitle()).isEqualTo("Nghỉ lễ"));
    assertThat(data(announcementService.find(AnnouncementFindDto.builder().keyword("nội dung").build(),
        PageRequest.of(0, 10))).getItems()).hasSize(2);
  }

  private AnnouncementSaveDto.AnnouncementSaveDtoBuilder form(String title, LocalDateTime startsAt,
      LocalDateTime endsAt) {
    return AnnouncementSaveDto.builder().title(title).content("Nội dung").level(AnnouncementLevelEnum.INFO)
        .startsAt(startsAt).endsAt(endsAt);
  }

  private AnnouncementResponseDto create(String title, LocalDateTime startsAt, LocalDateTime endsAt) {
    ResponseEntity<ResponseDto<AnnouncementResponseDto>> response = announcementService
        .create(form(title, startsAt, endsAt).build());
    assertThat(response.getStatusCode().value()).isEqualTo(201);
    return response.getBody().getData();
  }

  // The tests never commit, which is when the cache is emptied
  private List<String> titles() {
    activeAnnouncementUtil.evict();
    return data(clientAnnouncementService.findActive()).stream().map(ActiveAnnouncementDto::title).toList();
  }
}
