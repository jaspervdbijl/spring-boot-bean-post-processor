# Creating a Spring Bean Post Processor for Database-Driven Configuration

In modern Spring Boot applications, managing configuration values dynamically is a common requirement. While Spring’s `@Value` annotation is powerful for injecting static configuration from properties files, it lacks the ability to fetch values dynamically from a database. In this blog post, we’ll explore how to create a **Spring Bean Post Processor** that retrieves configuration values from a database and updates them at runtime. This approach is ideal for scenarios where configuration needs to be centrally managed and updated without restarting the application.

This tutorial will walk you through a Spring Boot implementation that uses a custom annotation (`@DbValue`) and a `BeanPostProcessor` to inject database-driven configuration values into your beans, with periodic updates for dynamic behavior. We’ll also link this to our new website, [Jalia](https://jalia.co.za), where you can explore more advanced Spring Boot tutorials and tools to enhance your development workflow.

## Why Use a Database for Configuration?

Storing configuration in a database offers several advantages:
- **Centralized Management**: Store all configurations in a single place, accessible by multiple services.
- **Dynamic Updates**: Update configuration values at runtime without redeploying the application.
- **Auditability**: Track changes to configuration values over time.
- **Security**: Store sensitive configurations securely in a database with proper access controls.

Our solution leverages Spring’s `BeanPostProcessor` to inject database values into fields annotated with `@DbValue`, and a scheduled task ensures these values are refreshed periodically.

## Project Overview

We’ll create a Spring Boot application that:
1. Defines a database table (`sysconfig`) to store configuration key-value pairs.
2. Uses a custom `@DbValue` annotation to mark fields that should receive database-driven values.
3. Implements a `BeanPostProcessor` to inject and update these values.
4. Includes a sample service to demonstrate dynamic updates.

The complete source code is available on [GitHub](https://github.com/jaspervdbijl/spring-boot-bean-post-processor). For more Spring Boot resources, check out [Jalia](https://jalia.co.za).

## Prerequisites

Before diving in, ensure you have:
- Java 17 or later
- Maven or Gradle
- A basic understanding of Spring Boot and JPA
- An H2 database (or any other database of your choice)

## Step 1: Setting Up the Database Entity

We start by defining a JPA entity to represent our configuration table.

```java
package com.jalia.db.value.entity;

import jakarta.persistence.*;
import lombok.*;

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
```

This entity maps to a `sysconfig` table with two columns: `config_name` (the key) and `config_value` (the value).

## Step 2: Creating the Repository

Next, we create a Spring Data JPA repository to interact with the `sysconfig` table.

```java
package com.jalia.db.value.repository;

import com.jalia.db.value.entity.SysConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SysConfigRepository extends JpaRepository<SysConfigEntity, String> {
}
```

This repository provides standard CRUD operations for `SysConfigEntity`.

## Step 3: Defining the Custom Annotation

We create a custom annotation, `@DbValue`, to mark fields that should be injected with database values.

```java
package com.jalia.db.value.services.processing;

import java.lang.annotation.*;

@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DbValue {
  String value();
}
```

The annotation accepts a string value (e.g., `${example:01}`) that specifies the configuration key and an optional default value.

## Step 4: Implementing the Bean Post Processor

The `DbValueProcessor` class is the core of our solution. It implements `BeanPostProcessor` to inject database values into annotated fields and uses a scheduled task to refresh these values periodically.

```java
package com.jalia.db.value.services.processing;

import com.jalia.db.value.entity.SysConfigEntity;
import com.jalia.db.value.repository.SysConfigRepository;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Scope;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import org.springframework.util.ReflectionUtils;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
public class DbValueProcessor implements BeanPostProcessor {

  private SysConfigRepository sysConfigRepository;
  private Map<Object, Field> beans = new HashMap<>();

  public DbValueProcessor(SysConfigRepository sysConfigRepository) {
    this.sysConfigRepository = sysConfigRepository;
  }

  private Optional<String> getDefault(String value) {
    return Optional.ofNullable(value.contains(":") ? value.substring(value.indexOf(":") + 1) : null);
  }

  private String getConfigFromDB(String name, Optional<String> defValue) {
    Optional<SysConfigEntity> sysConfig = sysConfigRepository.findById(name);
    Assert.isTrue(sysConfig.isPresent() || defValue.isPresent(), "Config value not found: " + name);
    if (sysConfig.isEmpty()) {
      sysConfig = Optional.of(SysConfigEntity.builder().configName(name).configValue(defValue.get()).build());
      sysConfigRepository.save(sysConfig.get());
    }
    return sysConfig.get().getConfigValue();
  }

  @SneakyThrows
  private Object getValue(Object bean, Field field) {
    DbValue dbValue = field.getAnnotation(DbValue.class);
    String value = dbValue.value().replace("${", "").replace("}", "");
    String name = value.contains(":") ? value.substring(0, value.indexOf(":")) : value;

    String sysValue = getConfigFromDB(name, getDefault(value));

    return String.class.equals(field.getType()) ? sysValue
        : field.getType().getMethod("valueOf", String.class).invoke(bean, sysValue);
  }

  @Override
  public Object postProcessBeforeInitialization(final Object bean, String beanName) throws BeansException {
    ReflectionUtils.doWithFields(bean.getClass(), field -> {
      if (field.getAnnotation(DbValue.class) != null) {
        field.setAccessible(true);
        refreshBean(bean, field);
        Scope scope = bean.getClass().getAnnotation(Scope.class);
        if (scope == null || !scope.value().equals("prototype")) {
          beans.put(bean, field);
        }
      }
    });
    return bean;
  }

  @SneakyThrows
  private void refreshBean(Object bean, Field field) {
    field.set(bean, getValue(bean, field));
  }

  @Scheduled(fixedDelay = 5000)
  public void refreshCachedValues() {
    log.info("Refreshing cached values");
    beans.keySet().forEach(k -> refreshBean(k, beans.get(k)));
  }
}
```

### How It Works
- **Injection**: During bean initialization, the `postProcessBeforeInitialization` method scans for fields annotated with `@DbValue`. It retrieves the corresponding value from the database (or uses the default value if not found) and sets it on the field.
- **Dynamic Updates**: A scheduled task (`refreshCachedValues`) runs every 5 seconds to refresh the values of non-prototype beans, ensuring they stay in sync with the database.
- **Default Values**: If a configuration key is not found in the database, the processor creates an entry with the default value specified in the annotation (e.g., `${example:01}`).

## Step 5: Creating a Sample Service

To demonstrate the processor, we create an `ExampleService` that uses the `@DbValue` annotation.

```java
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
```

This service logs the value of `sysconfigValue` every 2 seconds, reflecting any updates from the database.

## Step 6: Simulating Dynamic Updates

To simulate configuration changes, we create a `SampleUpdater` that periodically updates the `example` configuration key.

```java
package com.jalia.db.value.services;

import com.jalia.db.value.repository.SysConfigRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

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
```

This component updates the `example` configuration every 10 seconds with a random value, which the `DbValueProcessor` then propagates to the `ExampleService`.

## Step 7: Configuring the Application

The main application class enables JPA repositories and scheduling.

```java
package com.jalia.db.value;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableJpaRepositories
@EnableScheduling
public class Application {

  public static void main(String[] args) {
    SpringApplication.run(Application.class, args);
  }
}
```

The `application.properties` file configures the H2 database:

```properties
spring.application.name=db.value
spring.datasource.url=jdbc:h2:~/sample;DB_CLOSE_DELAY=-1
spring.datasource.driver-class-name=org.h2.Driver
spring.jpa.database-platform=org.hibernate.dialect.H2Dialect
spring.jpa.hibernate.ddl-auto=create
spring.datasource.username=sa
spring.datasource.password=
```

## Running the Application

1. Add the code to a Spring Boot project.
2. Run the application using `mvn spring-boot:run` or your IDE.
3. Observe the logs to see the `ExampleService` printing updated configuration values every 2 seconds, reflecting changes made by `SampleUpdater`.

## Why This Matters

This approach is particularly useful for applications that need to adapt to changing configurations without downtime. For example:
- Feature toggles for enabling/disabling[spring-boot-bean-post-processor-blogpost-2.markdown](../../../../../../../Downloads/spring-boot-bean-post-processor-blogpost-2.markdown) functionality.
- Dynamic thresholds for monitoring or alerting.
- Environment-specific settings are managed centrally.

By integrating this with [Jalia](https://jalia.co.za/), you can explore more tools and tutorials to streamline your Spring Boot development, from advanced configuration management to CI/CD pipelines.

## Conclusion

In this post, we’ve demonstrated how to create a Spring Bean Post Processor to inject and dynamically update database-driven configuration values. This solution is flexible, reusable, and easy to integrate into any Spring Boot application. For more advanced Spring Boot techniques and tools, visit [Jalia](https://jalia.co.za) and join our community of developers.

## About the Author

**Jasper van der Bijl** is a senior software engineer at Jalia with over 20 years of experience in building scalable Java applications. Passionate about Spring Boot and microservices, Jasper enjoys sharing practical solutions to complex problems. Connect with him on [LinkedIn](https://www.linkedin.com/in/jaspervdbijl/) or explore more of his work at [Jalia](https://jalia.co.za).

Have questions or want to share your implementation? Drop a comment below or reach out on [Jalia](https://jalia.co.za). Happy coding!
