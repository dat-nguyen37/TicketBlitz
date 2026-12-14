package com.ticketblitz.orderpayment.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "ticketblitz.sepay")
public class SePayProperties {

    private String webhookApiKey;
    private String bankCode;
    private String accountNumber;
    private String accountName;
}
