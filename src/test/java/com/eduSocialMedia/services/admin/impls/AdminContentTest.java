package com.eduSocialMedia.services.admin.impls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;

import com.eduSocialMedia.AdminTestBase;
import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.BulkFailureDto;
import com.eduSocialMedia.dtos.ContentBulkDto;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.chatMessages.ChatMessageFindDto;
import com.eduSocialMedia.dtos.chatRooms.ChatRoomUpdateDto;
import com.eduSocialMedia.dtos.groupMembers.AdminGroupMemberResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberFindDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberResponseDto;
import com.eduSocialMedia.dtos.groupMembers.GroupMemberUpdateDto;
import com.eduSocialMedia.dtos.groups.GroupFindDto;
import com.eduSocialMedia.dtos.trash.TrashItemDto;
import com.eduSocialMedia.enums.AuditActionEnum;
import com.eduSocialMedia.enums.ChatRoomTypeEnum;
import com.eduSocialMedia.enums.ContentBulkActionEnum;
import com.eduSocialMedia.enums.GroupMemberRoleEnum;
import com.eduSocialMedia.enums.GroupMemberStatusEnum;
import com.eduSocialMedia.enums.TrashTypeEnum;
import com.eduSocialMedia.enums.UserArticleStatusEnum;
import com.eduSocialMedia.exceptions.ForbiddenException;
import com.eduSocialMedia.repositories.ChatMessageRepository;
import com.eduSocialMedia.repositories.ChatRoomRepository;
import com.eduSocialMedia.repositories.GroupArticleRepository;
import com.eduSocialMedia.repositories.GroupMemberRepository;
import com.eduSocialMedia.repositories.UserArticleRepository;
import com.eduSocialMedia.repositories.entities.AccountEntity;
import com.eduSocialMedia.repositories.entities.AdminAuditLogEntity;
import com.eduSocialMedia.repositories.entities.ChatMessageEntity;
import com.eduSocialMedia.repositories.entities.ChatRoomEntity;
import com.eduSocialMedia.repositories.entities.GroupArticleEntity;
import com.eduSocialMedia.repositories.entities.GroupEntity;
import com.eduSocialMedia.repositories.entities.GroupMemberEntity;
import com.eduSocialMedia.repositories.entities.UserArticleEntity;
import com.eduSocialMedia.repositories.entities.UserEntity;
import com.eduSocialMedia.services.admin.AdminChatMessageService;
import com.eduSocialMedia.services.admin.AdminChatRoomService;
import com.eduSocialMedia.services.admin.AdminGroupArticleService;
import com.eduSocialMedia.services.admin.AdminGroupMemberService;
import com.eduSocialMedia.services.admin.AdminGroupService;
import com.eduSocialMedia.services.admin.AdminGroupTopicService;
import com.eduSocialMedia.services.admin.AdminTrashService;
import com.eduSocialMedia.services.admin.AdminUserArticleService;
import com.eduSocialMedia.services.admin.AdminUserService;
import com.eduSocialMedia.services.client.ClientUserArticleService;

class AdminContentTest extends AdminTestBase {
  private static final PageRequest PAGE = PageRequest.of(0, 50);

  @Autowired
  private GroupMemberRepository groupMemberRepository;
  @Autowired
  private GroupArticleRepository groupArticleRepository;
  @Autowired
  private UserArticleRepository userArticleRepository;
  @Autowired
  private ChatRoomRepository chatRoomRepository;
  @Autowired
  private ChatMessageRepository chatMessageRepository;
  @Autowired
  private AdminGroupMemberService memberService;
  @Autowired
  private AdminGroupService groupService;
  @Autowired
  private AdminGroupTopicService topicService;
  @Autowired
  private AdminGroupArticleService groupArticleService;
  @Autowired
  private AdminUserArticleService articleService;
  @Autowired
  private AdminUserService userService;
  @Autowired
  private AdminTrashService trashService;
  @Autowired
  private AdminChatMessageService messageService;
  @Autowired
  private AdminChatRoomService roomService;
  @Autowired
  private ClientUserArticleService clientArticleService;

