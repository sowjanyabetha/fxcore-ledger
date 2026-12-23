package com.fxcore.ledger_transfer_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LedgerTransferServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(LedgerTransferServiceApplication.class, args);
	}

}
