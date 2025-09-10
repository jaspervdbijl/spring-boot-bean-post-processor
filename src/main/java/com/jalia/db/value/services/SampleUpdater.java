package com.jalia.db.value.services;

import com.jalia.db.value.repository.SysConfigRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

@Component
@Slf4j
public class SampleUpdater {

  private final SysConfigRepository sysConfigRepository;

  public SampleUpdater(SysConfigRepository sysConfigRepository) {
    this.sysConfigRepository = sysConfigRepository;
  }

  @Scheduled(fixedDelay = 10000)
  public void refreshCachedValues() {
    var exampleValue = Math.round(Math.random() * 1000) + "";
    var config = sysConfigRepository.findById("example");
    Assert.isTrue(config.isPresent(), "Config value not found: example");
    config.get().setConfigValue(exampleValue);
    sysConfigRepository.save(config.get());

    log.info("Updated sysconfig value to: {}", exampleValue);
  }
}