  private AccountEntity admin;
  private UserEntity an;
  private UserEntity binh;
  private GroupEntity group;

  @BeforeEach
  void setUp() {
    permission(PermissionCode.EDIT_POST);
    permission(PermissionCode.DELETE_POST);
    permission(PermissionCode.EDIT_GROUPS);
    permission(PermissionCode.DELETE_GROUPS);
    admin = loginAsAdmin();
    an = createUser("An");
    binh = createUser("Bình");
    group = createGroup("Nhóm " + UUID.randomUUID());
  }

  @Test
  void aGroupKeepsAtLeastOneOwner() {
    join(an, GroupMemberRoleEnum.OWNER, GroupMemberStatusEnum.APPROVED);
    // Not an owner yet
    join(binh, GroupMemberRoleEnum.OWNER, GroupMemberStatusEnum.PENDING);

    assertError(changeRole(an, GroupMemberRoleEnum.MEMBER), 409, "LAST_OWNER");
    assertError(memberService.delete(group.getId(), an.getId()), 409, "LAST_OWNER");
    assertThat(data(changeRole(an, GroupMemberRoleEnum.OWNER)).getRole()).isEqualTo(GroupMemberRoleEnum.OWNER);
    assertThat(logsOf(admin)).isEmpty();

    data(memberService.approve(group.getId(), binh.getId()));
    data(changeRole(an, GroupMemberRoleEnum.MEMBER));
    assertError(memberService.delete(group.getId(), binh.getId()), 409, "LAST_OWNER");
    data(memberService.delete(group.getId(), an.getId()));
  }

  @Test
  void groupsWhereSomebodyWaitsCanBeFound() {
    GroupFindDto waiting = GroupFindDto.builder().hasPendingMembers(true).name(group.getName()).build();
    join(an, GroupMemberRoleEnum.OWNER, GroupMemberStatusEnum.APPROVED);
    assertThat(data(groupService.find(waiting, PAGE)).getItems()).isEmpty();

    join(binh, GroupMemberRoleEnum.MEMBER, GroupMemberStatusEnum.PENDING);
    assertThat(data(groupService.find(waiting, PAGE)).getItems()).singleElement()
        .satisfies(item -> assertThat(item.getId()).isEqualTo(group.getId()));
  }

  @Test
  void aTopicStaysWhileAGroupHasItEvenInTheTrash() {
    Long topicId = group.getGroupTopic().getId();
    assertError(topicService.delete(topicId), 409, "TOPIC_IN_USE");
    data(groupService.delete(group.getId()));
    assertError(topicService.delete(topicId), 409, "TOPIC_IN_USE");

    group.setGroupTopic(createGroup("Nhóm khác").getGroupTopic());
    groupRepository.saveAndFlush(group);
    data(topicService.delete(topicId));
    assertThat(groupTopicRepository.existsById(topicId)).isFalse();
  }

  @Test
  void approvingLetsSomebodyInOnce() {
    join(an, GroupMemberRoleEnum.MEMBER, GroupMemberStatusEnum.PENDING);

    assertThat(data(memberService.approve(group.getId(), an.getId())).getStatus())
        .isEqualTo(GroupMemberStatusEnum.APPROVED);
    data(memberService.approve(group.getId(), an.getId()));

    assertThat(logsOf(admin)).singleElement().extracting(AdminAuditLogEntity::getDetail)
        .isEqualTo("PENDING → APPROVED");
    assertNotFound(memberService.approve(group.getId(), binh.getId()), "Group member not found");
    assertNotFound(memberService.approve(-1L, an.getId()), "Group not found");
  }

