package com.preppilot;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

/** The whole app on a real port with a real PostgreSQL. Outgoing mail is captured in {@link TestMail}. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.mail.host=unused.invalid",
            "preppilot.public-url=http://localhost",
            "preppilot.mail-from=test@example.com"
        })
@AutoConfigureMockMvc
@Import({PostgresTestConfig.class, TestMail.class, TestApi.class})
public @interface IntegrationTest {}
