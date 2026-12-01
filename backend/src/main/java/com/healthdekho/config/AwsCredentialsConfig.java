package com.healthdekho.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;

/**
 * The AWS credentials used by the application's AWS clients (Amazon Bedrock).
 *
 * Both Spring AI (Bedrock) and Spring Cloud AWS create this bean only if we have not defined one,
 * so defining it here gives ONE clear rule:
 *   - AWS_ACCESS_KEY_ID + AWS_SECRET_ACCESS_KEY available (local .env, or the prod/capstone secret)
 *       -> use those keys
 *   - otherwise
 *       -> AWS default credentials chain (on Elastic Beanstalk: the EC2 instance role)
 *
 * No circular dependency: the secret itself is read during startup by Spring Cloud AWS's own
 * bootstrap client, which always uses the default credentials chain (the instance role).
 * The keys are never logged.
 */
@Configuration
public class AwsCredentialsConfig {

    private static final Logger log = LoggerFactory.getLogger(AwsCredentialsConfig.class);

    @Bean
    public AwsCredentialsProvider awsCredentialsProvider(@Value("${app.aws.access-key:}") String accessKey,
                                                         @Value("${app.aws.secret-key:}") String secretKey) {
        if (StringUtils.hasText(accessKey) && StringUtils.hasText(secretKey)) {
            log.info("AWS credentials: using the configured access key");
            return StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey.trim(), secretKey.trim()));
        }
        log.info("AWS credentials: using the default credentials chain (e.g. the Elastic Beanstalk instance role)");
        return DefaultCredentialsProvider.builder().build();
    }
}