  @Test
  void thePageOfMembersIsFilteredWithThoseWaitingFirst() {
    join(an, GroupMemberRoleEnum.MEMBER, GroupMemberStatusEnum.APPROVED);
    join(binh, GroupMemberRoleEnum.OWNER, GroupMemberStatusEnum.APPROVED);
    UserEntity chi = createUser("Chi_%");
    join(chi, GroupMemberRoleEnum.MEMBER, GroupMemberStatusEnum.PENDING);

    assertThat(members(new GroupMemberFindDto())).containsExactly(chi.getId(), binh.getId(), an.getId());
    assertThat(members(GroupMemberFindDto.builder().keyword("_%").build())).containsExactly(chi.getId());
    assertThat(members(GroupMemberFindDto.builder().keyword(an.getEmail()).build())).containsExactly(an.getId());
    assertThat(members(GroupMemberFindDto.builder().role(GroupMemberRoleEnum.OWNER).build()))
        .containsExactly(binh.getId());
    assertThat(members(GroupMemberFindDto.builder().status(GroupMemberStatusEnum.PENDING).build()))
        .containsExactly(chi.getId());

    var summary = data(groupService.findSummary(group.getId()));
    assertThat(summary.getMemberCount()).isEqualTo(2);
    assertThat(summary.getPendingMemberCount()).isEqualTo(1);
    assertThat(summary.getArticleCount()).isZero();
  }

  @Test
  void bulkActionsAreLoggedOneByOne() {
    UserArticleEntity first = article(an, "Một");
    UserArticleEntity second = article(an, "Hai");

    var result = data(articleService.bulk(new ContentBulkDto(List.of(first.getId(), -1L, second.getId()),
        ContentBulkActionEnum.DELETE)));

    assertThat(result.getSucceeded()).isEqualTo(2);
    assertThat(result.getFailed()).containsExactly(new BulkFailureDto(-1L, "NOT_FOUND"));
    assertThat(logsOf(admin)).hasSize(2);

    loginAsAdmin(PermissionCode.EDIT_POST, PermissionCode.EDIT_GROUPS);
    ContentBulkDto delete = new ContentBulkDto(List.of(1L), ContentBulkActionEnum.DELETE);
    assertThatThrownBy(() -> articleService.bulk(delete)).isInstanceOf(ForbiddenException.class);
    assertThatThrownBy(() -> groupArticleService.bulk(delete)).isInstanceOf(ForbiddenException.class);
  }

  @Test
  void whatAnAdminDeletedComesBackAsItWas() {
    UserArticleEntity article = article(an, "Nội dung 100%");
    article.setIsActive(false);
    data(articleService.delete(article.getId()));

    assertThat(trash(TrashTypeEnum.USER_ARTICLE, "100%")).singleElement().satisfies(item -> {
      assertThat(item.getId()).isEqualTo(article.getId());
      assertThat(item.getDeletedByName()).isEqualTo(admin.getFullName());
      assertThat(item.getDeletedAt()).isNotNull();
    });
    data(trashService.restore(TrashTypeEnum.USER_ARTICLE, article.getId()));

    assertThat(article.getIsDeleted()).isFalse();
    assertThat(article.getIsActive()).isFalse();
    assertThat(article.getDeletedAt()).isNull();
    assertThat(article.getDeletedByAccountId()).isNull();
    assertThat(trash(TrashTypeEnum.USER_ARTICLE, "100%")).isEmpty();
    assertThat(logsOf(admin)).extracting(AdminAuditLogEntity::getAction)
        .containsExactlyInAnyOrder(AuditActionEnum.DELETE, AuditActionEnum.RESTORE);
    assertNotFound(trashService.restore(TrashTypeEnum.USER_ARTICLE, article.getId()), "Item not found in the trash");
  }

  @Test
  void whatUsersDeletedThemselvesStaysDeleted() {
    UserArticleEntity article = article(an, "Tự xoá");
    data(clientArticleService.delete(article.getId(), an));

    assertThat(trash(TrashTypeEnum.USER_ARTICLE, "Tự xoá")).isEmpty();
    assertNotFound(trashService.restore(TrashTypeEnum.USER_ARTICLE, article.getId()), "Item not found in the trash");
  }

