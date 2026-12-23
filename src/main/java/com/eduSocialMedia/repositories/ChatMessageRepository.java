package com.eduSocialMedia.repositories;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.eduSocialMedia.enums.ChatRoomTypeEnum;
import com.eduSocialMedia.repositories.customs.ChatMessageRepositoryCustom;
import com.eduSocialMedia.repositories.entities.ChatMessageEntity;

public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, Long>, JpaSpecificationExecutor<ChatMessageEntity>, ChatMessageRepositoryCustom {
  Optional<ChatMessageEntity> findByIdAndIsDeletedFalseAndChatRoomType(Long id, ChatRoomTypeEnum type);

  // Every response names the author
  @Override
  @EntityGraph(attributePaths = { "user", "chatRoom" })
  Page<ChatMessageEntity> findAll(Specification<ChatMessageEntity> spec, Pageable pageable);
}
