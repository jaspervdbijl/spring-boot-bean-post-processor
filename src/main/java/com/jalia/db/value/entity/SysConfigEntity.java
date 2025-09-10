package com.jalia.db.value.entity;


import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Entity
@Table(name = "sysconfig")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SysConfigEntity {

  @Id
  @Column(length = 100, name = "config_name")
  private String configName;

  @Column(length = 250, name = "config_value")
  private String configValue;
}
