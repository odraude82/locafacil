package br.com.locafacil;

import org.springframework.boot.SpringApplication;

public class TestLocafacilApplication {

	public static void main(String[] args) {
		SpringApplication.from(LocafacilApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
