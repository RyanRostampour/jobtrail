package dev.jobtrail;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class JobTrailApplication {
    public static void main(String[] args) {
        SpringApplication.run(JobTrailApplication.class, args);
    }
}
