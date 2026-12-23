package com.eduSocialMedia.services.admin.impls;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.eduSocialMedia.contants.PermissionCode;
import com.eduSocialMedia.dtos.ResponseDto;
import com.eduSocialMedia.dtos.search.SearchResultDto;
import com.eduSocialMedia.enums.SearchTypeEnum;
import com.eduSocialMedia.repositories.GroupRepository;
import com.eduSocialMedia.repositories.MeetingRepository;
import com.eduSocialMedia.repositories.UserRepository;
import com.eduSocialMedia.services.admin.AdminSearchService;
import com.eduSocialMedia.utils.CurrentAccountUtil;
import com.eduSocialMedia.utils.QueryUtil;

@Service
public class AdminSearchServiceImpl implements AdminSearchService {
  private static final int MIN_LENGTH = 2;
  private static final Limit MAX_PER_TYPE = Limit.of(5);

  private final UserRepository userRepository;
  private final GroupRepository groupRepository;
  private final MeetingRepository meetingRepository;
  private final CurrentAccountUtil currentAccountUtil;

  AdminSearchServiceImpl(UserRepository userRepository, GroupRepository groupRepository,
      MeetingRepository meetingRepository, CurrentAccountUtil currentAccountUtil) {
    this.userRepository = userRepository;
    this.groupRepository = groupRepository;
    this.meetingRepository = meetingRepository;
    this.currentAccountUtil = currentAccountUtil;
  }

  @Override
  @Transactional(readOnly = true)
  public ResponseEntity<ResponseDto<List<SearchResultDto>>> search(String q) {
    if (q == null || q.trim().length() < MIN_LENGTH) {
      return ResponseDto.success(List.of());
    }

    String pattern = QueryUtil.containsPattern(q);
    List<SearchResultDto> results = new ArrayList<>();
    if (this.currentAccountUtil.has(PermissionCode.VIEW_USERS)) {
      this.userRepository.searchForAdmin(pattern, MAX_PER_TYPE).forEach(user -> results.add(new SearchResultDto(
          SearchTypeEnum.USER, user.getId(), user.getFullName(), user.getEmail(), user.getAvatar())));
    }
    if (this.currentAccountUtil.has(PermissionCode.VIEW_GROUPS)) {
      this.groupRepository.searchForAdmin(pattern, MAX_PER_TYPE).forEach(group -> results.add(new SearchResultDto(
          SearchTypeEnum.GROUP, group.getId(), group.getName(), group.getGroupTopic().getName(), group.getAvatar())));
    }
    if (this.currentAccountUtil.has(PermissionCode.VIEW_MEETINGS)) {
      this.meetingRepository.searchForAdmin(pattern, MAX_PER_TYPE).forEach(meeting -> results.add(new SearchResultDto(
          SearchTypeEnum.MEETING, meeting.getId(), meeting.getTitle(), meeting.getCode(), null)));
    }
    return ResponseDto.success(results);
  }
}
