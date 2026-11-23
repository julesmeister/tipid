package com.julesmeister.tipid;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;

@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
public class TipidApplication {

    public static void main(String[] args) {
        SpringApplication.run(TipidApplication.class, args);
    }
}