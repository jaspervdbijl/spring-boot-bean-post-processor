package com.jalia.db.value.services.processing;

import java.lang.annotation.*;

@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DbValue {
  String value();
}
