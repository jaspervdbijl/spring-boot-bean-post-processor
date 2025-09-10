package com.jalia.db.value.services;

import com.jalia.db.value.services.processing.DbValue;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class ExampleService {

  @DbValue("${example:01}")
  private String sysconfigValue;

  @Scheduled(fixedDelay = 2000)
  public void refreshCachedValues() {
    log.info("Sysconfig value: {}", sysconfigValue);
  }
}
