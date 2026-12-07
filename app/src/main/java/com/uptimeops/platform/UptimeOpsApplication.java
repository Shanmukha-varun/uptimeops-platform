
package com.uptimeops.platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class UptimeOpsApplication {

    public static void main(String[] args) {

        SpringApplication.run(
                UptimeOpsApplication.class, args);

    }
}
