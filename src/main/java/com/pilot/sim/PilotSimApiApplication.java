package com.pilot.sim;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class PilotSimApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(PilotSimApiApplication.class, args);
	}

}
