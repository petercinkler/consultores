package cl.consultores;

import org.springframework.boot.SpringApplication;

public class TestConsultoresApiApplication {

    public static void main(String[] args) {
        SpringApplication.from(ConsultoresApiApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
