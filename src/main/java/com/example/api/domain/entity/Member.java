package com.example.api.domain.entity;

import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * 회원 엔티티
 */
@Getter
@ToString(exclude = "password")
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table("app_member")
public class Member {

  @Id
  private Long id;

  @Column("email")
  private String email;

  @Column("password")
  private String password;

  @Column("name")
  private String name;

  @Column("is_deleted")
  private Boolean isDeleted;

  @CreatedBy
  @Column("created_by")
  private String createdBy;

  @CreatedDate
  @Column("created_ts")
  private LocalDateTime createdTs;

  @LastModifiedBy
  @Column("modified_by")
  private String modifiedBy;

  @LastModifiedDate
  @Column("modified_ts")
  private LocalDateTime modifiedTs;

  /**
   * 신규 회원 생성용 정적 팩토리
   *
   * @param email           이메일
   * @param hashedPassword  BCrypt 해시된 비밀번호
   * @param name            이름
   * @return 회원 엔티티 (저장 전)
   */
  public static Member of(String email, String hashedPassword, String name) {
    return Member.builder()
        .email(email)
        .password(hashedPassword)
        .name(name)
        .isDeleted(Boolean.FALSE)
        .build();
  }
}
