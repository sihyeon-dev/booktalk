package com.booktalk;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class BooktalkApplication {

	public static void main(String[] args) {
		SpringApplication.run(BooktalkApplication.class, args);
	}

}
