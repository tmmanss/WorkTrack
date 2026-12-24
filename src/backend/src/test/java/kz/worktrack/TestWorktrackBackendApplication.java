package kz.worktrack;

import org.springframework.boot.SpringApplication;

public class TestWorktrackBackendApplication {

	public static void main(String[] args) {
		SpringApplication.from(WorktrackBackendApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