  @Test
  void theParentComesBackFirst() {
    GroupArticleEntity groupArticle = groupArticleRepository.saveAndFlush(GroupArticleEntity.builder().name("Bài")
        .slug(UUID.randomUUID().toString()).group(group).author(an).build());
    UserArticleEntity article = article(an, "Của An");
    data(groupArticleService.delete(groupArticle.getId()));
    data(groupService.delete(group.getId()));
    data(articleService.delete(article.getId()));
    data(userService.delete(an.getId()));

    assertError(trashService.restore(TrashTypeEnum.GROUP_ARTICLE, groupArticle.getId()), 409,
        "Hãy khôi phục nhóm trước");
    assertError(trashService.restore(TrashTypeEnum.USER_ARTICLE, article.getId()), 409,
        "Hãy khôi phục người dùng trước");
    data(trashService.restore(TrashTypeEnum.GROUP, group.getId()));
    data(trashService.restore(TrashTypeEnum.GROUP_ARTICLE, groupArticle.getId()));
    data(trashService.restore(TrashTypeEnum.USER, an.getId()));
    data(trashService.restore(TrashTypeEnum.USER_ARTICLE, article.getId()));
  }

  @Test
  void aGroupWhoseNameWasTakenDoesNotComeBack() {
    data(groupService.delete(group.getId()));
    createGroup(group.getName());

    assertError(trashService.restore(TrashTypeEnum.GROUP, group.getId()), 409,
        "Đã có nhóm khác trùng tên. Hãy đổi tên nhóm đó trước");
  }

  @Test
  void messagesBetweenFriendsStayPrivate() {
    ChatRoomEntity friends = room(ChatRoomTypeEnum.FRIEND);
    ChatMessageEntity secret = message(friends);
    ChatRoomEntity groupRoom = room(ChatRoomTypeEnum.GROUP);
    ChatMessageEntity open = message(groupRoom);

    assertThat(data(messageService.find(ChatMessageFindDto.builder().userId(an.getId()).build(), PAGE)).getItems())
        .singleElement().satisfies(item -> {
          assertThat(item.getId()).isEqualTo(open.getId());
          assertThat(item.getUserFullName()).isEqualTo("An");
        });
    assertNotFound(messageService.findById(secret.getId()), "Chat message not found");
    assertNotFound(messageService.delete(secret.getId()), "Chat message not found");
    assertError(roomService.update(friends.getId(), ChatRoomUpdateDto.builder().type(ChatRoomTypeEnum.GROUP).build()),
        409, "The type of a chat room cannot be changed");
    data(messageService.delete(open.getId()));
  }

  private ResponseEntity<ResponseDto<GroupMemberResponseDto>> changeRole(UserEntity user, GroupMemberRoleEnum role) {
    return memberService.update(group.getId(), user.getId(), new GroupMemberUpdateDto(role));
  }

  private List<Long> members(GroupMemberFindDto query) {
    return data(memberService.findPage(group.getId(), query, PAGE)).getItems().stream()
        .map(AdminGroupMemberResponseDto::getUserId).toList();
  }

  private List<TrashItemDto> trash(TrashTypeEnum type, String keyword) {
    return data(trashService.find(type, keyword, PAGE)).getItems();
  }

  private void join(UserEntity user, GroupMemberRoleEnum role, GroupMemberStatusEnum status) {
    groupMemberRepository.saveAndFlush(
        GroupMemberEntity.builder().group(group).user(user).role(role).status(status).build());
  }

  private UserArticleEntity article(UserEntity user, String content) {
    return userArticleRepository.saveAndFlush(UserArticleEntity.builder().content(content)
        .status(UserArticleStatusEnum.PUBLIC).user(user).build());
  }

  private ChatRoomEntity room(ChatRoomTypeEnum type) {
    return chatRoomRepository.saveAndFlush(ChatRoomEntity.builder().name("Phòng").slug(UUID.randomUUID().toString())
        .type(type).build());
  }

  private ChatMessageEntity message(ChatRoomEntity room) {
    return chatMessageRepository.saveAndFlush(ChatMessageEntity.builder().content("Riêng").user(an).chatRoom(room)
        .build());
  }
}
